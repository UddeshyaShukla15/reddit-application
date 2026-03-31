package com.mountblue.redditclone.service;

import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    public User loginUser(String emailOrUsername, String password) {

        String input = emailOrUsername.trim();
        String pass = password.trim();

        Optional<User> userOpt = userRepository.findByEmail(input);


        if (userOpt.isEmpty()) {
            throw new RuntimeException("User not found");
        }

        User user = userOpt.get();

        String dbPassword = user.getPassword().trim();

        System.out.println("DB Password: [" + dbPassword + "]");
        System.out.println("Input Password: [" + pass + "]");

        if (!dbPassword.equals(pass)) {
            throw new RuntimeException("Invalid credentials");
        }

        return user;
    }

    public User registerUser(String username, String email, String password) {

        username = username.trim();
        email = email.trim();
        password = password.trim();

        if (userRepository.findByEmail(email).isPresent()) {
            throw new RuntimeException("Email already exists");
        }

        if (userRepository.findByUsername(username).isPresent()) {
            throw new RuntimeException("Username already exists");
        }

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPassword(password);

        return userRepository.save(user);
    }
}