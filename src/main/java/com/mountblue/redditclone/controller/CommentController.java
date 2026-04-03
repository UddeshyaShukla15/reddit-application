package com.mountblue.redditclone.controller;

import com.mountblue.redditclone.entity.Comment;
import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.service.CommentService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/comments")
public class CommentController {

    final private CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    @PostMapping("/save")
    public String addComment(
            @RequestParam("postId") Long postId,
            @RequestParam("text") String text,
            @RequestParam(value = "parentId", required = false) Long parentId,
            HttpSession session,
            RedirectAttributes ra) {

        try {
            Object userId = session.getAttribute("userId");
            String email = (String) session.getAttribute("userEmail");

            if (userId == null || email == null) {
                return "redirect:/login";
            }

            commentService.addComment(postId, email, text, parentId);
            ra.addFlashAttribute("successMessage", "Comment added!");
        } catch (RuntimeException ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }

        return "redirect:/posts/" + postId;
    }

    @PostMapping("/edit/{commentId}")
    public String showEditForm(
            @PathVariable Long commentId, @RequestParam("postId") Long postId,
            HttpSession session, Model model, RedirectAttributes ra) {

        Comment comment = commentService.getById(commentId);
        Long sessionUserId = (Long) session.getAttribute("userId");

        // Block non-authors from accessing edit page directly via URL
        if (sessionUserId == null || comment.getUser() == null
                || !sessionUserId.equals(comment.getUser().getId())) {
            ra.addFlashAttribute("errorMessage", "You are not authorized to edit this comment.");
            return "redirect:/posts/" + postId;
        }

        model.addAttribute("comment", comment);
        model.addAttribute("postId", postId);

        return "edit-comment";
    }

    @PostMapping("/update/{commentId}")
    public String updateComment(
            @PathVariable Long commentId,
            @RequestParam("postId") Long postId,
            @RequestParam("text") String text,
            HttpSession session,
            RedirectAttributes ra) {

        try {
            Comment comment = commentService.getById(commentId);
            Long sessionUserId = (Long) session.getAttribute("userId");

            // Block non-authors from submitting update directly
            if (sessionUserId == null || comment.getUser() == null
                    || !sessionUserId.equals(comment.getUser().getId())) {
                ra.addFlashAttribute("errorMessage", "You are not authorized to edit this comment.");
                return "redirect:/posts/" + postId;
            }

            commentService.updateComment(commentId, text);
            ra.addFlashAttribute("successMessage", "Comment updated!");
        } catch (RuntimeException ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }

        return "redirect:/posts/" + postId;
    }

    @PostMapping("/delete/{commentId}")
    public String deleteComment(
            @PathVariable Long commentId,
            @RequestParam("postId") Long postId,
            HttpSession session,
            RedirectAttributes ra) {

        try {
            Comment comment = commentService.getById(commentId);
            Long sessionUserId = (Long) session.getAttribute("userId");

            // Block non-authors from deleting directly via URL
            if (sessionUserId == null || comment.getUser() == null
                    || !sessionUserId.equals(comment.getUser().getId())) {
                ra.addFlashAttribute("errorMessage", "You are not authorized to delete this comment.");
                return "redirect:/posts/" + postId;
            }

            commentService.deleteComment(commentId);
            ra.addFlashAttribute("successMessage", "Comment deleted!");
        } catch (RuntimeException ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage());
        }

        return "redirect:/posts/" + postId;
    }


    @PostMapping("/update")
    public String updateComment(@RequestParam Long commentId,
                                @RequestParam Long postId,
                                @RequestParam String text) {
        commentService.updateComment(commentId, text);
        return "redirect:/posts/" + postId;
    }
}