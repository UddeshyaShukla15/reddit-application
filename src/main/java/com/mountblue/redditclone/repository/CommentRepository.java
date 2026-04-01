package com.mountblue.redditclone.repository;

import com.mountblue.redditclone.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CommentRepository extends JpaRepository<Comment, Long> {
    List<Comment> findByPostIdOrderByCreatedAtDesc(Long postId);

    List<Comment> findByPostIdAndParentIsNullOrderByCreatedAtDesc(Long postId);

    long countByPostId(Long postId);
}