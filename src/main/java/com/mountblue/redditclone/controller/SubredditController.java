package com.mountblue.redditclone.controller;

import com.mountblue.redditclone.entity.*;
import com.mountblue.redditclone.service.CategoryService;
import com.mountblue.redditclone.service.PostService;
import com.mountblue.redditclone.service.SubredditService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/subreddits")
public class SubredditController {

    final private SubredditService subredditService;

    final private PostService postService;

    final private CategoryService categoryService;

    public SubredditController(SubredditService subredditService, CategoryService categoryService, PostService postService) {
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
    public String createSubreddit(
            @ModelAttribute Subreddit subreddit,
            @RequestParam(value = "bannerFile", required = false) MultipartFile bannerFile,
            @RequestParam(value = "logoFile",   required = false) MultipartFile logoFile,
            @RequestParam(value = "categoryId", required = false) Long categoryId,
            HttpSession session,
            Model model) {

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

        boolean isMember = false;
        boolean hasPendingRequest = false;
        boolean isOwner = false;

        if (user != null) {
            isMember = subredditService.isMember(user.getId(), subreddit.getId());
            hasPendingRequest = subredditService.hasPendingRequest(user.getId(), subreddit.getId());
            isOwner = subreddit.getCreatedBy().getId().equals(user.getId());
            model.addAttribute("sessionUserId", user.getId());
        }

        List<Post> posts = List.of();
        if (subreddit.getVisibility() == Subreddit.Visibility.PUBLIC) {
            posts = postService.getPostsBySubreddit(subreddit.getId());
        } else if (isMember || isOwner) {
            posts = postService.getPostsBySubreddit(subreddit.getId());
        } else {
            model.addAttribute("isPrivate", true);
        }

        model.addAttribute("subreddit", subreddit);
        model.addAttribute("posts", posts);
        model.addAttribute("isMember", isMember);
        model.addAttribute("isOwner", isOwner);
        model.addAttribute("hasPendingRequest", hasPendingRequest);
        model.addAttribute("memberCount", subreddit.getMembers().size());

        // search scope for topbar
        model.addAttribute("searchScope",       "subreddit");
        model.addAttribute("scopeLabel",         "r/" + name);
        model.addAttribute("scopeSubredditName", name);
        model.addAttribute("scopeUsername",      null);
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

    @GetMapping("/exploreCommunities")
    public String exploreCommunities(Model model) {

        List<Category> categories = categoryService.getAllCategories();

        Map<Category, List<Subreddit>> categoryMap = new HashMap<>();

        for (Category category : categories) {
            List<Subreddit> subs = subredditService.getSubredditsByCategory(category.getId());
            categoryMap.put(category, subs);
        }

        model.addAttribute("categoryMap", categoryMap);
        return "explore-communities";
    }

    @PostMapping("/join/{id}")
    public String join(@PathVariable Long id, HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        subredditService.joinSubreddit(id, userId);
        Subreddit subreddit = subredditService.getSubredditById(id)
                .orElseThrow(() -> new RuntimeException("Subreddit not found"));
        return "redirect:/subreddits/r/" + subreddit.getName();
    }

    @PostMapping("/leave/{id}")
    public String leave(@PathVariable Long id, HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");
        subredditService.leaveSubreddit(id, userId);
        Subreddit subreddit = subredditService.getSubredditById(id)
                .orElseThrow(() -> new RuntimeException("Subreddit not found"));
        return "redirect:/subreddits/r/" + subreddit.getName();
    }

    @GetMapping("/r/{name}/requests")
    public String viewJoinRequests(@PathVariable String name, HttpSession session, Model model) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";

        Subreddit subreddit = subredditService.getSubredditByName(name).orElseThrow();

        if (!subreddit.getCreatedBy().getId().equals(user.getId())) {
            return "redirect:/subreddits/r/" + name;
        }

        List<JoinRequest> pendingRequests = subredditService.getPendingRequests(subreddit.getId());
        model.addAttribute("subreddit", subreddit);
        model.addAttribute("pendingRequests", pendingRequests);
        return "join-requests";
    }

    @PostMapping("/requests/{requestId}/accept")
    public String acceptRequest(@PathVariable Long requestId,
                                @RequestParam(defaultValue = "requests") String from,
                                HttpSession session) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";
        String subredditName = subredditService.getSubredditByRequestId(requestId);
        subredditService.acceptRequest(requestId);
        if ("notifications".equals(from)) return "redirect:/notifications";
        return "redirect:/subreddits/r/" + subredditName + "/requests";
    }

    @PostMapping("/requests/{requestId}/reject")
    public String rejectRequest(@PathVariable Long requestId,
                                @RequestParam(defaultValue = "requests") String from,
                                HttpSession session) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";
        String subredditName = subredditService.getSubredditByRequestId(requestId);
        subredditService.rejectRequest(requestId);
        if ("notifications".equals(from)) return "redirect:/notifications";
        return "redirect:/subreddits/r/" + subredditName + "/requests";
    }

    @PostMapping("/r/{name}/remove/{userId}")
    public String removeMember(@PathVariable String name, @PathVariable Long userId, HttpSession session) {
        User owner = (User) session.getAttribute("loggedInUser");
        if (owner == null) return "redirect:/login";
        Subreddit subreddit = subredditService.getSubredditByName(name)
                .orElseThrow(() -> new RuntimeException("Subreddit not found"));
        subredditService.removeMember(subreddit.getId(), userId, owner.getId());
        return "redirect:/subreddits/r/" + name + "/requests";
    }
}