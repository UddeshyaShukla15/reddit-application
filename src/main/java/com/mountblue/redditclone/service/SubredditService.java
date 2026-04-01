package com.mountblue.redditclone.service;

import com.mountblue.redditclone.entity.Subreddit;
import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.repository.SubredditRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Optional;

@Service
public class SubredditService {

    @Autowired
    private SubredditRepository subredditRepository;

    @Autowired
    private CloudinaryService cloudinaryService;

    public Subreddit createSubreddit(Subreddit subreddit,
                                     User user,
                                     MultipartFile bannerFile,
                                     MultipartFile logoFile,
                                     List<String> categories) {

        if (subredditRepository.existsByName(subreddit.getName())) {
            throw new RuntimeException("A community with that name already exists.");
        }

        subreddit.setCreatedBy(user);
        subreddit.setCategories(categories);

        if (bannerFile != null && !bannerFile.isEmpty()) {
            String bannerUrl = cloudinaryService.uploadFile(bannerFile, "subreddits/banner");
            subreddit.setBannerUrl(bannerUrl);
        }

        if (logoFile != null && !logoFile.isEmpty()) {
            String logoUrl = cloudinaryService.uploadFile(logoFile, "subreddits/logo");
            subreddit.setLogoUrl(logoUrl);
        }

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