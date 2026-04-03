package com.mountblue.redditclone.service;

import com.mountblue.redditclone.entity.Category;
import com.mountblue.redditclone.entity.Subreddit;
import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.repository.CategoryRepository;
import com.mountblue.redditclone.repository.SubredditRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Optional;

@Service
public class SubredditService {

    private SubredditRepository subredditRepository;

    private CloudinaryService cloudinaryService;

    private CategoryRepository categoryRepository;

    public SubredditService(SubredditRepository subredditRepository, CloudinaryService cloudinaryService, CategoryRepository categoryRepository) {
        this.subredditRepository = subredditRepository;
        this.cloudinaryService = cloudinaryService;
        this.categoryRepository = categoryRepository;
    }

    public Subreddit createSubreddit(Subreddit subreddit,
                                     User user,
                                     MultipartFile bannerFile,
                                     MultipartFile logoFile,
                                     Long categoryId) {

        if (subredditRepository.existsByName(subreddit.getName())) {
            throw new RuntimeException("A community with that name already exists.");
        }

        subreddit.setCreatedBy(user);
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new RuntimeException("Category not found"));

        subreddit.setCategory(category);

        if (bannerFile != null && !bannerFile.isEmpty()) {
            String bannerUrl = cloudinaryService.uploadFile(bannerFile);
            subreddit.setBannerUrl(bannerUrl);
        }

        if (logoFile != null && !logoFile.isEmpty()) {
            String logoUrl = cloudinaryService.uploadFile(logoFile);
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

    public Optional<Subreddit> getSubredditByName(String name) {
        return subredditRepository.findByName(name);
    }

    public List<Subreddit> getSubredditsByCategory(Long categoryId) {
        return subredditRepository.findByCategoryId(categoryId);
    }
}