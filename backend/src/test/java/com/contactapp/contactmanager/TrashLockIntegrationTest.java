package com.contactapp.contactmanager;

import com.contactapp.contactmanager.dto.ChangePasswordRequest;
import com.contactapp.contactmanager.dto.RegisterRequest;
import com.contactapp.contactmanager.exception.BadRequestException;
import com.contactapp.contactmanager.service.AuthService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.fail;

import com.contactapp.contactmanager.dto.ContactRequest;
import com.contactapp.contactmanager.dto.PhoneDto;
import com.contactapp.contactmanager.entity.Contact;
import com.contactapp.contactmanager.entity.Phone;
import com.contactapp.contactmanager.entity.User;
import com.contactapp.contactmanager.exception.ResourceNotFoundException;
import com.contactapp.contactmanager.repository.ContactRepository;
import com.contactapp.contactmanager.repository.UserRepository;
import com.contactapp.contactmanager.service.ContactService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * INTEGRATION tests for two things happening at the same time. Example: a contact is being recovered while the
 * clean-up job runs. The job must wait, look again, and leave the recovered contact alone.
 * (No @Transactional here: the two sides need their own real transactions.)
 */
@SpringBootTest
class TrashLockIntegrationTest {

    @Autowired
    private ContactService contactService;

    @Autowired
    private AuthService authService;

    @Autowired
    private ContactRepository contactRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanUp() {
        contactRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void purgeDoesNotDeleteAContactThatIsBeingRestored() throws Exception {
        User user = new User();
        user.setName("Ali");
        user.setEmail("lock@test.com");
        user.setPasswordHash("not-used-in-this-test");
        user = userRepository.save(user);

        Contact contact = new Contact();
        contact.setUser(user);
        contact.setFirstName("Old");
        contact.setLastName("Contact");
        contact.addPhone(new Phone("03001234567", "home"));
        contact.setDeletedAt(LocalDateTime.now().minusDays(31)); // expired, so the job wants to remove it
        Long userId = user.getId();
        Long contactId = contactRepository.save(contact).getId();

        CompletableFuture<Integer> purge = new CompletableFuture<>();
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            // this is the "restore" side: lock the row, then recover it
            Contact locked = contactRepository.findForUpdate(contactId, userId).orElseThrow();
            locked.setDeletedAt(null);
            contactRepository.flush();

            CompletableFuture.runAsync(() -> {
                try {
                    purge.complete(contactService.purgeExpired());
                } catch (RuntimeException e) {
                    purge.completeExceptionally(e);
                }
            });
            // wait until the database itself says the purge is stuck behind us. Without this, a purge that
            // simply started late would also look like it was "waiting"
            waitForBlockedSession();
            // while the restore is not finished, the purge has to wait
            assertThatThrownBy(() -> purge.get(500, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
        });

        assertThat(purge.get(10, TimeUnit.SECONDS)).isZero();
        assertThat(contactRepository.findById(contactId)).isPresent();
    }

    @Test
    void anEditCannotUndoADeleteThatIsStillRunning() {
        User user = new User();
        user.setName("Sara");
        user.setEmail("race@test.com");
        user.setPasswordHash("not-used-in-this-test");
        Long userId = userRepository.save(user).getId();

        ContactRequest details = new ContactRequest("Edited", "Contact", null, null,
                List.of(new PhoneDto(null, "03001234567", "home")));
        Long contactId = contactService.create(userId, details).id();

        CompletableFuture<Object> edit = new CompletableFuture<>();
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            contactService.delete(userId, contactId);
            contactRepository.flush();

            CompletableFuture.runAsync(() -> {
                try {
                    edit.complete(contactService.update(userId, contactId, details));
                } catch (RuntimeException e) {
                    edit.completeExceptionally(e);
                }
            });
            waitForBlockedSession(); // the edit is waiting for the delete to finish
        });

        // after the delete, the edit looks again and finds the contact in the trash
        assertThatThrownBy(() -> edit.get(10, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class)
                .hasCauseInstanceOf(ResourceNotFoundException.class);
        assertThat(contactRepository.findById(contactId).orElseThrow().getDeletedAt()).isNotNull();
    }

    @Test
    void twoPasswordChangesAtTheSameTimeHappenOneAfterTheOther() {
        Long userId = authService.register(
                new RegisterRequest("Omar", "twice@test.com", null, "Secret123")).user().id();

        CompletableFuture<Object> second = new CompletableFuture<>();
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            authService.changePassword(userId, new ChangePasswordRequest("Secret123", "FirstNew123"));
            userRepository.flush();

            CompletableFuture.runAsync(() -> {
                try {
                    second.complete(authService.changePassword(userId,
                            new ChangePasswordRequest("Secret123", "SecondNew123")));
                } catch (RuntimeException e) {
                    second.completeExceptionally(e);
                }
            });
            waitForBlockedSession();
        });

        // the second one looks again after the first: the "current" password it sent is no longer current
        assertThatThrownBy(() -> second.get(10, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class)
                .hasCauseInstanceOf(BadRequestException.class);
        assertThat(userRepository.findById(userId).orElseThrow().getTokenVersion()).isEqualTo(1);
    }

    // H2 lists every database connection; BLOCKER_ID is filled in while one connection waits for another's lock
    private void waitForBlockedSession() {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.SESSIONS WHERE BLOCKER_ID IS NOT NULL",
                Integer.class) == 0) {
            if (System.nanoTime() > deadline) {
                fail("the second change never waited for the lock");
            }
            Thread.onSpinWait();
        }
    }
}
