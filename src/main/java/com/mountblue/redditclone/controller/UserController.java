package com.mountblue.redditclone.controller;

import com.mountblue.redditclone.entity.Post;
import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.entity.Vote;
import com.mountblue.redditclone.repository.UserRepository;
import com.mountblue.redditclone.repository.VoteRepository;
import com.mountblue.redditclone.service.CloudinaryService;
import com.mountblue.redditclone.service.PostService;
import com.mountblue.redditclone.service.UserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.*;

@Controller
public class UserController {

    private static final int PAGE_SIZE = 10;

    private final UserRepository userRepository;
    private final CloudinaryService cloudinaryService;
    private final UserService userService;
    private final PostService postService;
    private final VoteRepository voteRepository;

    public UserController(UserService userService, UserRepository userRepository,
                          CloudinaryService cloudinaryService, PostService postService,
                          VoteRepository voteRepository) {
        this.userService = userService;
        this.userRepository = userRepository;
        this.cloudinaryService = cloudinaryService;
        this.postService = postService;
        this.voteRepository = voteRepository;
    }

//    @GetMapping("/login")
//    public String loginPage() {
//        return "login";
//    }

    @GetMapping("/login")
    public String loginPage(@RequestParam(required = false) String error, Model model) {
        if (error != null) model.addAttribute("error", "Invalid username/email or password");
        return "login";
    }

    @PostMapping("/loginUser")
    public String login(@RequestParam String emailOrUsername, @RequestParam String password,
                        HttpSession session, Model model) {
        try {
            User user = userService.loginUser(emailOrUsername, password);
            if (user != null) session.setAttribute("userEmail", user.getEmail());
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
    public String registerPage() { return "register"; }

    @PostMapping("/register")
    public String registerUser(@RequestParam String username, @RequestParam String email,
                               @RequestParam String password, Model model) {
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

    // ── Profile page renders ──────────────────────────────────────────────────

    @GetMapping("/u/{username}")
    public String getUserProfile(@PathVariable String username, Model model, HttpSession session) {
        return renderProfile(username, "overview", model, session);
    }

    @GetMapping("/u/{username}/posts")
    public String getUserProfilePosts(@PathVariable String username, Model model, HttpSession session) {
        return renderProfile(username, "posts", model, session);
    }

    @GetMapping("/u/{username}/upvoted")
    public String getUserProfileUpvoted(@PathVariable String username, Model model, HttpSession session) {
        User currentUser = (User) session.getAttribute("loggedInUser");
        User profileUser = userRepository.findByUsername(username).orElse(null);
        if (currentUser == null || profileUser == null || !currentUser.getId().equals(profileUser.getId()))
            return "redirect:/u/" + username;
        return renderProfile(username, "upvoted", model, session);
    }

    @GetMapping("/u/{username}/downvoted")
    public String getUserProfileDownvoted(@PathVariable String username, Model model, HttpSession session) {
        User currentUser = (User) session.getAttribute("loggedInUser");
        User profileUser = userRepository.findByUsername(username).orElse(null);
        if (currentUser == null || profileUser == null || !currentUser.getId().equals(profileUser.getId()))
            return "redirect:/u/" + username;
        return renderProfile(username, "downvoted", model, session);
    }

    // ── Infinite-scroll JSON endpoint for profile tabs ────────────────────────

    /**
     * Returns a JSON page of posts for the profile tabs.
     * tab: overview | posts | upvoted | downvoted
     */
    @GetMapping("/api/profile/{username}/posts")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getProfilePosts(
            @PathVariable String username,
            @RequestParam(defaultValue = "overview") String tab,
            @RequestParam(defaultValue = "0") int page,
            HttpSession session) {

        User profileUser = userRepository.findByUsername(username).orElse(null);
        if (profileUser == null)
            return ResponseEntity.notFound().build();

        User viewer = (User) session.getAttribute("loggedInUser");
        List<Post> allPosts = getTabPosts(profileUser, viewer, tab);

        List<Post> sliced = slice(allPosts, page);
        boolean hasMore = (page + 1) * PAGE_SIZE < allPosts.size();

        List<Map<String, Object>> items = sliced.stream().map(post -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", post.getId());
            m.put("title", post.getTitle());
            m.put("content", post.getContent());
            m.put("postType", post.getPostType() != null ? post.getPostType().name() : null);
            m.put("linkURL", post.getLinkURL());
            m.put("upvoteCount", post.getUpvoteCount());
            m.put("downvoteCount", post.getDownvoteCount());
            m.put("createdAt", post.getCreatedAt() != null ? post.getCreatedAt().toString() : null);
            m.put("subredditName", post.getSubreddit() != null ? post.getSubreddit().getName() : null);
            m.put("authorUsername", post.getUser() != null ? post.getUser().getUsername() : null);
            m.put("authorId", post.getUser() != null ? post.getUser().getId() : null);
            m.put("commentCount", post.getComments() != null ? post.getComments().size() : 0);

            // Set userVote for profile tabs (especially upvoted/downvoted)
            if (viewer != null) {
                m.put("userVote", voteRepository.findByUserAndPost(viewer, post).map(Vote::getValue).orElse(0));
            } else {
                m.put("userVote", 0);
            }

            List<Map<String, String>> media = post.getMediaList() != null
                    ? post.getMediaList().stream().map(md -> {
                        Map<String, String> mm = new HashMap<>();
                        mm.put("url", md.getUrl());
                        mm.put("type", md.getType() != null ? md.getType().name() : "IMAGE");
                        return mm;
                    }).toList()
                    : List.of();
            m.put("media", media);
            return m;
        }).toList();

        return ResponseEntity.ok(Map.of(
                "posts", items,
                "hasMore", hasMore,
                "page", page,
                "totalCount", allPosts.size()
        ));
    }

    // ── Profile edit ──────────────────────────────────────────────────────────

    @GetMapping("/profile/edit")
    public String editProfile(HttpSession session, Model model) {
        Long userId = (Long) session.getAttribute("userId");
        if (userId == null) return "redirect:/login";
        model.addAttribute("user", userService.getUserById(userId));
        return "edit-profile";
    }


    @PostMapping("/profile/update")
    public String updateProfile(@RequestParam String bio, @RequestParam String profileImageUrl,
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
            User user = userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("User not found"));
            if (!file.isEmpty()) {
                user.setProfileImageUrl(cloudinaryService.uploadFile(file));
                userRepository.save(user);
                ra.addFlashAttribute("successMessage", "Avatar updated!");
            }
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Failed to upload image: " + e.getMessage());
        }
        return "redirect:/u/" + session.getAttribute("username");
    }

    @PostMapping("/profile/update-banner")
    public String updateBanner(@RequestParam("file") MultipartFile file, HttpSession session, RedirectAttributes ra) {
        try {
            String email = (String) session.getAttribute("userEmail");
            User user = userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("User not found"));
            if (!file.isEmpty()) {
                user.setBannerImageUrl(cloudinaryService.uploadFile(file));
                userRepository.save(user);
                ra.addFlashAttribute("successMessage", "Banner updated!");
            }
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Failed to upload banner: " + e.getMessage());
        }
        return "redirect:/u/" + session.getAttribute("username");
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private String renderProfile(String username, String activeTab, Model model, HttpSession session) {
        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null) return "redirect:/";

        User currentUser = (User) session.getAttribute("loggedInUser");
        boolean isOwnProfile = currentUser != null && currentUser.getId().equals(user.getId());
        boolean isFollowing = currentUser != null && userService.isFollowing(currentUser.getId(), user.getId());

        int postKarma = userService.calculatePostKarma(user.getId());
        int commentKarma = userService.calculateCommentKarma(user.getId());

        List<Post> allPosts = getTabPosts(user, currentUser, activeTab);
        List<Post> firstPage = slice(allPosts, 0);
        boolean hasMore = allPosts.size() > PAGE_SIZE;

        model.addAttribute("user", user);
        model.addAttribute("posts", firstPage);
        model.addAttribute("hasMore", hasMore);
        model.addAttribute("totalCount", allPosts.size());
        model.addAttribute("activeTab", activeTab);
        model.addAttribute("isOwnProfile", isOwnProfile);
        model.addAttribute("isFollowing", isFollowing);
        model.addAttribute("followersCount", userService.getFollowersCount(user.getId()));
        model.addAttribute("followingCount", userService.getFollowingCount(user.getId()));
        model.addAttribute("postKarma", postKarma);
        model.addAttribute("commentKarma", commentKarma);
        model.addAttribute("totalKarma", postKarma + commentKarma);
        model.addAttribute("sessionUserId", user.getId());
        model.addAttribute("searchScope", "user");
        model.addAttribute("scopeLabel", "u/" + username);
        model.addAttribute("scopeUsername", username);
        model.addAttribute("scopeSubredditName", null);

        return "profile";
    }

    private List<Post> getTabPosts(User profileUser, User viewer, String tab) {
        return switch (tab) {
            case "upvoted" -> {
                if (viewer == null || !viewer.getId().equals(profileUser.getId())) yield List.of();
                yield voteRepository.findByUserOrderByIdDesc(profileUser).stream()
                        .filter(v -> v.getValue() == 1)
                        .map(Vote::getPost)
                        .filter(Objects::nonNull)
                        .toList();
            }
            case "downvoted" -> {
                if (viewer == null || !viewer.getId().equals(profileUser.getId())) yield List.of();
                yield voteRepository.findByUserOrderByIdDesc(profileUser).stream()
                        .filter(v -> v.getValue() == -1)
                        .map(Vote::getPost)
                        .filter(Objects::nonNull)
                        .toList();
            }
            default -> postService.getPostsForProfile(profileUser, viewer);
        };
    }

    private <T> List<T> slice(List<T> list, int pageNum) {
        int from = pageNum * PAGE_SIZE;
        if (from >= list.size()) return List.of();
        return list.subList(from, Math.min(from + PAGE_SIZE, list.size()));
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
