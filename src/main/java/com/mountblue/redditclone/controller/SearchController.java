package com.mountblue.redditclone.controller;

import com.mountblue.redditclone.entity.Comment;
import com.mountblue.redditclone.entity.Post;
import com.mountblue.redditclone.entity.Subreddit;
import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.repository.CommentRepository;
import com.mountblue.redditclone.repository.PostRepository;
import com.mountblue.redditclone.repository.SubredditRepository;
import com.mountblue.redditclone.repository.UserRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@Controller
public class SearchController {

    private static final int PAGE_SIZE = 10;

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

        return switch (type) {
            case "communities" -> {
                List<Subreddit> all = subredditRepository.searchByNameOrDescription(q);
                yield ResponseEntity.ok(buildSubredditPage(all, page));
            }
            case "comments" -> {
                List<Comment> all = "user".equals(scope) && username != null
                        ? commentRepository.searchByUser(username, q)
                        : "subreddit".equals(scope) && subredditName != null
                        ? commentRepository.searchBySubreddit(subredditName, q)
                        : commentRepository.searchGlobal(q);
                List<Comment> filtered = all.stream()
                        .filter(c -> isVisible(c.getPost().getSubreddit(), viewer))
                        .toList();
                yield ResponseEntity.ok(buildCommentPage(filtered, page));
            }
            case "people" -> {
                List<User> all = userRepository.searchByUsername(q);
                yield ResponseEntity.ok(buildPeoplePage(all, page));
            }
            default -> { // posts
                List<Post> all = "user".equals(scope) && username != null
                        ? postRepository.searchByUser(username, q)
                        : "subreddit".equals(scope) && subredditName != null
                        ? postRepository.searchBySubreddit(subredditName, q)
                        : postRepository.searchGlobal(q);
                List<Post> filtered = all.stream()
                        .filter(p -> isVisible(p.getSubreddit(), viewer))
                        .toList();
                yield ResponseEntity.ok(buildPostPage(filtered, page));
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

        switch (type) {
            case "communities" -> {
                List<Subreddit> all = subredditRepository.searchByNameOrDescription(q);
                model.addAttribute("communities", slice(all, 0));
                model.addAttribute("hasMore", all.size() > PAGE_SIZE);
                model.addAttribute("totalCount", all.size());
            }
            case "comments" -> {
                List<Comment> all = username != null
                        ? commentRepository.searchByUser(username, q)
                        : subredditName != null
                        ? commentRepository.searchBySubreddit(subredditName, q)
                        : commentRepository.searchGlobal(q);
                List<Comment> filtered = all.stream().filter(c -> isVisible(c.getPost().getSubreddit(), viewer)).toList();
                model.addAttribute("comments", slice(filtered, 0));
                model.addAttribute("hasMore", filtered.size() > PAGE_SIZE);
                model.addAttribute("totalCount", filtered.size());
            }
            case "people" -> {
                List<User> all = userRepository.searchByUsername(q);
                model.addAttribute("people", slice(all, 0));
                model.addAttribute("hasMore", all.size() > PAGE_SIZE);
                model.addAttribute("totalCount", all.size());
            }
            default -> {
                List<Post> all = username != null
                        ? postRepository.searchByUser(username, q)
                        : subredditName != null
                        ? postRepository.searchBySubreddit(subredditName, q)
                        : postRepository.searchGlobal(q);
                List<Post> filtered = all.stream().filter(p -> isVisible(p.getSubreddit(), viewer)).toList();
                model.addAttribute("posts", slice(filtered, 0));
                model.addAttribute("hasMore", filtered.size() > PAGE_SIZE);
                model.addAttribute("totalCount", filtered.size());
            }
        }
    }

    private boolean isVisible(Subreddit sub, User viewer) {
        if (sub.getVisibility() == Subreddit.Visibility.PUBLIC) return true;
        if (viewer == null) return false;
        if (sub.getCreatedBy().equals(viewer)) return true;
        return subredditRepository.isMember(sub.getId(), viewer.getId());
    }

    private <T> List<T> slice(List<T> list, int pageNum) {
        int from = pageNum * PAGE_SIZE;
        if (from >= list.size()) return List.of();
        return list.subList(from, Math.min(from + PAGE_SIZE, list.size()));
    }

    // ── JSON serialisers ──────────────────────────────────────────────────────

    private Map<String, Object> buildPostPage(List<Post> all, int pageNum) {
        List<Post> sliced = slice(all, pageNum);
        List<Map<String, Object>> items = sliced.stream().map(p -> {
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
        return Map.of("items", items, "hasMore", (pageNum + 1) * PAGE_SIZE < all.size(), "page", pageNum);
    }

    private Map<String, Object> buildCommentPage(List<Comment> all, int pageNum) {
        List<Comment> sliced = slice(all, pageNum);
        List<Map<String, Object>> items = sliced.stream().map(c -> {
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
        return Map.of("items", items, "hasMore", (pageNum + 1) * PAGE_SIZE < all.size(), "page", pageNum);
    }

    private Map<String, Object> buildSubredditPage(List<Subreddit> all, int pageNum) {
        List<Subreddit> sliced = slice(all, pageNum);
        List<Map<String, Object>> items = sliced.stream().map(s -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", s.getName());
            m.put("description", s.getDescription());
            m.put("logoUrl", s.getLogoUrl());
            m.put("memberCount", s.getMembers().size());
            return m;
        }).toList();
        return Map.of("items", items, "hasMore", (pageNum + 1) * PAGE_SIZE < all.size(), "page", pageNum);
    }

    private Map<String, Object> buildPeoplePage(List<User> all, int pageNum) {
        List<User> sliced = slice(all, pageNum);
        List<Map<String, Object>> items = sliced.stream().map(u -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("username", u.getUsername());
            m.put("bio", u.getBio());
            m.put("profileImageUrl", u.getProfileImageUrl());
            return m;
        }).toList();
        return Map.of("items", items, "hasMore", (pageNum + 1) * PAGE_SIZE < all.size(), "page", pageNum);
    }
}
