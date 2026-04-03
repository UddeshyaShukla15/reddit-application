package com.mountblue.redditclone.service;

import com.mountblue.redditclone.entity.Category;
import com.mountblue.redditclone.entity.JoinRequest;
import com.mountblue.redditclone.entity.Subreddit;
import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.repository.CategoryRepository;
import com.mountblue.redditclone.repository.JoinRequestRepository;
import com.mountblue.redditclone.repository.SubredditRepository;
import com.mountblue.redditclone.repository.UserRepository;
import jakarta.transaction.Transactional;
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

    private UserRepository userRepository;

    private JoinRequestRepository joinRequestRepository;

    public SubredditService(SubredditRepository subredditRepository, CloudinaryService cloudinaryService,
                            CategoryRepository categoryRepository, UserRepository userRepository,
                            JoinRequestRepository joinRequestRepository) {
        this.subredditRepository = subredditRepository;
        this.cloudinaryService = cloudinaryService;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.joinRequestRepository = joinRequestRepository;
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

    @Transactional
    public void joinSubreddit(Long subredditId, Long userId) {
        Subreddit subreddit = subredditRepository.findById(subredditId).orElseThrow();
        User user = userRepository.findById(userId).orElseThrow();

        if (subreddit.getVisibility() == Subreddit.Visibility.PUBLIC) {
            subreddit.getMembers().add(user);
        } else {
            // Check if a pending request already exists — don't create duplicate
            boolean alreadyRequested = joinRequestRepository
                    .findByUserIdAndSubredditId(userId, subredditId)
                    .stream()
                    .anyMatch(r -> r.getStatus() == JoinRequest.Status.PENDING);

            if (!alreadyRequested) {
                JoinRequest request = new JoinRequest();
                request.setUser(user);
                request.setSubreddit(subreddit);
                request.setStatus(JoinRequest.Status.PENDING);
                joinRequestRepository.save(request);
            }
        }
    }

    @Transactional
    public void leaveSubreddit(Long subredditId, Long userId) {

        Subreddit subreddit = subredditRepository.findById(subredditId).orElseThrow();
        User user = userRepository.findById(userId).orElseThrow();

        subreddit.getMembers().remove(user);
    }

    @Transactional
    public void acceptRequest(Long requestId) {

        JoinRequest req = joinRequestRepository.findById(requestId).orElseThrow();

        req.setStatus(JoinRequest.Status.ACCEPTED);

        Subreddit subreddit = req.getSubreddit();
        User user = req.getUser();

        subreddit.getMembers().add(user); // ✅ now becomes member
    }

    public List<JoinRequest> getPendingRequests(Long subredditId) {
        return joinRequestRepository.findBySubredditIdAndStatus(subredditId, JoinRequest.Status.PENDING);
    }

    @Transactional
    public void rejectRequest(Long requestId) {
        JoinRequest req = joinRequestRepository.findById(requestId).orElseThrow();
        req.setStatus(JoinRequest.Status.REJECTED);
    }

    @Transactional
    public void removeMember(Long subredditId, Long userId, Long ownerId) {
        Subreddit subreddit = subredditRepository.findById(subredditId).orElseThrow();
        if (!subreddit.getCreatedBy().getId().equals(ownerId)) {
            throw new RuntimeException("Not authorized");
        }
        User user = userRepository.findById(userId).orElseThrow();
        subreddit.getMembers().remove(user);
    }

    public String getSubredditByRequestId(Long requestId) {
        return joinRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"))
                .getSubreddit().getName();
    }

    // Check if user already sent a pending request
    public boolean hasPendingRequest(Long userId, Long subredditId) {
        List<JoinRequest> requests = joinRequestRepository.findByUserIdAndSubredditId(userId, subredditId);
        return requests.stream()
                .anyMatch(r -> r.getStatus() == JoinRequest.Status.PENDING);
    }

    // Check if user is a member
    public boolean isMember(Long userId, Long subredditId) {
        Subreddit sub = subredditRepository.findById(subredditId).orElseThrow();
        return sub.getMembers().stream().anyMatch(u -> u.getId().equals(userId));
    }
}