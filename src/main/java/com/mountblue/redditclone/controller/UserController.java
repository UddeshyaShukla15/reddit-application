package com.mountblue.redditclone.controller;

import com.mountblue.redditclone.entity.Post;
import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.repository.UserRepository;
import com.mountblue.redditclone.service.CloudinaryService;
import com.mountblue.redditclone.service.PostService;
import com.mountblue.redditclone.service.UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
public class UserController {

    final private UserRepository userRepository;
    final private CloudinaryService cloudinaryService;
    final private UserService userService;
    final private PostService postService;

    public UserController(UserService userService, UserRepository userRepository,
                          CloudinaryService cloudinaryService, PostService postService) {
        this.userService = userService;
        this.userRepository = userRepository;
        this.cloudinaryService = cloudinaryService;
        this.postService = postService;
    }

//    @GetMapping("/login")
//    public String loginPage() {
//        return "login";
//    }

    @GetMapping("/login")
    public String loginPage(@RequestParam(required = false) String error, Model model) {
        if (error != null) {
            model.addAttribute("error", "Invalid username/email or password");
        }
        return "login";
    }

    @PostMapping("/loginUser")
    public String login(
            @RequestParam String emailOrUsername,
            @RequestParam String password,
            HttpSession session,
            Model model) {

        try {
            User user = userService.loginUser(emailOrUsername, password);
            if(user != null){
                session.setAttribute("userEmail",user.getEmail());
            }

            System.out.println(session.getAttribute("userEmail"));

            session.setAttribute("userId", user.getId());
            session.setAttribute("loggedInUser", user);
            session.setAttribute("username", user.getUsername());
            System.out.println("DB password:" + user.getPassword());
            return "redirect:/";

        } catch (Exception e) {
            System.out.println("ERROR: " + e.getMessage());
            model.addAttribute("error", "Invalid credentials");
//            e.printStackTrace();
            return "/login";
        }
    }


    @GetMapping("/register")
    public String registerPage() {
        return "register";
    }

    @PostMapping("/register")
    public String registerUser(
            @RequestParam String username,
            @RequestParam String email,
            @RequestParam String password,
            Model model) {

        try {
            userService.registerUser(username, email, password);
            return "redirect:/login";
        } catch (Exception e) {
            model.addAttribute("error", e.getMessage());
            return "register";
        }
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/";
    }

    @GetMapping("/u/{username}")
    public String getUserProfile(@PathVariable String username, Model model, HttpSession session) {
        return getUserProfileWithTab(username, "overview", model, session);
    }

    @GetMapping("/u/{username}/posts")
    public String getUserProfilePosts(@PathVariable String username, Model model, HttpSession session) {
        return getUserProfileWithTab(username, "posts", model, session);
    }

    @GetMapping("/u/{username}/upvoted")
    public String getUserProfileUpvoted(@PathVariable String username, Model model, HttpSession session) {
        User currentUser = (User) session.getAttribute("loggedInUser");
        User profileUser = userRepository.findByUsername(username).orElse(null);
        if (currentUser == null || profileUser == null || !currentUser.getId().equals(profileUser.getId())) {
            return "redirect:/u/" + username;
        }
        return getUserProfileWithTab(username, "upvoted", model, session);
    }

    @GetMapping("/u/{username}/downvoted")
    public String getUserProfileDownvoted(@PathVariable String username, Model model, HttpSession session) {
        User currentUser = (User) session.getAttribute("loggedInUser");
        User profileUser = userRepository.findByUsername(username).orElse(null);
        if (currentUser == null || profileUser == null || !currentUser.getId().equals(profileUser.getId())) {
            return "redirect:/u/" + username;
        }
        return getUserProfileWithTab(username, "downvoted", model, session);
    }

    private String getUserProfileWithTab(String username, String activeTab, Model model, HttpSession session) {
        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null) {
            return "redirect:/";
        }

        User currentUser = (User) session.getAttribute("loggedInUser");
        boolean isOwnProfile = currentUser != null && currentUser.getId().equals(user.getId());
        boolean isFollowing  = currentUser != null && userService.isFollowing(currentUser.getId(), user.getId());

        int postKarma    = userService.calculatePostKarma(user.getId());
        int commentKarma = userService.calculateCommentKarma(user.getId());

        List<Post> filteredPosts =
                postService.getPostsForProfile(user, currentUser);

        model.addAttribute("user", user);
        model.addAttribute("posts", filteredPosts);
        model.addAttribute("activeTab",      activeTab);
        model.addAttribute("isOwnProfile",   isOwnProfile);
        model.addAttribute("isFollowing",    isFollowing);
        model.addAttribute("followersCount", userService.getFollowersCount(user.getId()));
        model.addAttribute("followingCount", userService.getFollowingCount(user.getId()));
        model.addAttribute("postKarma",      postKarma);
        model.addAttribute("commentKarma",   commentKarma);
        model.addAttribute("totalKarma",     postKarma + commentKarma);
        // search scope for topbar
        model.addAttribute("searchScope",       "user");
        model.addAttribute("scopeLabel",         "u/" + username);
        model.addAttribute("scopeUsername",      username);
        model.addAttribute("scopeSubredditName", null);

        return "profile";
    }


//    @GetMapping("/profile/edit")
//    public String editProfile(HttpSession session, Model model) {
//
//        Long userId = (Long) session.getAttribute("userId");
//
//        if (userId == null) {
//            return "redirect:/login";
//        }
//
//        User user = userService.getUserById(userId);
//
//        model.addAttribute("user", user);
//        return "edit-profile";
//    }

    @GetMapping("/profile/edit")
    public String editProfile(HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        if (userId == null) return "redirect:/login";
        model.addAttribute("user", userService.getUserById(userId));
        return "edit-profile";
    }


    @PostMapping("/profile/update")
    public String updateProfile(@RequestParam String bio,
                                @RequestParam String profileImageUrl,
                                HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        userService.updateProfile(userId, bio, profileImageUrl);
        return "redirect:/u/" + session.getAttribute("username");
    }

//    @PostMapping("/profile/update")
//    public String updateProfile(
//            @RequestParam String bio,
//            @RequestParam String profileImageUrl,
//            HttpSession session) {
//
//        Long userId = (Long) session.getAttribute("userId");
//
//        userService.updateProfile(userId, bio, profileImageUrl);
//
//        String username = (String) session.getAttribute("username");
//        return "redirect:/u/" + username;
//    }

    @PostMapping("/profile/update-avatar")
    public String updateAvatar(@RequestParam("file") MultipartFile file, HttpSession session, RedirectAttributes ra) {
        try {
            String email = (String) session.getAttribute("userEmail");
            User user = userRepository.findByEmail(email)
                    .orElseThrow(() -> new RuntimeException("User not found"));

            if (!file.isEmpty()) {
                String imageUrl = cloudinaryService.uploadFile(file);
                user.setProfileImageUrl(imageUrl);
                userRepository.save(user);
                ra.addFlashAttribute("successMessage", "Avatar updated!");
            }
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Failed to upload image: " + e.getMessage());
        }
        return "redirect:/u/" + session.getAttribute("username");
    }

    @PostMapping("/profile/update-banner")
    public String updateBanner(@RequestParam("file") MultipartFile file,
                               HttpSession session,
                               RedirectAttributes ra) {
        try {
            String email = (String) session.getAttribute("userEmail");
            User user = userRepository.findByEmail(email)
                    .orElseThrow(() -> new RuntimeException("User not found"));

            if (!file.isEmpty()) {
                String imageUrl = cloudinaryService.uploadFile(file);
                user.setBannerImageUrl(imageUrl);
                userRepository.save(user);
                ra.addFlashAttribute("successMessage", "Banner updated!");
            }
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Failed to upload banner: " + e.getMessage());
        }
        return "redirect:/u/" + session.getAttribute("username");
    }

    @GetMapping("/user/delete/{id}")
    public String deletePostUsers(@PathVariable Long id, HttpSession session, RedirectAttributes ra) {
        Post post = postService.getPostById(id);
        Long sessionUserId = (Long) session.getAttribute("userId");

        // Block non-authors from deleting directly via URL
        if (sessionUserId == null || post.getUser() == null
                || !sessionUserId.equals(post.getUser().getId())) {
            ra.addFlashAttribute("errorMessage",
                    "You are not authorized to delete this post.");
            return "redirect:/posts/" + id;
        }

        postService.deletePost(id);
        String username = (String) session.getAttribute("username");
        return "redirect:/u/" + username;
    }
}