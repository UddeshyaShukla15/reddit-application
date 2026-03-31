package com.mountblue.redditclone.service;

import com.mountblue.redditclone.entity.Media;
import com.mountblue.redditclone.entity.MediaType;
import com.mountblue.redditclone.entity.Post;
import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.repository.PostRepository;
import com.mountblue.redditclone.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

@Service
public class PostService {

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private CloudinaryService cloudinaryService;

    @Autowired
    private UserRepository userRepository;
//    public Post createPost(Post post, List<MultipartFile> files) {
//        if (files != null && files.size() > 5) {
//            throw new RuntimeException("Maximum 5 files allowed");
//        }
//        List<Media> mediaList = new ArrayList<>();
//        if (files != null) {
//            for (MultipartFile file : files) {
//                if (file.isEmpty()) continue;
//                String url = cloudinaryService.uploadFile(file);
//                String contentType = file.getContentType();
//                Media media = new Media();
//                media.setUrl(url);
//                media.setPost(post);
//                if (contentType != null && contentType.startsWith("image")) {
//                    media.setType(MediaType.IMAGE);
//                } else if (contentType != null && contentType.startsWith("video")) {
//                    media.setType(MediaType.VIDEO);
//                }
//                mediaList.add(media);
//            }
//        }
//        post.setMediaList(mediaList);
//        postRepository.save(post);
//
//        return post;
//    }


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
        return postRepository.findAll();
    }

    public Post getPostById(Long id) {
        return postRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Post not found"));
    }

    public Post updatePost(Long id, Post updatedPost) {
        Post existing = getPostById(id);

        existing.setTitle(updatedPost.getTitle());
        existing.setContent(updatedPost.getContent());
        existing.setPostType(updatedPost.getPostType());
        existing.setPublished(updatedPost.isPublished());

        return postRepository.save(existing);
    }

    public void deletePost(Long id) {
        Post post = getPostById(id);
        postRepository.delete(post);
    }
}
