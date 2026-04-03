package com.mountblue.redditclone.service;

import com.mountblue.redditclone.entity.Comment;
import com.mountblue.redditclone.entity.Post;
import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.repository.CommentRepository;
import com.mountblue.redditclone.repository.PostRepository;
import com.mountblue.redditclone.repository.UserRepository;
import org.hibernate.Hibernate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CommentService {

    final private CommentRepository commentRepository;

    final private PostRepository postRepository;

    final private UserRepository userRepository;

    public CommentService(CommentRepository commentRepository, PostRepository postRepository, UserRepository userRepository) {
        this.commentRepository = commentRepository;
        this.postRepository = postRepository;
        this.userRepository = userRepository;
    }


    public Comment addComment(Long postId, String email, String text, Long parentId) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new RuntimeException("Post not found"));

        Comment comment = new Comment();
        comment.setText(text);
        comment.setUser(user);
        comment.setPost(post);

        if (parentId != null) {
            Comment parent = commentRepository.findById(parentId)
                    .orElseThrow(() -> new RuntimeException("Parent comment not found"));
            comment.setParent(parent);

            parent.getReplies().add(comment);
        }

        return commentRepository.save(comment);
    }

    public Comment updateComment(Long commentId, String text) {
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new RuntimeException("Comment not found"));

        comment.setText(text);
        return commentRepository.save(comment);
    }

    public void deleteComment(Long commentId) {
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new RuntimeException("Comment not found"));

        commentRepository.delete(comment);
    }

//    @Transactional
//    public List<Comment> getCommentsByPostId(Long postId) {
//        return commentRepository.findByPostIdAndParentIsNullOrderByCreatedAtDesc(postId);
//    }

    @Transactional
    public List<Comment> getCommentsByPostId(Long postId) {
        List<Comment> comments = commentRepository.findByPostIdAndParentIsNullOrderByCreatedAtDesc(postId);
        // Force-initialize replies recursively while session is open
        comments.forEach(c -> initializeReplies(c));
        return comments;
    }

    private void initializeReplies(Comment comment) {
        if (comment.getReplies() != null) {
            comment.getReplies().forEach(reply -> {
                if (reply != null) {
                    Hibernate.initialize(reply.getUser());
                    initializeReplies(reply);
                }
            });
        }
    }

    // Returns total count of ALL comments including replies
    public long getTotalCommentCount(Long postId) {
        return commentRepository.countByPostId(postId);
    }

    public Comment getById(Long commentId) {
        return commentRepository.findById(commentId)
                .orElseThrow(() -> new RuntimeException("Comment not found"));
    }
}