package com.mountblue.redditclone.service;

import com.mountblue.redditclone.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String emailOrUsername)
            throws UsernameNotFoundException {

        com.mountblue.redditclone.entity.User user = userRepository
                .findByEmailOrUsername(emailOrUsername, emailOrUsername)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "No user found with: " + emailOrUsername));

        return org.springframework.security.core.userdetails.User.builder()
                .username(user.getUsername()) // always store username as principal
                .password(user.getPassword()) // must be BCrypt encoded in DB
                .authorities("ROLE_USER")
                .build();
    }
}