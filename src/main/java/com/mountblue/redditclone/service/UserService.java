package com.mountblue.redditclone.service;

import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Optional;

//@Service
//public class UserService {
//
//    @Autowired
//    private UserRepository userRepository;
//
////    public User loginUser(String emailOrUsername, String password) {
////        Optional<User> userOpt =
////                userRepository.findByEmail(emailOrUsername);
////
////        if (userOpt.isPresent()) {
////            User user = userOpt.get();
////
////            System.out.println("DB Password:" + user.getPassword());
////
////            if (user.getPassword().trim().equals(password.trim())) {
////                return user;
////            }
////        }
////
////       throw new RuntimeException("Invalid credentials");
////    }
//
//    public User loginUser(String emailOrUsername, String password) {
//
//        Optional<User> userOpt =
//                userRepository.findByEmail(emailOrUsername);
//
//        if (userOpt.isEmpty()) {
//            userOpt = userRepository.findByEmail(emailOrUsername);
//            if (userOpt.isEmpty()) {
//                    throw new RuntimeException("User not found");
//            }
//        }
//
//        User user = userOpt.get();
//
//        System.out.println("DB Password: " + user.getPassword());
//        System.out.println("Input Password: " + password);
//
//        if (!user.getPassword().equals(password)) {
//            throw new RuntimeException("Invalid credentials");
//        }
//
//        return user;
//    }
//
//}

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

//    public User loginUser(String emailOrUsername, String password) {
//
//        // trim input to avoid space issues
//        String input = emailOrUsername.trim();
//        String pass = password.trim();
//
//        // first check email
//        Optional<User> userOpt = userRepository.findByEmail(input);
//
//        // if not found, check username
//        if (userOpt.isEmpty()) {
//            userOpt = userRepository.findByUsername(input);
//        }
//
//        // if still not found
//        if (userOpt.isEmpty()) {
//            throw new RuntimeException("User not found");
//        }
//
//        User user = userOpt.get();
//
//        System.out.println("DB Password: [" + user.getPassword() + "]");
//        System.out.println("Input Password: [" + pass + "]");
//
//        // password check
//        if (!user.getPassword().trim().equals(pass)) {
//            throw new RuntimeException("Invalid credentials");
//        }
//
//        return user;
//    }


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

        // trim inputs
        username = username.trim();
        email = email.trim();
        password = password.trim();

        // check if user already exists
        if (userRepository.findByEmail(email).isPresent()) {
            throw new RuntimeException("Email already exists");
        }

        if (userRepository.findByUsername(username).isPresent()) {
            throw new RuntimeException("Username already exists");
        }

        // create new user
        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPassword(password); // plain text (for now)

        return userRepository.save(user);
    }
}