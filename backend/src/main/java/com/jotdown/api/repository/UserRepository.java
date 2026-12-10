package com.jotdown.api.repository;

import com.jotdown.api.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    @Query(value = "SELECT * FROM users WHERE mysql_unicode_eq(email, :email)", nativeQuery = true)
    Optional<User> findByEmail(String email);
    @Query(value = "SELECT EXISTS (SELECT 1 FROM users WHERE mysql_unicode_eq(email, :email))", nativeQuery = true)
    boolean existsByEmail(String email);
}
