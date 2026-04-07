package com.mountblue.redditclone.controller;

import com.mountblue.redditclone.entity.Post;
import com.mountblue.redditclone.entity.Subreddit;
import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.repository.UserRepository;
import com.mountblue.redditclone.service.CloudinaryService;
import com.mountblue.redditclone.service.CommentService;
import com.mountblue.redditclone.service.PostService;
import com.mountblue.redditclone.service.SubredditService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
class PostController {

    final private PostService postService;

    final private UserRepository userRepository;

    final private CommentService commentService;

    final private CloudinaryService cloudinaryService;

    public PostController(PostService postService, UserRepository userRepository, CommentService commentService,
                          CloudinaryService cloudinaryService) {
        this.postService = postService;
        this.userRepository = userRepository;
        this.commentService = commentService;
        this.cloudinaryService = cloudinaryService;
    }


    @Autowired
    private SubredditService subredditService;

    @PostMapping("/save")
    public String createPost(
            @ModelAttribute Post post,
            @RequestParam(value = "files", required = false) List<MultipartFile> files,
            @RequestParam("subredditId") Long subredditId,
            HttpSession session,
            RedirectAttributes ra) {

        try {
            String email = (String) session.getAttribute("userEmail");
            User user = userRepository.findByEmail(email)
                    .orElseThrow(() -> new RuntimeException("User not found"));

            List<MultipartFile> realFiles = (files == null) ? Collections.emptyList()
                    : files.stream()
                    .filter(f -> f != null && !f.isEmpty())
                    .collect(Collectors.toList());

            postService.createPost(post, realFiles, user.getId(), subredditId);
            return "redirect:/";

        } catch (RuntimeException ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/posts/create";
        }
    }

    @GetMapping("/posts/{id}")
    public String getPostById(@PathVariable Long id, Model model, HttpSession session) {
        try {
            Post post = postService.getPostById(id);
            Subreddit sub = post.getSubreddit();

            Long sessionUserId = (Long) session.getAttribute("userId");
            String email = (String) session.getAttribute("userEmail");

            User user = null;
            if (email != null) {
                user = userRepository.findByEmail(email).orElse(null);
            }

            if (sub.getVisibility() == Subreddit.Visibility.PRIVATE) {

                boolean allowed = false;

                if (user != null) {
                    allowed = sub.getMembers().contains(user)
                            || sub.getCreatedBy().equals(user);
                }

                if (!allowed) {
                    return "redirect:/";
                }
            }

            List comments = commentService.getCommentsByPostId(id);

            model.addAttribute("post", post);
            model.addAttribute("comments", comments);
            model.addAttribute("newComment", "");
            model.addAttribute("sessionUserId", sessionUserId);
            model.addAttribute("commentCount", commentService.getTotalCommentCount(id));

            return "view-post";

        } catch (RuntimeException ex) {
            return "redirect:/";
        }
    }

    @GetMapping("/")
    public String getAllPosts(Model model, HttpSession session) {

        String email = (String) session.getAttribute("userEmail");

        User user = null;

        if (email != null) {
            user = userRepository.findByEmail(email).orElse(null);
        }

        List<Post> posts;

        if (user != null) {
            posts = postService.getAllPostsForUser(user);
        } else {
            // guest user → only public posts
            posts = postService.getAllPosts().stream()
                    .filter(p -> p.getSubreddit().getVisibility() == Subreddit.Visibility.PUBLIC)
                    .toList();
        }

        model.addAttribute("posts", posts);
        model.addAttribute("feedType", "home");

        Long sessionUserId = (Long) session.getAttribute("userId");
        model.addAttribute("sessionUserId", sessionUserId);

        return "posts";
    }

    @GetMapping("/posts/create")
    public String showCreateForm(Model model, HttpSession session) {

        String email = (String) session.getAttribute("userEmail");

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        model.addAttribute("post", new Post());
        model.addAttribute("subreddits",
                subredditService.getAllowedSubreddits(user));

        return "create-post";
    }

    @GetMapping("/posts/edit/{id}")
    public String showEditForm(@PathVariable Long id, Model model, HttpSession session,
                               RedirectAttributes ra) {
        Post post = postService.getPostById(id);
        Long sessionUserId = (Long) session.getAttribute("userId");

        // Block non-authors from accessing edit page directly via URL
        if (sessionUserId == null || post.getUser() == null
                || !sessionUserId.equals(post.getUser().getId())) {
            ra.addFlashAttribute("errorMessage",
                    "You are not authorized to edit this post.");
            return "redirect:/posts/" + id;
        }

        model.addAttribute("post", post);
        return "edit-post";
    }

    @PostMapping("/posts/update/{id}")
    public String updatePost(@PathVariable Long id,
                             @RequestParam("content") String content,
                             HttpSession session,
                             RedirectAttributes ra) {
        try {
            Post post = postService.getPostById(id);
            Long sessionUserId = (Long) session.getAttribute("userId");

            // Block non-authors from submitting update directly
            if (sessionUserId == null || post.getUser() == null
                    || !sessionUserId.equals(post.getUser().getId())) {
                ra.addFlashAttribute("errorMessage",
                        "You are not authorized to edit this post.");
                return "redirect:/posts/" + id;
            }

            postService.updatePost(id, content);
            ra.addFlashAttribute("successMessage",
                    "Post updated successfully!");
            return "redirect:/posts/" + id;

        } catch (RuntimeException ex) {
            ra.addFlashAttribute("errorMessage",
                    "Could not update post: " + ex.getMessage());
            return "redirect:/posts/edit/" + id;
        }
    }

    @GetMapping("/posts/delete/{id}")
    public String deletePost(@PathVariable Long id,
                             @RequestParam(value = "source", required = false) String source,
                             HttpSession session, RedirectAttributes ra) {
        Post post = postService.getPostById(id);
        Long sessionUserId = (Long) session.getAttribute("userId");

        if (sessionUserId == null || post.getUser() == null
                || !sessionUserId.equals(post.getUser().getId())) {
            ra.addFlashAttribute("errorMessage", "You are not authorized to delete this post.");
            return "redirect:/posts/" + id;
        }

        String username = post.getUser().getUsername();
        postService.deletePost(id);

        if ("profile".equals(source)) {
            return "redirect:/u/" + username;
        }
        return "redirect:/";
    }

    @PostMapping("/api/upload-inline")
    @ResponseBody
    public ResponseEntity<Map<String, String>> uploadInline(@RequestParam("file") MultipartFile file) {
        try {
            String url = cloudinaryService.uploadFile(file);
            return ResponseEntity.ok(Collections.singletonMap("url", url));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Collections.singletonMap("error", e.getMessage()));
        }
    }

    @GetMapping("/popular")
    public String getPopularPosts(Model model, HttpSession session) {

        String email = (String) session.getAttribute("userEmail");

        User user = null;

        if (email != null) {
            user = userRepository.findByEmail(email).orElse(null);
        }

        List<Post> posts = postService.getPopularPosts(user);

        model.addAttribute("posts", posts);
        model.addAttribute("feedType", "popular");

        Long sessionUserId = (Long) session.getAttribute("userId");
        model.addAttribute("sessionUserId", sessionUserId);

        return "posts";
    }


    @GetMapping("/news")
    public String getNews(Model model, HttpSession session) {

        String email = (String) session.getAttribute("userEmail");

        User user = null;

        if (email != null) {
            user = userRepository.findByEmail(email).orElse(null);
        }

        List<Post> posts = postService.getNewsPostsForUser(user);

        model.addAttribute("posts", posts);
        model.addAttribute("feedType", "news");

        Long sessionUserId = (Long) session.getAttribute("userId");
        model.addAttribute("sessionUserId", sessionUserId);

        return "posts";
    }
}