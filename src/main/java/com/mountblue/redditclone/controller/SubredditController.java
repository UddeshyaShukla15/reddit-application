package com.mountblue.redditclone.controller;

import com.mountblue.redditclone.entity.Category;
import com.mountblue.redditclone.entity.Post;
import com.mountblue.redditclone.entity.Subreddit;
import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.service.CategoryService;
import com.mountblue.redditclone.service.PostService;
import com.mountblue.redditclone.service.SubredditService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.LinkedHashMap;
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
            return "redirect:/subreddits/list";
        } catch (Exception e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("subreddit", subreddit);
            model.addAttribute("categories", categoryService.getAllCategories());
            return "create-subreddit";
        }
    }

    @GetMapping("/list")
    public String listSubreddits(Model model) {
        model.addAttribute("subreddits", subredditService.getAllSubreddits());
        return "subreddit-list";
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

        Subreddit subreddit = subredditService.getSubredditByName(name)
                .orElseThrow(() -> new RuntimeException("Subreddit not found"));

        List<Post> posts = List.of();


        if (subreddit.getVisibility() == Subreddit.Visibility.PUBLIC) {

            posts = postService.getPostsBySubreddit(subreddit.getId());

        } else {
            User user = (User) session.getAttribute("loggedInUser");

            if (user != null && subreddit.getCreatedBy().getId().equals(user.getId())) {
                posts = postService.getPostsBySubreddit(subreddit.getId());
            } else {
                model.addAttribute("isPrivate", true);
            }
        }

        model.addAttribute("subreddit", subreddit);
        model.addAttribute("posts", posts);
        model.addAttribute("subreddit", subreddit);
        return "subreddit-view";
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
}