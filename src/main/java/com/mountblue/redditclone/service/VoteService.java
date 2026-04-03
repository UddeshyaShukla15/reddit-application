package com.mountblue.redditclone.service;

import com.mountblue.redditclone.entity.Post;
import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.entity.Vote;
import com.mountblue.redditclone.repository.PostRepository;
import com.mountblue.redditclone.repository.UserRepository;
import com.mountblue.redditclone.repository.VoteRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
public class VoteService {

    final private VoteRepository voteRepository;

    final private PostRepository postRepository;

    final private UserRepository userRepository;

    public VoteService(VoteRepository voteRepository, PostRepository postRepository, UserRepository userRepository) {
        this.voteRepository = voteRepository;
        this.postRepository = postRepository;
        this.userRepository = userRepository;
    }

    public Map<String, Object> vote(Long postId, Long userId, int newValue) {

        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new RuntimeException("Post not found"));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Optional<Vote> existingVoteOpt = voteRepository.findByUserAndPost(user, post);
        int userVote;

        if (existingVoteOpt.isEmpty()) {
            Vote vote = new Vote();
            vote.setUser(user);
            vote.setPost(post);
            vote.setValue(newValue);
            voteRepository.save(vote);

            increment(post, newValue);
            userVote = newValue;

        } else {
            Vote existing = existingVoteOpt.get();

            if (existing.getValue() == newValue) {
                voteRepository.delete(existing);
                decrement(post, newValue);
                userVote = 0;

            } else {
                decrement(post, existing.getValue());
                increment(post, newValue);
                existing.setValue(newValue);
                voteRepository.save(existing);
                userVote = newValue;
            }
        }

        postRepository.save(post);

        Map<String, Object> result = new HashMap<>();
        result.put("upvotes", post.getUpvoteCount());
        result.put("downvotes", post.getDownvoteCount());
        result.put("userVote", userVote);
        return result;
    }

    private void increment(Post post, int value) {
        if (value == 1)       post.setUpvoteCount(post.getUpvoteCount() + 1);
        else if (value == -1) post.setDownvoteCount(post.getDownvoteCount() + 1);
    }

    private void decrement(Post post, int value) {
        if (value == 1)       post.setUpvoteCount(Math.max(0, post.getUpvoteCount() - 1));
        else if (value == -1) post.setDownvoteCount(Math.max(0, post.getDownvoteCount() - 1));
    }
}