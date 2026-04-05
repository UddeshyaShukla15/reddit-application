package com.mountblue.redditclone.repository;

import com.mountblue.redditclone.entity.Post;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PostRepository extends JpaRepository<Post, Long> {
    List<Post> findBySubredditIdOrderByCreatedAtDesc(Long subredditId);

    @Query("SELECT p FROM Post p LEFT JOIN FETCH p.user LEFT JOIN FETCH p.subreddit " +
            "WHERE LOWER(p.title) LIKE LOWER(CONCAT('%', :q, '%')) OR LOWER(p.content) LIKE LOWER(CONCAT('%', :q, '%')) " +
            "ORDER BY p.createdAt DESC")
    List<Post> searchGlobal(@Param("q") String q);

    @Query("SELECT p FROM Post p LEFT JOIN FETCH p.user LEFT JOIN FETCH p.subreddit " +
            "WHERE p.user.username = :username AND (LOWER(p.title) LIKE LOWER(CONCAT('%', :q, '%')) OR LOWER(p.content) LIKE LOWER(CONCAT('%', :q, '%'))) " +
            "ORDER BY p.createdAt DESC")
    List<Post> searchByUser(@Param("username") String username, @Param("q") String q);

    @Query("SELECT p FROM Post p LEFT JOIN FETCH p.user LEFT JOIN FETCH p.subreddit " +
            "WHERE p.subreddit.name = :subredditName AND (LOWER(p.title) LIKE LOWER(CONCAT('%', :q, '%')) OR LOWER(p.content) LIKE LOWER(CONCAT('%', :q, '%'))) " +
            "ORDER BY p.createdAt DESC")
    List<Post> searchBySubreddit(@Param("subredditName") String subredditName, @Param("q") String q);
}