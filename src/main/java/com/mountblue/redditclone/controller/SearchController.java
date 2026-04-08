package com.mountblue.redditclone.controller;

import com.mountblue.redditclone.entity.Comment;
import com.mountblue.redditclone.entity.Post;
import com.mountblue.redditclone.entity.Subreddit;
import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.repository.CommentRepository;
import com.mountblue.redditclone.repository.PostRepository;
import com.mountblue.redditclone.repository.SubredditRepository;
import com.mountblue.redditclone.repository.UserRepository;
import com.mountblue.redditclone.service.PostService;
import jakarta.servlet.http.HttpSession;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@Controller
public class SearchController {

    private final PostRepository postRepository;
    private final SubredditRepository subredditRepository;
    private final CommentRepository commentRepository;
    private final UserRepository userRepository;

    public SearchController(PostRepository postRepository,
                            SubredditRepository subredditRepository,
                            CommentRepository commentRepository,
                            UserRepository userRepository) {
        this.postRepository = postRepository;
        this.subredditRepository = subredditRepository;
        this.commentRepository = commentRepository;
        this.userRepository = userRepository;
    }

    // ── Page renders ─────────────────────────────────────────────────────────

    @GetMapping("/search")
    public String globalSearch(@RequestParam(defaultValue = "") String q,
                               @RequestParam(defaultValue = "posts") String type,
                               Model model, HttpSession session) {
        addCommonAttributes(model, q, type, session);
        model.addAttribute("searchScope", "global");
        model.addAttribute("scopeLabel", null);
        model.addAttribute("scopePrefix", null);
        populateFirstPage(model, q, type, null, null, session);
        return "search-results";
    }

    @GetMapping("/u/{username}/search")
    public String userSearch(@PathVariable String username,
                             @RequestParam(defaultValue = "") String q,
                             @RequestParam(defaultValue = "posts") String type,
                             Model model, HttpSession session) {
        addCommonAttributes(model, q, type, session);
        model.addAttribute("searchScope", "user");
        model.addAttribute("scopeLabel", "u/" + username);
        model.addAttribute("scopePrefix", "/u/" + username);
        model.addAttribute("scopeUsername", username);
        populateFirstPage(model, q, type, username, null, session);
        return "search-results";
    }

    @GetMapping("/subreddits/r/{name}/search")
    public String subredditSearch(@PathVariable String name,
                                  @RequestParam(defaultValue = "") String q,
                                  @RequestParam(defaultValue = "posts") String type,
                                  Model model, HttpSession session) {
        addCommonAttributes(model, q, type, session);
        model.addAttribute("searchScope", "subreddit");
        model.addAttribute("scopeLabel", "r/" + name);
        model.addAttribute("scopePrefix", "/subreddits/r/" + name);
        model.addAttribute("scopeSubredditName", name);
        populateFirstPage(model, q, type, null, name, session);
        return "search-results";
    }

    // ── Infinite-scroll JSON endpoint ─────────────────────────────────────────

    /**
     * Returns a JSON page of search results.
     * Params:
     *   q          – search query
     *   type       – posts | comments | communities | people
     *   page       – 0-based page index
     *   scope      – global | user | subreddit
     *   username   – required when scope=user
     *   subredditName – required when scope=subreddit
     */
    @GetMapping("/api/search")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> searchPage(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "posts") String type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "global") String scope,
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String subredditName,
            HttpSession session) {

        if (q.isBlank()) {
            return ResponseEntity.ok(Map.of("items", List.of(), "hasMore", false, "page", 0));
        }

        User viewer = (User) session.getAttribute("loggedInUser");
        PageRequest pageable = PageRequest.of(page, PostService.PAGE_SIZE);

        return switch (type) {
            case "communities" -> {
                Page<Subreddit> result = subredditRepository.searchByNameOrDescriptionPaged(q, pageable);
                yield ResponseEntity.ok(buildSubredditPage(result));
            }
            case "comments" -> {
                Page<Comment> result = resolveCommentSearch(scope, username, subredditName, q, viewer, pageable);
                yield ResponseEntity.ok(buildCommentPage(result));
            }
            case "people" -> {
                Page<User> result = userRepository.searchByUsernamePaged(q, pageable);
                yield ResponseEntity.ok(buildPeoplePage(result));
            }
            default -> { // posts
                Page<Post> result = resolvePostSearch(scope, username, subredditName, q, viewer, pageable);
                yield ResponseEntity.ok(buildPostPage(result));
            }
        };
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private void addCommonAttributes(Model model, String q, String type, HttpSession session) {
        model.addAttribute("q", q);
        model.addAttribute("type", type);
        model.addAttribute("sessionUserId", session.getAttribute("userId"));
    }

    private void populateFirstPage(Model model, String q, String type,
                                   String username, String subredditName, HttpSession session) {
        if (q == null || q.isBlank()) {
            model.addAttribute("posts", List.of());
            model.addAttribute("communities", List.of());
            model.addAttribute("comments", List.of());
            model.addAttribute("people", List.of());
            model.addAttribute("hasMore", false);
            model.addAttribute("totalCount", 0);
            return;
        }

        User viewer = (User) session.getAttribute("loggedInUser");
        PageRequest pageable = PageRequest.of(0, PostService.PAGE_SIZE);

        switch (type) {
            case "communities" -> {
                Page<Subreddit> result = subredditRepository.searchByNameOrDescriptionPaged(q, pageable);
                model.addAttribute("communities", result.getContent());
                model.addAttribute("hasMore", result.hasNext());
                model.addAttribute("totalCount", result.getTotalElements());
            }
            case "comments" -> {
                String scope = username != null ? "user" : subredditName != null ? "subreddit" : "global";
                Page<Comment> result = resolveCommentSearch(scope, username, subredditName, q, viewer, pageable);
                model.addAttribute("comments", result.getContent());
                model.addAttribute("hasMore", result.hasNext());
                model.addAttribute("totalCount", result.getTotalElements());
            }
            case "people" -> {
                Page<User> result = userRepository.searchByUsernamePaged(q, pageable);
                model.addAttribute("people", result.getContent());
                model.addAttribute("hasMore", result.hasNext());
                model.addAttribute("totalCount", result.getTotalElements());
            }
            default -> {
                Page<Post> result = resolvePostSearch(
                        username != null ? "user" : subredditName != null ? "subreddit" : "global",
                        username, subredditName, q, viewer, pageable);
                model.addAttribute("posts", result.getContent());
                model.addAttribute("hasMore", result.hasNext());
                model.addAttribute("totalCount", result.getTotalElements());
            }
        }
    }

    private Page<Post> resolvePostSearch(String scope, String username, String subredditName,
                                         String q, User viewer, PageRequest pageable) {
        if ("user".equals(scope) && username != null) {
            return viewer != null
                    ? postRepository.searchByUserForViewer(username, q, viewer.getId(), pageable)
                    : postRepository.searchByUserPublic(username, q, pageable);
        }
        if ("subreddit".equals(scope) && subredditName != null) {
            return postRepository.searchBySubredditPaged(subredditName, q, pageable);
        }
        return viewer != null
                ? postRepository.searchGlobalForViewer(q, viewer.getId(), pageable)
                : postRepository.searchGlobalPublic(q, pageable);
    }

    private Page<Comment> resolveCommentSearch(String scope, String username, String subredditName,
                                               String q, User viewer, PageRequest pageable) {
        if ("user".equals(scope) && username != null) {
            return viewer != null
                    ? commentRepository.searchByUserForViewer(username, q, viewer.getId(), pageable)
                    : commentRepository.searchByUserPublic(username, q, pageable);
        }
        if ("subreddit".equals(scope) && subredditName != null) {
            return commentRepository.searchBySubredditPaged(subredditName, q, pageable);
        }
        return viewer != null
                ? commentRepository.searchGlobalForViewer(q, viewer.getId(), pageable)
                : commentRepository.searchGlobalPublic(q, pageable);
    }

    // ── JSON serialisers ──────────────────────────────────────────────────────

    private Map<String, Object> buildPostPage(Page<Post> result) {
        List<Map<String, Object>> items = result.getContent().stream().map(p -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.getId());
            m.put("title", p.getTitle());
            m.put("content", p.getContent());
            m.put("upvoteCount", p.getUpvoteCount());
            m.put("createdAt", p.getCreatedAt() != null ? p.getCreatedAt().toString() : null);
            m.put("subredditName", p.getSubreddit() != null ? p.getSubreddit().getName() : null);
            m.put("authorUsername", p.getUser() != null ? p.getUser().getUsername() : null);
            m.put("commentCount", p.getComments() != null ? p.getComments().size() : 0);
            return m;
        }).toList();
        return Map.of("items", items, "hasMore", result.hasNext(), "page", result.getNumber(),
                "totalCount", result.getTotalElements());
    }

    private Map<String, Object> buildCommentPage(Page<Comment> result) {
        List<Map<String, Object>> items = result.getContent().stream().map(c -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("text", c.getText());
            m.put("postId", c.getPost().getId());
            m.put("postTitle", c.getPost().getTitle());
            m.put("subredditName", c.getPost().getSubreddit().getName());
            m.put("authorUsername", c.getUser() != null ? c.getUser().getUsername() : null);
            m.put("createdAt", c.getCreatedAt() != null ? c.getCreatedAt().toString() : null);
            return m;
        }).toList();
        return Map.of("items", items, "hasMore", result.hasNext(), "page", result.getNumber(),
                "totalCount", result.getTotalElements());
    }

    private Map<String, Object> buildSubredditPage(Page<Subreddit> result) {
        List<Map<String, Object>> items = result.getContent().stream().map(s -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", s.getName());
            m.put("description", s.getDescription());
            m.put("logoUrl", s.getLogoUrl());
            m.put("memberCount", s.getMembers().size());
            return m;
        }).toList();
        return Map.of("items", items, "hasMore", result.hasNext(), "page", result.getNumber(),
                "totalCount", result.getTotalElements());
    }

    private Map<String, Object> buildPeoplePage(Page<User> result) {
        List<Map<String, Object>> items = result.getContent().stream().map(u -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("username", u.getUsername());
            m.put("bio", u.getBio());
            m.put("profileImageUrl", u.getProfileImageUrl());
            return m;
        }).toList();
        return Map.of("items", items, "hasMore", result.hasNext(), "page", result.getNumber(),
                "totalCount", result.getTotalElements());
    }
}
