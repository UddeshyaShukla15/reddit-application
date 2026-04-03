package com.mountblue.redditclone.restcontroller;

import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.service.UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
public class UserRestController {

    final private UserService userService;

    public UserRestController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/u/{username}/follow")
    public ResponseEntity<Map<String, Object>> follow(@PathVariable String username, HttpSession session) {
        Long currentUserId = (Long) session.getAttribute("userId");
        Map<String, Object> response = new HashMap<>();
        if (currentUserId == null) {
            response.put("success", false);
            response.put("message", "Please login first");
            return ResponseEntity.status(401).body(response);
        }
        try {
            User user = userService.getUserByUsername(username);
            userService.followUser(currentUserId, user.getId());
            response.put("success", true);
            response.put("isFollowing", true);
            response.put("followersCount", userService.getFollowersCount(user.getId()));
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    @PostMapping("/u/{username}/unfollow")
    public ResponseEntity<Map<String, Object>> unfollow(@PathVariable String username, HttpSession session) {
        Long currentUserId = (Long) session.getAttribute("userId");
        Map<String, Object> response = new HashMap<>();
        if (currentUserId == null) {
            response.put("success", false);
            response.put("message", "Please login first");
            return ResponseEntity.status(401).body(response);
        }
        try {
            User user = userService.getUserByUsername(username);
            userService.unfollowUser(currentUserId, user.getId());
            response.put("success", true);
            response.put("isFollowing", false);
            response.put("followersCount", userService.getFollowersCount(user.getId()));
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }
}
