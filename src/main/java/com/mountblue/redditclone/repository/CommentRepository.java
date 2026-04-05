package com.mountblue.redditclone.repository;

import com.mountblue.redditclone.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CommentRepository extends JpaRepository<Comment, Long> {

    @Query("""
        SELECT c FROM Comment c
        LEFT JOIN FETCH c.user
        WHERE c.post.id = :postId AND c.parent IS NULL
        ORDER BY c.createdAt DESC
        """)
    List<Comment> findByPostIdAndParentIsNullOrderByCreatedAtDesc(Long postId);

    long countByPostId(Long postId);

    @Query("SELECT c FROM Comment c LEFT JOIN FETCH c.user LEFT JOIN FETCH c.post p LEFT JOIN FETCH p.subreddit " +
            "WHERE LOWER(c.text) LIKE LOWER(CONCAT('%', :q, '%')) ORDER BY c.createdAt DESC")
    List<Comment> searchGlobal(@Param("q") String q);

    @Query("SELECT c FROM Comment c LEFT JOIN FETCH c.user LEFT JOIN FETCH c.post p LEFT JOIN FETCH p.subreddit " +
            "WHERE c.user.username = :username AND LOWER(c.text) LIKE LOWER(CONCAT('%', :q, '%')) ORDER BY c.createdAt DESC")
    List<Comment> searchByUser(@Param("username") String username, @Param("q") String q);

    @Query("SELECT c FROM Comment c LEFT JOIN FETCH c.user LEFT JOIN FETCH c.post p LEFT JOIN FETCH p.subreddit " +
            "WHERE p.subreddit.name = :subredditName AND LOWER(c.text) LIKE LOWER(CONCAT('%', :q, '%')) ORDER BY c.createdAt DESC")
    List<Comment> searchBySubreddit(@Param("subredditName") String subredditName, @Param("q") String q);
}