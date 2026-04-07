package com.mountblue.redditclone.restcontroller;

import com.mountblue.redditclone.service.VoteService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
public class VoteRestController {

    private final VoteService voteService;

    public VoteRestController(VoteService voteService) {
        this.voteService = voteService;
    }

    @PostMapping("/vote")
    public ResponseEntity<Map<String, Object>> vote(
            @RequestParam Long postId,
            @RequestParam int value,
            HttpSession session) {

        Long userId = (Long) session.getAttribute("userId");

        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Not logged in"));
        }

        Map<String, Object> result = voteService.vote(postId, userId, value);
        return ResponseEntity.ok(result);
    }
}