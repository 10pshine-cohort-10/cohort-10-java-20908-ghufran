package com.contactapp.contactmanager.repository;

import com.contactapp.contactmanager.entity.Contact;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Data access for contacts. Every method takes the userId, so a user can only ever
 * reach their OWN contacts (this is the "each user sees only their own contacts" rule).
 */
public interface ContactRepository extends JpaRepository<Contact, Long> {

    // Paginated list of the user's active (not deleted) contacts.
    // Pageable carries the page number, page size and sorting.
    Page<Contact> findByUserIdAndDeletedAtIsNull(Long userId, Pageable pageable);

    // Search by first name OR last name (case-insensitive, partial match), active contacts only.
    @Query("""
            SELECT c FROM Contact c
            WHERE c.user.id = :userId
              AND c.deletedAt IS NULL
              AND (LOWER(c.firstName) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(c.lastName) LIKE LOWER(CONCAT('%', :q, '%')))
            """)
    Page<Contact> search(@Param("userId") Long userId, @Param("q") String q, Pageable pageable);

    // One contact, but ONLY if it belongs to this user (used for view, update, delete).
    Optional<Contact> findByIdAndUserId(Long id, Long userId);

    // ALL active contacts of the user, sorted by name (used by the CSV export).
    List<Contact> findByUserIdAndDeletedAtIsNullOrderByFirstNameAscLastNameAsc(Long userId);

    // Same lookup, but it LOCKS the row (SELECT ... FOR UPDATE) until the transaction ends. Used by every
    // change (update, delete, restore), so two changes to one contact happen one after the other: an edit
    // cannot undo a delete, and the clean-up job cannot delete a contact while it is being recovered.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Contact c WHERE c.id = :id AND c.user.id = :userId")
    Optional<Contact> findForUpdate(@Param("id") Long id, @Param("userId") Long userId);

    // The user's trash: soft-deleted contacts that can still be recovered.
    List<Contact> findByUserIdAndDeletedAtIsNotNull(Long userId);

    // Used by the clean-up job: contacts deleted before a given date (older than 30 days).
    // The lock makes it wait for a running restore and then check deletedAt again.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Contact> findByDeletedAtBefore(LocalDateTime cutoff);
}
