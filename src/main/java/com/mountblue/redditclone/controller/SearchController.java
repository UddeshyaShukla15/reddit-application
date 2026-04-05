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
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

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

    // ── Global search ─────────────────────────────────────────────────────────
    @GetMapping("/search")
    public String globalSearch(@RequestParam(value = "q", defaultValue = "") String q,
                               @RequestParam(value = "type", defaultValue = "posts") String type,
                               Model model, HttpSession session) {
        addCommonAttributes(model, q, type, session);
        model.addAttribute("searchScope", "global");
        model.addAttribute("scopeLabel", null);
        model.addAttribute("scopePrefix", null);

        populateResults(model, q, type, null, null, session);
        return "search-results";
    }

    // ── User-scoped search ────────────────────────────────────────────────────
    @GetMapping("/u/{username}/search")
    public String userSearch(@PathVariable String username,
                             @RequestParam(value = "q", defaultValue = "") String q,
                             @RequestParam(value = "type", defaultValue = "posts") String type,
                             Model model, HttpSession session) {
        addCommonAttributes(model, q, type, session);
        model.addAttribute("searchScope", "user");
        model.addAttribute("scopeLabel", "u/" + username);
        model.addAttribute("scopePrefix", "/u/" + username);
        model.addAttribute("scopeUsername", username);

        populateResults(model, q, type, username, null, session);
        return "search-results";
    }

    // ── Subreddit-scoped search ───────────────────────────────────────────────
    @GetMapping("/subreddits/r/{name}/search")
    public String subredditSearch(@PathVariable String name,
                                  @RequestParam(value = "q", defaultValue = "") String q,
                                  @RequestParam(value = "type", defaultValue = "posts") String type,
                                  Model model, HttpSession session) {
        addCommonAttributes(model, q, type, session);
        model.addAttribute("searchScope", "subreddit");
        model.addAttribute("scopeLabel", "r/" + name);
        model.addAttribute("scopePrefix", "/subreddits/r/" + name);
        model.addAttribute("scopeSubredditName", name);

        populateResults(model, q, type, null, name, session);
        return "search-results";
    }

    // ── Helpers ───────────────────────────────────────────────────────────────
    private void addCommonAttributes(Model model, String q, String type, HttpSession session) {
        model.addAttribute("q", q);
        model.addAttribute("type", type);
        Long sessionUserId = (Long) session.getAttribute("userId");
        model.addAttribute("sessionUserId", sessionUserId);
    }

    private void populateResults(Model model, String q, String type,
                                 String username, String subredditName, HttpSession session) {

        User viewer = (User) session.getAttribute("loggedInUser");

        if (q == null || q.isBlank()) {
            model.addAttribute("posts", List.of());
            model.addAttribute("communities", List.of());
            model.addAttribute("comments", List.of());
            model.addAttribute("people", List.of());
            return;
        }

        switch (type) {
            case "communities" -> {
                List<Subreddit> communities = subredditRepository.searchByNameOrDescription(q);
                model.addAttribute("communities", communities);
            }
            case "comments" -> {
                List<Comment> comments = username != null
                        ? commentRepository.searchByUser(username, q)
                        : subredditName != null
                        ? commentRepository.searchBySubreddit(subredditName, q)
                        : commentRepository.searchGlobal(q);

                List<Comment> filteredComments = comments.stream()
                        .filter(comment -> {
                            Subreddit sub = comment.getPost().getSubreddit();
                            if (sub.getVisibility() == Subreddit.Visibility.PUBLIC) return true;
                            if (viewer == null) return false;
                            if (sub.getCreatedBy().equals(viewer)) return true;
                            return subredditRepository.isMember(sub.getId(), viewer.getId());
                        })
                        .toList();

                model.addAttribute("comments", filteredComments);
            }
            case "people" -> {
                List<User> people = userRepository.searchByUsername(q);
                model.addAttribute("people", people);
            }
            default -> { // posts
                List<Post> posts = username != null
                        ? postRepository.searchByUser(username, q)
                        : subredditName != null
                        ? postRepository.searchBySubreddit(subredditName, q)
                        : postRepository.searchGlobal(q);

                List<Post> filteredPosts = posts.stream()
                        .filter(post -> {
                            Subreddit sub = post.getSubreddit();
                            if (sub.getVisibility() == Subreddit.Visibility.PUBLIC) return true;
                            if (viewer == null) return false;
                            if (sub.getCreatedBy().equals(viewer)) return true;
                            return subredditRepository.isMember(sub.getId(), viewer.getId());
                        })
                        .toList();

                model.addAttribute("posts", filteredPosts);
            }
        }
    }

//    private void populateResults(Model model, String q, String type,
//                                 String username, String subredditName, HttpSession session) {
//
//        User viewer = (User) session.getAttribute("loggedInUser");
//
//        if (q == null || q.isBlank()) {
//            model.addAttribute("posts", List.of());
//            model.addAttribute("communities", List.of());
//            model.addAttribute("comments", List.of());
//            model.addAttribute("people", List.of());
//            return;
//        }
//
//        switch (type) {
//            case "communities" -> {
//                List<Subreddit> communities = subredditRepository.searchByNameOrDescription(q);
//                model.addAttribute("communities", communities);
//            }
//            case "comments" -> {
//                List<Comment> comments = username != null
//                        ? commentRepository.searchByUser(username, q)
//                        : subredditName != null
//                        ? commentRepository.searchBySubreddit(subredditName, q)
//                        : commentRepository.searchGlobal(q);
//                List<Comment> filteredComments = comments.stream()
//                        .filter(comment -> {
//
//                            Subreddit sub = comment.getPost().getSubreddit();
//
//                            if (sub.getVisibility() == Subreddit.Visibility.PUBLIC) {
//                                return true;
//                            }
//
//                            return viewer != null && (
//                                    sub.getMembers().contains(viewer)
//                                            || sub.getCreatedBy().equals(viewer)
//                            );
//                        })
//                        .toList();
//
//                model.addAttribute("comments", filteredComments);
//            }
//            case "people" -> {
//                List<User> people = userRepository.searchByUsername(q);
//                model.addAttribute("people", people);
//            }
//            default -> { // posts
//                List<Post> posts = username != null
//                        ? postRepository.searchByUser(username, q)
//                        : subredditName != null
//                        ? postRepository.searchBySubreddit(subredditName, q)
//                        : postRepository.searchGlobal(q);
//                List<Post> filteredPosts = posts.stream()
//                        .filter(post -> {
//                            Subreddit sub = post.getSubreddit();
//                            if (sub.getVisibility() == Subreddit.Visibility.PUBLIC) return true;
//                            if (viewer == null) return false;
//                            if (sub.getCreatedBy().equals(viewer)) return true;
//                            return subredditRepository.isMember(sub.getId(), viewer.getId());
//                        })
//
//                model.addAttribute("posts", filteredPosts);
//            }
//        }
//    }
}
