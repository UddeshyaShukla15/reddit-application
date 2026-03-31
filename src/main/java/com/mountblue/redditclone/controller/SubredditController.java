package com.mountblue.redditclone.controller;

import com.mountblue.redditclone.entity.Subreddit;
import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.service.SubredditService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

        import java.util.List;

@Controller
@RequestMapping("/subreddits")
public class SubredditController {

    @Autowired
    private SubredditService subredditService;

    @GetMapping("/create")
    public String showCreateForm(Model model) {
        model.addAttribute("subreddit", new Subreddit());
        return "create-subreddit";
    }


    @PostMapping("/create")
    public String createSubreddit(
            @ModelAttribute Subreddit subreddit,
            HttpSession session,
            Model model) {

        User user = (User) session.getAttribute("loggedInUser");

        if (user == null) {
            return "redirect:/login";
        }

        try {
            subredditService.createSubreddit(subreddit, user);
            return "redirect:/subreddits/list";
        } catch (Exception e) {
            model.addAttribute("error", e.getMessage());
            return "create-subreddit";
        }
    }

    @GetMapping("/list")
    public String listSubreddits(Model model) {

        List<Subreddit> subreddits = subredditService.getAllSubreddits();
        model.addAttribute("subreddits", subreddits);

        return "subreddit-list";
    }

    @GetMapping("/{id}")
    public String viewSubreddit(@PathVariable Long id, Model model) {

        Subreddit subreddit = subredditService.getSubredditById(id)
                .orElseThrow(() -> new RuntimeException("Subreddit not found"));

        model.addAttribute("subreddit", subreddit);

        return "subreddit-view";
    }
}