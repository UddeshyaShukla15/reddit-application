package com.mountblue.redditclone.controller;

import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.service.UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class UserController {

    final private UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/login")
    public String loginPage() {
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
            return "login";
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
    public String viewOtherUserProfile(@PathVariable String username, HttpSession session, Model model) {
        User user = userService.getUserByUsername(username);
        Long currentUserId = (Long) session.getAttribute("userId");

        boolean isOwnProfile = currentUserId != null && currentUserId.equals(user.getId());
        boolean isFollowing = !isOwnProfile && currentUserId != null && userService.isFollowing(currentUserId, user.getId());


        int postKarma = userService.calculatePostKarma(user.getId());
        int commentKarma = userService.calculateCommentKarma(user.getId());
        int totalKarma = postKarma + commentKarma;


        model.addAttribute("user", user);
        model.addAttribute("isOwnProfile", isOwnProfile);
        model.addAttribute("isFollowing", isFollowing);
        model.addAttribute("followersCount", userService.getFollowersCount(user.getId()));
        model.addAttribute("followingCount", userService.getFollowingCount(user.getId()));

        model.addAttribute("postKarma", postKarma);
        model.addAttribute("commentKarma", commentKarma);
        model.addAttribute("totalKarma", totalKarma);

        System.out.println("post karma:" + postKarma);
        System.out.println("comment karma:" + commentKarma);
        System.out.println("total karma:" + totalKarma);

        return "profile";
    }


    @GetMapping("/profile/edit")
    public String editProfile(HttpSession session, Model model) {

        Long userId = (Long) session.getAttribute("userId");

        if (userId == null) {
            return "redirect:/login";
        }

        User user = userService.getUserById(userId);

        model.addAttribute("user", user);
        return "edit-profile";
    }

    @PostMapping("/profile/update")
    public String updateProfile(
            @RequestParam String bio,
            @RequestParam String profileImageUrl,
            HttpSession session) {

        Long userId = (Long) session.getAttribute("userId");

        userService.updateProfile(userId, bio, profileImageUrl);

        String username = (String) session.getAttribute("username");
        return "redirect:/u/" + username;
    }
}