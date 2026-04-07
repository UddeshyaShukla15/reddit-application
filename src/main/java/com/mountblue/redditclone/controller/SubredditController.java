package com.mountblue.redditclone.controller;

import com.mountblue.redditclone.entity.*;
import com.mountblue.redditclone.service.CategoryService;
import com.mountblue.redditclone.service.PostService;
import com.mountblue.redditclone.service.SubredditService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.*;

@Controller
@RequestMapping("/subreddits")
public class SubredditController {

    private static final int PAGE_SIZE = 10;

    final private SubredditService subredditService;
    final private PostService postService;
    final private CategoryService categoryService;

    public SubredditController(SubredditService subredditService, CategoryService categoryService,
                               PostService postService) {
        this.subredditService = subredditService;
        this.categoryService = categoryService;
        this.postService = postService;
    }

    @GetMapping("/create")
    public String showCreateForm(HttpSession session, Model model) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";
        model.addAttribute("subreddit", new Subreddit());
        model.addAttribute("categories", categoryService.getAllCategories());
        return "create-subreddit";
    }

    @PostMapping("/create")
    public String createSubreddit(@ModelAttribute Subreddit subreddit,
                                  @RequestParam(value = "bannerFile", required = false) MultipartFile bannerFile,
                                  @RequestParam(value = "logoFile", required = false) MultipartFile logoFile,
                                  @RequestParam(value = "categoryId", required = false) Long categoryId,
                                  HttpSession session, Model model) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";
        try {
            subredditService.createSubreddit(subreddit, user, bannerFile, logoFile, categoryId);
            return "redirect:/subreddits/r/" + subreddit.getName();
        } catch (Exception e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("subreddit", subreddit);
            model.addAttribute("categories", categoryService.getAllCategories());
            return "create-subreddit";
        }
    }

    @GetMapping("/{id}")
    public String viewSubreddit(@PathVariable Long id, Model model) {
        Subreddit subreddit = subredditService.getSubredditById(id)
                .orElseThrow(() -> new RuntimeException("Subreddit not found"));
        model.addAttribute("subreddit", subreddit);
        return "subreddit-view";
    }

    @GetMapping("/r/{name}")
    public String viewSubredditByName(@PathVariable String name, HttpSession session, Model model) {
        Subreddit subreddit = subredditService.getSubredditByName(name).orElseThrow();
        User user = (User) session.getAttribute("loggedInUser");

        boolean isMember = false, hasPendingRequest = false, isOwner = false;
        if (user != null) {
            isMember = subredditService.isMember(user.getId(), subreddit.getId());
            hasPendingRequest = subredditService.hasPendingRequest(user.getId(), subreddit.getId());
            isOwner = subreddit.getCreatedBy().getId().equals(user.getId());
            model.addAttribute("sessionUserId", user.getId());
        }

        boolean canView = subreddit.getVisibility() == Subreddit.Visibility.PUBLIC || isMember || isOwner;
        List<Post> allPosts = canView ? postService.getPostsBySubreddit(subreddit.getId()) : List.of();

        if (!canView) model.addAttribute("isPrivate", true);

        model.addAttribute("subreddit", subreddit);
        model.addAttribute("posts", slice(allPosts, 0));
        model.addAttribute("hasMore", allPosts.size() > PAGE_SIZE);
        model.addAttribute("totalCount", allPosts.size());
        model.addAttribute("isMember", isMember);
        model.addAttribute("isOwner", isOwner);
        model.addAttribute("hasPendingRequest", hasPendingRequest);
        model.addAttribute("memberCount", subreddit.getMembers().size());
        model.addAttribute("searchScope", "subreddit");
        model.addAttribute("scopeLabel", "r/" + name);
        model.addAttribute("scopeSubredditName", name);
        model.addAttribute("scopeUsername", null);
        return "subreddit-view";
    }

    @PostMapping("/r/{name}/edit-banner")
    public String updateBanner(@PathVariable String name,
                               @RequestParam("bannerFile") MultipartFile file,
                               HttpSession session) {

        User user = (User) session.getAttribute("loggedInUser");
        subredditService.updateBanner(name, user.getId(), file);

        return "redirect:/subreddits/r/" + name;
    }

    @PostMapping("/r/{name}/edit-logo")
    public String updateLogo(@PathVariable String name,
                             @RequestParam("logoFile") MultipartFile file,
                             HttpSession session) {

        User user = (User) session.getAttribute("loggedInUser");
        subredditService.updateLogo(name, user.getId(), file);

        return "redirect:/subreddits/r/" + name;
    }

    // ── Infinite-scroll JSON endpoint for subreddit posts ────────────────────

    @GetMapping("/r/{name}/posts/page")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getSubredditPostsPage(
            @PathVariable String name,
            @RequestParam(defaultValue = "0") int page,
            HttpSession session) {

        Subreddit subreddit = subredditService.getSubredditByName(name).orElse(null);
        if (subreddit == null) return ResponseEntity.notFound().build();

        User user = (User) session.getAttribute("loggedInUser");
        boolean isMember = user != null && subredditService.isMember(user.getId(), subreddit.getId());
        boolean isOwner = user != null && subreddit.getCreatedBy().getId().equals(user.getId());
        boolean canView = subreddit.getVisibility() == Subreddit.Visibility.PUBLIC || isMember || isOwner;

        if (!canView) return ResponseEntity.ok(Map.of("posts", List.of(), "hasMore", false));

        List<Post> allPosts = postService.getPostsBySubreddit(subreddit.getId());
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
            m.put("subredditName", subreddit.getName());
            m.put("authorUsername", post.getUser() != null ? post.getUser().getUsername() : null);
            m.put("authorId", post.getUser() != null ? post.getUser().getId() : null);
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

        return ResponseEntity.ok(Map.of("posts", items, "hasMore", hasMore, "page", page,
                "totalCount", allPosts.size()));
    }

    // ── Remaining subreddit actions (unchanged) ───────────────────────────────

    @GetMapping("/exploreCommunities")
    public String exploreCommunities(Model model) {
        List<Category> categories = categoryService.getAllCategories();
        Map<Category, List<Subreddit>> categoryMap = new HashMap<>();
        for (Category c : categories) categoryMap.put(c, subredditService.getSubredditsByCategory(c.getId()));
        model.addAttribute("categoryMap", categoryMap);
        return "explore-communities";
    }

    @PostMapping("/join/{id}")
    public String join(@PathVariable Long id, HttpSession session) {
        subredditService.joinSubreddit(id, (Long) session.getAttribute("userId"));
        Subreddit s = subredditService.getSubredditById(id).orElseThrow();
        return "redirect:/subreddits/r/" + s.getName();
    }

    @PostMapping("/leave/{id}")
    public String leave(@PathVariable Long id, HttpSession session) {
        subredditService.leaveSubreddit(id, (Long) session.getAttribute("userId"));
        Subreddit s = subredditService.getSubredditById(id).orElseThrow();
        return "redirect:/subreddits/r/" + s.getName();
    }

    @GetMapping("/r/{name}/requests")
    public String viewJoinRequests(@PathVariable String name, HttpSession session, Model model) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";
        Subreddit subreddit = subredditService.getSubredditByName(name).orElseThrow();
        if (!subreddit.getCreatedBy().getId().equals(user.getId())) return "redirect:/subreddits/r/" + name;
        model.addAttribute("subreddit", subreddit);
        model.addAttribute("pendingRequests", subredditService.getPendingRequests(subreddit.getId()));
        return "join-requests";
    }

    @PostMapping("/requests/{requestId}/accept")
    public String acceptRequest(@PathVariable Long requestId,
                                @RequestParam(defaultValue = "requests") String from, HttpSession session) {
        if (session.getAttribute("loggedInUser") == null) return "redirect:/login";
        String subredditName = subredditService.getSubredditByRequestId(requestId);
        subredditService.acceptRequest(requestId);
        return "notifications".equals(from) ? "redirect:/notifications"
                : "redirect:/subreddits/r/" + subredditName + "/requests";
    }

    @PostMapping("/requests/{requestId}/reject")
    public String rejectRequest(@PathVariable Long requestId,
                                @RequestParam(defaultValue = "requests") String from, HttpSession session) {
        if (session.getAttribute("loggedInUser") == null) return "redirect:/login";
        String subredditName = subredditService.getSubredditByRequestId(requestId);
        subredditService.rejectRequest(requestId);
        return "notifications".equals(from) ? "redirect:/notifications"
                : "redirect:/subreddits/r/" + subredditName + "/requests";
    }

    @PostMapping("/r/{name}/remove/{userId}")
    public String removeMember(@PathVariable String name, @PathVariable Long userId, HttpSession session) {
        User owner = (User) session.getAttribute("loggedInUser");
        if (owner == null) return "redirect:/login";
        Subreddit subreddit = subredditService.getSubredditByName(name).orElseThrow();
        subredditService.removeMember(subreddit.getId(), userId, owner.getId());
        return "redirect:/subreddits/r/" + name + "/requests";
    }

    private <T> List<T> slice(List<T> list, int pageNum) {
        int from = pageNum * PAGE_SIZE;
        if (from >= list.size()) return List.of();
        return list.subList(from, Math.min(from + PAGE_SIZE, list.size()));
    }

    @GetMapping("/delete/{id}")
    public String deletePostSubreddit(@PathVariable Long id, HttpSession session, RedirectAttributes ra) {
        Post post = postService.getPostById(id);
        String subredditName = post.getSubreddit().getName();
        Long sessionUserId = (Long) session.getAttribute("userId");

        // Block non-authors from deleting directly via URL
        if (sessionUserId == null  || post.getUser() == null ||
        !sessionUserId.equals(post.getUser().getId())) {
            ra.addFlashAttribute("errorMessage",
                    "You are not authorized to delete this post.");
            return "redirect:/subreddits/r/" + subredditName;
        }

        postService.deletePost(id);
        return "redirect:/subreddits/r/"  +  subredditName;
    }
}