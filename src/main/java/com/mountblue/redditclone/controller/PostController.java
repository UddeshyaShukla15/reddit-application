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
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.*;
import java.util.stream.Collectors;

@Controller
class PostController {

    private final PostService postService;
    private final UserRepository userRepository;
    private final CommentService commentService;
    private final CloudinaryService cloudinaryService;
    private final SubredditService subredditService;

    public PostController(PostService postService, UserRepository userRepository,
                          CommentService commentService, CloudinaryService cloudinaryService, SubredditService subredditService) {
        this.postService = postService;
        this.userRepository = userRepository;
        this.commentService = commentService;
        this.cloudinaryService = cloudinaryService;
        this.subredditService = subredditService;
    }


    // ── Page renders (return first page + metadata for JS) ──────────────────

    @GetMapping("/")
    public String getAllPosts(Model model, HttpSession session) {
        String email = (String) session.getAttribute("userEmail");
        User user = (email != null) ? userRepository.findByEmail(email).orElse(null) : null;

        Page<Post> postsPage = postService.getHomeFeedPage(user, 0);
        model.addAttribute("posts", postsPage.getContent());
        model.addAttribute("hasMore", postsPage.hasNext());
        model.addAttribute("totalCount", postsPage.getTotalElements());
        model.addAttribute("feedType", "home");
        model.addAttribute("sessionUserId", session.getAttribute("userId"));
        return "posts";
    }

    @GetMapping("/popular")
    public String getPopularPosts(Model model, HttpSession session) {
        String email = (String) session.getAttribute("userEmail");
        User user = (email != null) ? userRepository.findByEmail(email).orElse(null) : null;

        Page<Post> postsPage = postService.getPopularPostsPage(user, 0);
        model.addAttribute("posts", postsPage.getContent());
        model.addAttribute("hasMore", postsPage.hasNext());
        model.addAttribute("totalCount", postsPage.getTotalElements());
        model.addAttribute("feedType", "popular");
        model.addAttribute("sessionUserId", session.getAttribute("userId"));
        return "posts";
    }

    @GetMapping("/news")
    public String getNews(Model model, HttpSession session) {
        String email = (String) session.getAttribute("userEmail");
        User user = (email != null) ? userRepository.findByEmail(email).orElse(null) : null;

        Page<Post> postsPage = postService.getNewsPostsPage(user, 0);
        model.addAttribute("posts", postsPage.getContent());
        model.addAttribute("hasMore", postsPage.hasNext());
        model.addAttribute("totalCount", postsPage.getTotalElements());
        model.addAttribute("feedType", "news");
        model.addAttribute("sessionUserId", session.getAttribute("userId"));
        return "posts";
    }

    // ── Infinite-scroll JSON endpoints ──────────────────────────────────────

    /**
     * Returns a JSON page of posts for /, /popular, and /news feeds.
     * Called by the frontend when the user scrolls to the bottom.
     *
     * @param feed  "home" | "popular" | "news"
     * @param page  0-based page number
     */
    @GetMapping("/api/posts/feed")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getFeedPage(
            @RequestParam String feed,
            @RequestParam(defaultValue = "0") int page,
            HttpSession session) {

        String email = (String) session.getAttribute("userEmail");
        User user = (email != null) ? userRepository.findByEmail(email).orElse(null) : null;

        Page<Post> postsPage = switch (feed) {
            case "popular" -> postService.getPopularPostsPage(user, page);
            case "news"    -> postService.getNewsPostsPage(user, page);
            default        -> postService.getHomeFeedPage(user, page);
        };

        return ResponseEntity.ok(buildPageResponse(postsPage, user));
    }

    // ── Normal post CRUD ─────────────────────────────────────────────────────

    @PostMapping("/save")
    public String createPost(@ModelAttribute Post post,
                             @RequestParam(value = "files", required = false) List<MultipartFile> files,
                             @RequestParam("subredditId") Long subredditId,
                             @RequestParam("redirectUrl") String redirectUrl,
                             HttpSession session, RedirectAttributes ra) {
        try {
            String email = (String) session.getAttribute("userEmail");
            User user = userRepository.findByEmail(email)
                    .orElseThrow(() -> new RuntimeException("User not found"));

            List<MultipartFile> realFiles = (files == null) ? Collections.emptyList()
                    : files.stream().filter(f -> f != null && !f.isEmpty()).collect(Collectors.toList());

            postService.createPost(post, realFiles, user.getId(), subredditId);

            // 👇 dynamic redirect
            return "redirect:" + redirectUrl;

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
            User user = (email != null) ? userRepository.findByEmail(email).orElse(null) : null;

            if (sub.getVisibility() == Subreddit.Visibility.PRIVATE) {
                boolean allowed = user != null && (
                        sub.getMembers().stream().anyMatch(m -> m.getId().equals(user.getId()))
                        || sub.getCreatedBy().getId().equals(user.getId())
                );
                if (!allowed) return "redirect:/";
            }

            model.addAttribute("post", post);
            model.addAttribute("comments", commentService.getCommentsByPostId(id));
            model.addAttribute("newComment", "");
            model.addAttribute("sessionUserId", sessionUserId);
            model.addAttribute("commentCount", commentService.getTotalCommentCount(id));
            return "view-post";
        } catch (RuntimeException ex) {
            return "redirect:/";
        }
    }

    @GetMapping("/posts/create")
    public String showCreateForm(Model model, HttpSession session,
                                 @RequestParam(required = false) String subredditName,
                                 @RequestParam(required = false) String fromUser) {
        String email = (String) session.getAttribute("userEmail");
        User user = userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("User not found"));

        model.addAttribute("post", new Post());
        model.addAttribute("subreddits", subredditService.getAllowedSubreddits(user));

        // 1. Pass the name to the template for the JS auto-selector
        model.addAttribute("selectedSubredditName", subredditName);
        String redirectUrl = "/";

        if (fromUser != null) {
            // If coming from a profile: /u/username
            redirectUrl = "/u/" + fromUser;
        } else if (subredditName != null) {
            // If coming from a subreddit: /subreddits/r/name
            redirectUrl = "/subreddits/r/" + subredditName;
        }

        model.addAttribute("redirectUrl", redirectUrl);

        return "create-post";
    }

    @GetMapping("/posts/edit/{id}")
    public String showEditForm(@PathVariable Long id, Model model, HttpSession session, RedirectAttributes ra) {
        Post post = postService.getPostById(id);
        Long sessionUserId = (Long) session.getAttribute("userId");
        if (sessionUserId == null || post.getUser() == null || !sessionUserId.equals(post.getUser().getId())) {
            ra.addFlashAttribute("errorMessage", "You are not authorized to edit this post.");
            return "redirect:/posts/" + id;
        }
        model.addAttribute("post", post);
        return "edit-post";
    }

    @PostMapping("/posts/update/{id}")
    public String updatePost(@PathVariable Long id, @RequestParam("content") String content,
                             HttpSession session, RedirectAttributes ra) {
        try {
            Post post = postService.getPostById(id);
            Long sessionUserId = (Long) session.getAttribute("userId");
            if (sessionUserId == null || post.getUser() == null || !sessionUserId.equals(post.getUser().getId())) {
                ra.addFlashAttribute("errorMessage", "You are not authorized to edit this post.");
                return "redirect:/posts/" + id;
            }
            postService.updatePost(id, content);
            ra.addFlashAttribute("successMessage", "Post updated successfully!");
            return "redirect:/posts/" + id;
        } catch (RuntimeException ex) {
            ra.addFlashAttribute("errorMessage", "Could not update post: " + ex.getMessage());
            return "redirect:/posts/edit/" + id;
        }
    }

    @GetMapping("/posts/delete/{id}")
    public String deletePost(@PathVariable Long id, HttpSession session, RedirectAttributes ra,
                             @RequestParam(value = "from", defaultValue = "home") String from) {
        Post post = postService.getPostById(id);
        Long sessionUserId = (Long) session.getAttribute("userId");
        if (sessionUserId == null || post.getUser() == null || !sessionUserId.equals(post.getUser().getId())) {
            ra.addFlashAttribute("errorMessage", "You are not authorized to delete this post.");
            return "redirect:/posts/" + id;
        }
        postService.deletePost(id);
        if ("popular".equals(from)) {
            return "redirect:/popular";
        }
        if("news".equals(from)){
            return "redirect:/news";
        }
        return "redirect:/";
    }

    @PostMapping("/api/upload-inline")
    @ResponseBody
    public ResponseEntity<Map<String, String>> uploadInline(@RequestParam("file") MultipartFile file) {
        try {
            return ResponseEntity.ok(Collections.singletonMap("url", cloudinaryService.uploadFile(file)));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Collections.singletonMap("error", e.getMessage()));
        }
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    /**
     * Builds the JSON payload for one page of posts.
     *
     * @param postsPage the DB-paginated page (already the right slice)
     * @param viewer    logged-in user, or null for anonymous — used to resolve userVote
     */
    private Map<String, Object> buildPageResponse(Page<Post> postsPage, User viewer) {
        List<Map<String, Object>> items = postsPage.getContent().stream().map(post -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id",            post.getId());
            m.put("title",         post.getTitle());
            m.put("content",       post.getContent());
            m.put("postType",      post.getPostType() != null ? post.getPostType().name() : null);
            m.put("linkURL",       post.getLinkURL());
            m.put("upvoteCount",   post.getUpvoteCount());
            m.put("downvoteCount", post.getDownvoteCount());
            m.put("createdAt",     post.getCreatedAt() != null ? post.getCreatedAt().toString() : null);
            m.put("subredditName",    post.getSubreddit() != null ? post.getSubreddit().getName()    : null);
            m.put("subredditLogoUrl", post.getSubreddit() != null ? post.getSubreddit().getLogoUrl() : null);
            m.put("authorUsername",   post.getUser() != null ? post.getUser().getUsername() : null);
            m.put("authorId",         post.getUser() != null ? post.getUser().getId()       : null);
            m.put("commentCount",     post.getComments() != null ? post.getComments().size() : 0);

            // ── userVote: 1, -1, or 0 — drives active state on vote buttons in JS
            int userVote = 0;
            if (viewer != null && post.getVotes() != null) {
                userVote = post.getVotes().stream()
                        .filter(v -> v.getUser() != null && v.getUser().getId().equals(viewer.getId()))
                        .mapToInt(v -> v.getValue())
                        .findFirst()
                        .orElse(0);
            }
            m.put("userVote", userVote);

            // ── Media list
            List<Map<String, String>> media = post.getMediaList() != null
                    ? post.getMediaList().stream().map(md -> {
                Map<String, String> mm = new HashMap<>();
                mm.put("url",  md.getUrl());
                mm.put("type", md.getType() != null ? md.getType().name() : "IMAGE");
                return mm;
            }).toList()
                    : List.of();
            m.put("media", media);

            return m;
        }).toList();

        return Map.of(
                "posts",      items,
                "hasMore",    postsPage.hasNext(),
                "page",       postsPage.getNumber(),
                "totalCount", postsPage.getTotalElements()
        );
    }
}
