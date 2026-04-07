package com.mountblue.redditclone.service;


import com.mountblue.redditclone.entity.Comment;
import com.mountblue.redditclone.entity.CommentVote;
import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.entity.Vote;
import com.mountblue.redditclone.repository.CommentRepository;
import com.mountblue.redditclone.repository.CommentVoteRepository;
import com.mountblue.redditclone.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
public class CommentVoteService {

    private final CommentVoteRepository commentVoteRepository;

    private final CommentRepository commentRepository;
    
    private final UserRepository userRepository;

    public CommentVoteService(CommentVoteRepository commentVoteRepository, CommentRepository commentRepository, UserRepository userRepository){
        this.commentVoteRepository = commentVoteRepository;
        this.commentRepository = commentRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Map<String, Object> vote(Long commentId, Long userId, int newValue) {

        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new RuntimeException("Comment not found"));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Optional<CommentVote> existingVoteOpt = commentVoteRepository.findByUserAndComment(user, comment);

        if (existingVoteOpt.isEmpty()) {
            CommentVote vote = new CommentVote();
            vote.setUser(user);
            vote.setComment(comment);
            vote.setValue(newValue);
            commentVoteRepository.save(vote);
        } else {
            CommentVote existing = existingVoteOpt.get();

            if (existing.getValue() == newValue) {
                commentVoteRepository.delete(existing);
            } else {
                existing.setValue(newValue);
                commentVoteRepository.save(existing);
            }
        }

        long upvotes = commentVoteRepository.countByCommentAndValue(comment, 1);
        long downvotes = commentVoteRepository.countByCommentAndValue(comment, -1);

        Optional<CommentVote> currentVote = commentVoteRepository.findByUserAndComment(user, comment);
        Integer userVote = currentVote.map(CommentVote::getValue).orElse(0);

        Map<String, Object> result = new HashMap<>();
        result.put("upvotes", upvotes);
        result.put("downvotes", downvotes);
        result.put("netScore", upvotes - downvotes);
        result.put("userVote", userVote);

        return result;
    }
}