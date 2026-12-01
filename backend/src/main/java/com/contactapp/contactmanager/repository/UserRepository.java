package com.contactapp.contactmanager.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.contactapp.contactmanager.entity.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Data access for users. We write NO SQL and NO implementation:
 * Spring Data JPA builds the queries from the method names.
 */
public interface UserRepository extends JpaRepository<User, Long> {

    // SELECT * FROM users WHERE email = ?
    Optional<User> findByEmail(String email);

    // SELECT * FROM users WHERE phone = ?
    Optional<User> findByPhone(String phone);

    // LOCKS the user row until the transaction ends, so two password changes for one account happen one
    // after the other (otherwise both could give out a token with the same version number)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id = :id")
    Optional<User> findForUpdate(@Param("id") Long id);

    boolean existsByEmail(String email);

    boolean existsByPhone(String phone);
}
