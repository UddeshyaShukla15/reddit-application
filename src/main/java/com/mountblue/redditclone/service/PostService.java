package com.mountblue.redditclone.service;

import com.mountblue.redditclone.entity.Media;
import com.mountblue.redditclone.entity.MediaType;
import com.mountblue.redditclone.entity.Post;
import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.repository.PostRepository;
import com.mountblue.redditclone.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class PostService {

    final private PostRepository postRepository;

    final private CloudinaryService cloudinaryService;

    final private UserRepository userRepository;

    public PostService(PostRepository postRepository, CloudinaryService cloudinaryService, UserRepository userRepository) {
        this.postRepository = postRepository;
        this.cloudinaryService = cloudinaryService;
        this.userRepository = userRepository;
    }

    public Post createPost(Post post, List<MultipartFile> files, Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        post.setUser(user);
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
        List<Post> posts = postRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
        for (Post post : posts) {
            int upvotes = (int) post.getVotes().stream()
                    .filter(v -> v.getValue() == 1)
                    .count();
            int downvotes = (int) post.getVotes().stream()
                    .filter(v -> v.getValue() == -1)
                    .count();
            post.setUpvoteCount(upvotes);
            post.setDownvoteCount(downvotes);
        }
        return posts;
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
}
