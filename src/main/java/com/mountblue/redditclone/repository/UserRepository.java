package com.mountblue.redditclone.repository;

import com.mountblue.redditclone.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    // Optional: find by email only (useful for loginUser/signup validation)
    Optional<User> findByEmail(String email);

    // Optional: find by username only
    Optional<User> findByUsername(String username);
}
