package com.mountblue.redditclone.service;

import com.mountblue.redditclone.entity.Subreddit;
import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.repository.SubredditRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class SubredditService {

    @Autowired
    private SubredditRepository subredditRepository;

    public Subreddit createSubreddit(Subreddit subreddit, User user) {

        if (subredditRepository.existsByName(subreddit.getName())) {
            throw new RuntimeException("Subreddit already exists!");
        }

        subreddit.setCreatedBy(user);
        return subredditRepository.save(subreddit);
    }

    public List<Subreddit> getAllSubreddits() {
        return subredditRepository.findAll();
    }

    public Optional<Subreddit> getSubredditById(Long id) {
        return subredditRepository.findById(id);
    }

    public Optional<Subreddit> getByName(String name) {
        return subredditRepository.findByName(name);
    }
}