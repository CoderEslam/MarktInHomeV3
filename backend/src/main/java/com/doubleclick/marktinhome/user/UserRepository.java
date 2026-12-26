package com.doubleclick.marktinhome.user;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByLegacyId(String legacyId);

    @Query("select u from User u where lower(u.email) = lower(?1)")
    Optional<User> findByEmailIgnoreCase(String email);

    @Query("select u from User u where lower(u.email) in ?1 and u.role <> com.doubleclick.marktinhome.user.Role.ADMIN")
    List<User> findNonAdminsByLowerEmails(List<String> emails);
}
