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

    private NotificationService notificationService;

    public SubredditService(SubredditRepository subredditRepository, CloudinaryService cloudinaryService,
                            CategoryRepository categoryRepository, UserRepository userRepository,
                            JoinRequestRepository joinRequestRepository, NotificationService notificationService) {
        this.subredditRepository = subredditRepository;
        this.cloudinaryService = cloudinaryService;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.joinRequestRepository = joinRequestRepository;
        this.notificationService = notificationService;
    }

    public Subreddit createSubreddit(Subreddit subreddit,
                                     User user,
                                     MultipartFile bannerFile,
                                     MultipartFile logoFile,
                                     Long categoryId) {

        String name = subreddit.getName().trim();
        subreddit.setName(name);

        if (!name.matches("^[a-zA-Z0-9_]+$")) {
            throw new RuntimeException("Community name can only contain letters, numbers, and underscores — no spaces or special characters.");
        }

        if (subredditRepository.existsByName(name)) {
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
            boolean alreadyRequested = joinRequestRepository
                    .findByUserIdAndSubredditId(userId, subredditId)
                    .stream()
                    .anyMatch(r -> r.getStatus() == JoinRequest.Status.PENDING);
            if (!alreadyRequested) {
                JoinRequest request = new JoinRequest();
                request.setUser(user);
                request.setSubreddit(subreddit);
                request.setStatus(JoinRequest.Status.PENDING);
                JoinRequest saved = joinRequestRepository.save(request); // ← save first
                notificationService.send(
                        subreddit.getCreatedBy(),
                        "u/" + user.getUsername() + " requested to join r/" + subreddit.getName(),
                        saved.getId() // ← then use the ID
                );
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
        subreddit.getMembers().add(user);

        notificationService.deleteByReferenceId(requestId);

        notificationService.send(
                subreddit.getCreatedBy(),
                "You accepted u/" + user.getUsername() + "'s request to join r/" + subreddit.getName()
        );

        notificationService.send(
                user,
                "Your request to join r/" + subreddit.getName() + " was accepted! 🎉"
        );
    }

    public List<JoinRequest> getPendingRequests(Long subredditId) {
        return joinRequestRepository.findBySubredditIdAndStatus(subredditId, JoinRequest.Status.PENDING);
    }

    @Transactional
    public void rejectRequest(Long requestId) {
        JoinRequest req = joinRequestRepository.findById(requestId).orElseThrow();
        req.setStatus(JoinRequest.Status.REJECTED);
        Subreddit subreddit = req.getSubreddit();
        User user = req.getUser();

        notificationService.deleteByReferenceId(requestId);

        notificationService.send(
                subreddit.getCreatedBy(),
                "You rejected u/" + user.getUsername() + "'s request to join r/" + subreddit.getName()
        );

        notificationService.send(
                user,
                "Your request to join r/" + subreddit.getName() + " was rejected."
        );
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

    public boolean hasPendingRequest(Long userId, Long subredditId) {
        List<JoinRequest> requests = joinRequestRepository.findByUserIdAndSubredditId(userId, subredditId);
        return requests.stream()
                .anyMatch(r -> r.getStatus() == JoinRequest.Status.PENDING);
    }

    public boolean isMember(Long userId, Long subredditId) {
        Subreddit sub = subredditRepository.findById(subredditId).orElseThrow();
        return sub.getMembers().stream().anyMatch(u -> u.getId().equals(userId));
    }

    public List<Subreddit> getAllowedSubreddits(User user) {
        List<Subreddit> all = subredditRepository.findAll();

        return all.stream()
                .filter(sub ->
                        sub.getVisibility() == Subreddit.Visibility.PUBLIC
                                || (sub.getVisibility() == Subreddit.Visibility.PRIVATE
                                && (
                                sub.getMembers().contains(user)   // ✅ member
                                        || sub.getCreatedBy().equals(user) // ✅ owner
                        ))
                )
                .toList();
    }

    @Transactional
    public void updateBanner(String name, Long userId, MultipartFile file) {
        Subreddit sub = subredditRepository.findByName(name).orElseThrow();

        if (!sub.getCreatedBy().getId().equals(userId)) {
            throw new RuntimeException("Not authorized");
        }

        String url = cloudinaryService.uploadFile(file);
        sub.setBannerUrl(url);
    }

    @Transactional
    public void updateLogo(String name, Long userId, MultipartFile file) {
        Subreddit sub = subredditRepository.findByName(name).orElseThrow();

        if (!sub.getCreatedBy().getId().equals(userId)) {
            throw new RuntimeException("Not authorized");
        }

        String url = cloudinaryService.uploadFile(file);
        sub.setLogoUrl(url);
    }
}