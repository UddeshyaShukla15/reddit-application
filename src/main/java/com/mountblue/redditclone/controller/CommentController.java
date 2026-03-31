package com.mountblue.redditclone.controller;

import com.mountblue.redditclone.service.CommentService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/comments")
public class CommentController {

    @Autowired
    private CommentService commentService;

    // Add a comment to a post
    @PostMapping("/save")
    public String addComment(
            @RequestParam("postId") Long postId,
            @RequestParam("text") String text,
            HttpSession session,
            RedirectAttributes ra) {

        try {
            String email = (String) session.getAttribute("userEmail");
            commentService.addComment(postId, email, text);
            ra.addFlashAttribute("successMessage", "Comment added!");
        } catch (RuntimeException ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }

        return "redirect:/posts/" + postId;
    }

    // Show edit form for a comment
    @GetMapping("/edit/{commentId}")
    public String showEditForm(
            @PathVariable Long commentId,
            @RequestParam("postId") Long postId,
            org.springframework.ui.Model model) {

        model.addAttribute("commentId", commentId);
        model.addAttribute("postId", postId);
        return "edit-comment";
    }

    // Update a comment
    @PostMapping("/update/{commentId}")
    public String updateComment(
            @PathVariable Long commentId,
            @RequestParam("postId") Long postId,
            @RequestParam("text") String text,
            RedirectAttributes ra) {

        try {
            commentService.updateComment(commentId, text);
            ra.addFlashAttribute("successMessage", "Comment updated!");
        } catch (RuntimeException ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }

        return "redirect:/posts/" + postId;
    }

    // Delete a comment
    @GetMapping("/delete/{commentId}")
    public String deleteComment(
            @PathVariable Long commentId,
            @RequestParam("postId") Long postId,
            RedirectAttributes ra) {

        try {
            commentService.deleteComment(commentId);
            ra.addFlashAttribute("successMessage", "Comment deleted!");
        } catch (RuntimeException ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }

        return "redirect:/posts/" + postId;
    }
}