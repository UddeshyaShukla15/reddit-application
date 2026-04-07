package com.mountblue.redditclone.restcontroller;


import com.mountblue.redditclone.service.CommentVoteService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/comments")
public class CommentVoteController {

    private final CommentVoteService commentVoteService;

    public CommentVoteController(CommentVoteService commentVoteService){
        this.commentVoteService = commentVoteService;
    }

    @PostMapping("/vote")
    public ResponseEntity<Map<String, Object>> vote(
            @RequestParam Long commentId,
            @RequestParam int value,
            HttpSession session) {

        Long userId = (Long) session.getAttribute("userId");

        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Not logged in"));
        }

        Map<String, Object> result = commentVoteService.vote(commentId, userId, value);
        return ResponseEntity.ok(result);
    }
}