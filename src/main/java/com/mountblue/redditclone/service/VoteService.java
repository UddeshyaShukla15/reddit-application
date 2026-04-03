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

        if (existingVoteOpt.isEmpty()) {
            Vote vote = new Vote();
            vote.setUser(user);
            vote.setPost(post);
            vote.setValue(newValue);
            voteRepository.save(vote);

        } else {
            Vote existing = existingVoteOpt.get();

            if (existing.getValue() == newValue) {
                voteRepository.delete(existing);
            } else {
                existing.setValue(newValue);
                voteRepository.save(existing);
            }
        }

        long upvotes = voteRepository.countByPostAndValue(post, 1);
        long downvotes = voteRepository.countByPostAndValue(post, -1);

        Optional<Vote> currentVote = voteRepository.findByUserAndPost(user, post);
        Integer userVote = currentVote.map(Vote::getValue).orElse(0);

        Map<String, Object> result = new HashMap<>();
        result.put("upvotes", upvotes);
        result.put("downvotes", downvotes);
        result.put("userVote", userVote);
        return result;
    }
}