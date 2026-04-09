package com.mountblue.redditclone.service;

import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.repository.CommentVoteRepository;
import com.mountblue.redditclone.repository.UserRepository;
//import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class UserService {


    private final BCryptPasswordEncoder passwordEncoder;

    private final UserRepository userRepository;

    private final CommentVoteRepository commentVoteRepository;

    public UserService(UserRepository userRepository, CommentVoteRepository commentVoteRepository,
                       BCryptPasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.commentVoteRepository = commentVoteRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public User loginUser(String emailOrUsername, String password) {

        String input = emailOrUsername.trim();
        String pass = password.trim();

        Optional<User> userOpt = userRepository.findByEmailOrUsername(input, input);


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

    @Transactional
    public User registerUser(String username, String email, String password) {

        username = username.trim();
        email = email.trim();
        password = password.trim();

        if (!username.matches("^[a-zA-Z0-9_]+$")) {
            throw new RuntimeException("Username can only contain letters, numbers, and underscores — no spaces or special characters.");
        }

        if (userRepository.findByEmail(email).isPresent()) {
            throw new RuntimeException("Email already exists");
        }

        if (userRepository.findByUsername(username).isPresent()) {
            throw new RuntimeException("Username already exists");
        }

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(password));
//        user.setPassword(password);

        return userRepository.save(user);
    }

    public User getUserById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    @Transactional
    public User updateProfile(Long id, String bio, String profileImageUrl) {

        User user = getUserById(id);

        user.setBio(bio);
        user.setProfileImageUrl(profileImageUrl);

        return userRepository.save(user);
    }

    public User getUserByUsername(String username){
        return userRepository.findByUsername(username).orElseThrow(() -> new RuntimeException("User not found"));
    }


    @Transactional
    public void followUser(Long followerId, Long followedId) {
        if (followerId.equals(followedId)) {
            return;
        }

        User follower = getUserById(followerId);
        User followed = getUserById(followedId);

        if (follower.getFollowing().contains(followed)) {
            return;
        }

        follower.getFollowing().add(followed);
        followed.getFollowers().add(follower);

        userRepository.save(follower);
    }

    @Transactional
    public void unfollowUser(Long followerId, Long followedId) {
        if (followerId.equals(followedId)) {
            return;
        }

        User follower = getUserById(followerId);
        User followed = getUserById(followedId);

        if (!follower.getFollowing().contains(followed)) {
            return;
        }

        follower.getFollowing().remove(followed);
        followed.getFollowers().remove(follower);

        userRepository.save(follower);
    }

    public boolean isFollowing(Long followerId, Long followedId) {
        if (followerId == null || followedId == null) {
            return false;
        }

        User follower = getUserById(followerId);
        return follower.getFollowing().stream()
                .anyMatch(user -> user.getId().equals(followedId));
    }

    public int getFollowersCount(Long userId) {
        return getUserById(userId).getFollowers().size();
    }

    public int getFollowingCount(Long userId) {
        return getUserById(userId).getFollowing().size();
    }


    @Transactional(readOnly = true)
    public int calculatePostKarma(Long userId) {
        return userRepository.getPostKarmaByUserId(userId);
    }


    @Transactional(readOnly = true)
    public int calculateCommentKarma(Long userId) {
        return userRepository.getCommentKarmaByUserId(userId);
    }


}