package com.mountblue.redditclone.service;

import com.mountblue.redditclone.entity.*;
import com.mountblue.redditclone.repository.PostRepository;
import com.mountblue.redditclone.repository.SubredditRepository;
import com.mountblue.redditclone.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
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

    final private PostRepository postRepository;

    final private CloudinaryService cloudinaryService;

    final private UserRepository userRepository;

    final private SubredditRepository subredditRepository;

    public PostService(PostRepository postRepository, CloudinaryService cloudinaryService,
                       UserRepository userRepository, SubredditRepository subredditRepository) {
        this.postRepository = postRepository;
        this.cloudinaryService = cloudinaryService;
        this.userRepository = userRepository;
        this.subredditRepository = subredditRepository;
    }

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

    public Post updatePost(Long id, String newContent) {
        Post existing = getPostById(id);
        existing.setContent(newContent);
        return postRepository.save(existing);
    }

    public void deletePost(Long id) {
        Post post = getPostById(id);
        postRepository.delete(post);
    }

    public List<Post> getPostsBySubreddit(Long subredditId) {
        return postRepository.findBySubredditIdOrderByCreatedAtDesc(subredditId);
    }

//    public List<Post> getPopularPosts() {
//        List<Post> posts = postRepository.findAll();
//        posts.sort(Comparator.comparingDouble(this::hotScore).reversed());
//        return posts;
//    }

//    private double hotScore(Post post) {
//        int score = post.getUpvoteCount() - post.getDownvoteCount();
//
//        double sign = score > 0 ? 1.0 : (score < 0 ? -1.0 : 0.0);
//
//        double order = Math.log10(Math.max(Math.abs(score), 1));
//        long epochSeconds = LocalDateTime.of(2005, 12, 8, 7, 46, 43)
//                .toEpochSecond(ZoneOffset.UTC);
//        long postSeconds = post.getCreatedAt().toEpochSecond(ZoneOffset.UTC);
//        double seconds = postSeconds - epochSeconds;
//
//        return sign * order + seconds / 45000.0;
//    }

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


//    public List<Post> getPopularPosts() {
//        List<Post> posts = postRepository.findAll();
//
//        for (Post post : posts) {
//            int upvotes = (int) post.getVotes().stream()
//                    .filter(v -> v.getValue() == 1).count();
//            int downvotes = (int) post.getVotes().stream()
//                    .filter(v -> v.getValue() == -1).count();
//            post.setUpvoteCount(upvotes);
//            post.setDownvoteCount(downvotes);
//        }
//
//        posts.sort(Comparator.comparingDouble(this::hotScore).reversed());
//
//        posts.forEach(p -> System.out.println(
//                "Title: " + p.getTitle() +
//                        " | Up: " + p.getUpvoteCount() +
//                        " | Score: " + hotScore(p)
//        ));
//
//        return posts;
//    }

    @Transactional
    public List<Post> getPopularPosts(User user) {
        List<Post> posts = postRepository.findAll();

        for (Post post : posts) {
            int upvotes = (int) post.getVotes().stream()
                    .filter(v -> v.getValue() == 1).count();
            int downvotes = (int) post.getVotes().stream()
                    .filter(v -> v.getValue() == -1).count();
            post.setUpvoteCount(upvotes);
            post.setDownvoteCount(downvotes);
        }

        List<Post> popularPosts = posts.stream()
                .filter(p -> p.getUpvoteCount() > 0)
                .sorted(Comparator.comparingDouble(this::hotScore).reversed())
                .collect(java.util.stream.Collectors.toList());

        popularPosts.forEach(p -> System.out.println(
                "Title: " + p.getTitle() +
                        " | Up: " + p.getUpvoteCount() +
                        " | Score: " + hotScore(p)
        ));

        return popularPosts.stream()
                .filter(post -> {
                    Subreddit sub = post.getSubreddit();

                    if (sub.getVisibility() == Subreddit.Visibility.PUBLIC) {
                        return true;
                    }

                    return user != null && (
                            sub.getMembers().contains(user)
                                    || sub.getCreatedBy().equals(user)
                    );
                })
                .toList();
    }

    public List<Post> getPostsForProfile(User profileUser, User viewer) {

        return profileUser.getPost().stream()
                .filter(post -> {

                    Subreddit sub = post.getSubreddit();

                    // 🔥 OWN PROFILE → show everything
                    if (viewer != null && profileUser.getId().equals(viewer.getId())) {
                        return true;
                    }

                    // PUBLIC → always visible
                    if (sub.getVisibility() == Subreddit.Visibility.PUBLIC) {
                        return true;
                    }

                    // PRIVATE → only member or owner
                    return viewer != null && (
                            sub.getMembers().contains(viewer)
                                    || sub.getCreatedBy().equals(viewer)
                    );
                })
                .toList();
    }
}
