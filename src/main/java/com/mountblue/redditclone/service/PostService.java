package com.mountblue.redditclone.service;

import com.mountblue.redditclone.entity.*;
import com.mountblue.redditclone.repository.PostRepository;
import com.mountblue.redditclone.repository.SubredditRepository;
import com.mountblue.redditclone.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
public class PostService {

    public static final int PAGE_SIZE = 10;

    private final PostRepository postRepository;

    private final CloudinaryService cloudinaryService;

    private final UserRepository userRepository;

    private final SubredditRepository subredditRepository;

    public PostService(PostRepository postRepository, CloudinaryService cloudinaryService,
                       UserRepository userRepository, SubredditRepository subredditRepository) {
        this.postRepository = postRepository;
        this.cloudinaryService = cloudinaryService;
        this.userRepository = userRepository;
        this.subredditRepository = subredditRepository;
    }

    @Transactional
    public Post createPost(Post post, List<MultipartFile> files, Long userId, Long subredditId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Subreddit subreddit = subredditRepository.findById(subredditId)
                .orElseThrow(() -> new RuntimeException("Subreddit not found"));

        if (subreddit.getVisibility() == Subreddit.Visibility.PRIVATE
                && !(subreddit.getMembers().contains(user)
                || subreddit.getCreatedBy().equals(user))) {

            throw new RuntimeException("You are not allowed to post in this private community");
        }

        post.setUser(user);
        post.setSubreddit(subreddit);

        List<Media> mediaList = new ArrayList<>();
        if (files != null) {
            for (MultipartFile file : files) {
                if (file.isEmpty()) continue;
                String url = cloudinaryService.uploadFile(file);
                Media media = new Media();
                media.setUrl(url);
                media.setPost(post);

                String contentType = file.getContentType();
                if (contentType != null && contentType.startsWith("image")) {
                    media.setType(MediaType.IMAGE);
                } else if (contentType != null && contentType.startsWith("video")) {
                    media.setType(MediaType.VIDEO);
                }
                mediaList.add(media);
            }
        }
        post.setMediaList(mediaList);
        return postRepository.save(post);
    }

    public List<Post> getAllPosts() {
        return postRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    public List<Post> getAllPostsForUser(User user) {

        List<Post> allPosts = postRepository.findAll(
                Sort.by(Sort.Direction.DESC, "createdAt"));

        return allPosts.stream()
                .filter(post -> {
                    Subreddit sub = post.getSubreddit();

                    if (sub.getVisibility() == Subreddit.Visibility.PUBLIC) {
                        return true;
                    }

                    return sub.getMembers().contains(user)
                            || sub.getCreatedBy().equals(user);
                })
                .toList();
    }

    public Post getPostById(Long id) {
        Optional<Post> optionalPost = postRepository.findById(id);
        Post post = optionalPost.get();
        int upvotes = (int) post.getVotes().stream()
                .filter(v -> v.getValue() == 1)
                .count();
        int downvotes = (int) post.getVotes().stream()
                .filter(v -> v.getValue() == -1)
                .count();
        post.setUpvoteCount(upvotes);
        post.setDownvoteCount(downvotes);
        return post;
    }

    @Transactional
    public Post updatePost(Long id, String newContent) {
        Post existing = getPostById(id);
        existing.setContent(newContent);
        return postRepository.save(existing);
    }

    @Transactional
    public void deletePost(Long id) {
        Post post = getPostById(id);
        postRepository.delete(post);
    }

    public List<Post> getPostsBySubreddit(Long subredditId) {
        return postRepository.findBySubredditIdOrderByCreatedAtDesc(subredditId);
    }


    private double hotScore(Post post) {
        int upvotes = post.getUpvoteCount();
        int downvotes = post.getDownvoteCount();
        int score = upvotes - downvotes;

        long hoursOld = java.time.Duration.between(post.getCreatedAt(),
                java.time.LocalDateTime.now()).toHours();

        double voteWeight = score * 10.0;
        double timeDecay = Math.max(0, 1.0 - (hoursOld / 24.0));

        return voteWeight + timeDecay;
    }


    public List<Post> getPopularPosts(User user) {

        List<Post> posts = postRepository.findAll();

        return posts.stream()
                .filter(p -> p.getUpvoteCount() > 0)
                .filter(post -> isVisible(post, user))
                .sorted(Comparator.comparingDouble(this::hotScore).reversed())
                .toList();
    }

    // User can view posts based on subreddit visibility and user membership
    private boolean isVisible(Post post, User user) {
        Subreddit sub = post.getSubreddit();

        if (sub.getVisibility() == Subreddit.Visibility.PUBLIC) {
            return true;
        }

        return user != null &&
                (sub.getMembers().contains(user)
                        || sub.getCreatedBy().equals(user));
    }

    public List<Post> getPostsForProfile(User profileUser, User viewer) {

        return profileUser.getPost().stream()
                .filter(post -> {

                    Subreddit sub = post.getSubreddit();

                    if (viewer != null && profileUser.getId().equals(viewer.getId())) {
                        return true;
                    }

                    if (sub.getVisibility() == Subreddit.Visibility.PUBLIC) {
                        return true;
                    }

                    return viewer != null && (
                            sub.getMembers().contains(viewer)
                                    || sub.getCreatedBy().equals(viewer)
                    );
                })
                .toList();
    }

    public List<Post> getNewsPostsForUser(User user) {

        return postRepository.findAll(
                        Sort.by(Sort.Direction.DESC, "createdAt")
                ).stream()
                .filter(post -> {
                    Subreddit sub = post.getSubreddit();

                    boolean isNews = sub.getCategory()
                            .getName()
                            .equalsIgnoreCase("news");

                    return isNews && isVisible(post, user);
                })
                .toList();
    }

    // ── DB-level pageable methods ────────────────────────────────────────────

    public Page<Post> getHomeFeedPage(User user, int pageNum) {
        PageRequest pageable = PageRequest.of(pageNum, PAGE_SIZE);
        return user != null
                ? postRepository.findVisiblePostsForUser(user.getId(), pageable)
                : postRepository.findPublicPosts(pageable);
    }

    public Page<Post> getPopularPostsPage(User user, int pageNum) {
        PageRequest pageable = PageRequest.of(pageNum, PAGE_SIZE);
        return user != null
                ? postRepository.findPopularPostsForUser(user.getId(), pageable)
                : postRepository.findPopularPublicPosts(pageable);
    }

    public Page<Post> getNewsPostsPage(User user, int pageNum) {
        PageRequest pageable = PageRequest.of(pageNum, PAGE_SIZE);
        return user != null
                ? postRepository.findNewsPostsForUser(user.getId(), pageable)
                : postRepository.findPublicNewsPosts(pageable);
    }

    public Page<Post> getPostsBySubredditPage(Long subredditId, int pageNum) {
        return postRepository.findBySubredditIdOrderByCreatedAtDesc(
                subredditId, PageRequest.of(pageNum, PAGE_SIZE));
    }

}
