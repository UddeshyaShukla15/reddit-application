package com.mountblue.redditclone.repository;

import com.mountblue.redditclone.entity.Post;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PostRepository extends JpaRepository<Post, Long> {

    // ── Subreddit feed ──────────────────────────────────────────────────────

    List<Post> findBySubredditIdOrderByCreatedAtDesc(Long subredditId);

    Page<Post> findBySubredditIdOrderByCreatedAtDesc(Long subredditId, Pageable pageable);

    // ── Home feed ───────────────────────────────────────────────────────────

    @Query("SELECT p FROM Post p JOIN p.subreddit s WHERE s.visibility = 'PUBLIC' ORDER BY p.createdAt DESC")
    Page<Post> findPublicPosts(Pageable pageable);

    @Query("SELECT p FROM Post p JOIN p.subreddit s " +
            "WHERE s.visibility = 'PUBLIC' OR s.createdBy.id = :userId " +
            "   OR EXISTS (SELECT m FROM s.members m WHERE m.id = :userId) " +
            "ORDER BY p.createdAt DESC")
    Page<Post> findVisiblePostsForUser(@Param("userId") Long userId, Pageable pageable);

    // ── Popular feed (hot score at DB level) ────────────────────────────────

    @Query(value = "SELECT p.* FROM posts p " +
            "JOIN subreddits s ON p.subreddit_id = s.id " +
            "WHERE p.upvote_count > 0 AND s.visibility = 'PUBLIC' " +
            "ORDER BY (p.upvote_count - p.downvote_count) * 10.0 + " +
            "  GREATEST(0.0, 1.0 - EXTRACT(EPOCH FROM (NOW() - p.created_at)) / 86400.0) DESC",
            countQuery = "SELECT COUNT(*) FROM posts p " +
                    "JOIN subreddits s ON p.subreddit_id = s.id " +
                    "WHERE p.upvote_count > 0 AND s.visibility = 'PUBLIC'",
            nativeQuery = true)
    Page<Post> findPopularPublicPosts(Pageable pageable);

    @Query(value = "SELECT p.* FROM posts p " +
            "JOIN subreddits s ON p.subreddit_id = s.id " +
            "WHERE p.upvote_count > 0 " +
            "  AND (s.visibility = 'PUBLIC' OR s.user_id = :userId " +
            "    OR EXISTS (SELECT 1 FROM subreddit_members sm " +
            "               WHERE sm.subreddit_id = s.id AND sm.user_id = :userId)) " +
            "ORDER BY (p.upvote_count - p.downvote_count) * 10.0 + " +
            "  GREATEST(0.0, 1.0 - EXTRACT(EPOCH FROM (NOW() - p.created_at)) / 86400.0) DESC",
            countQuery = "SELECT COUNT(*) FROM posts p " +
                    "JOIN subreddits s ON p.subreddit_id = s.id " +
                    "WHERE p.upvote_count > 0 " +
                    "  AND (s.visibility = 'PUBLIC' OR s.user_id = :userId " +
                    "    OR EXISTS (SELECT 1 FROM subreddit_members sm " +
                    "               WHERE sm.subreddit_id = s.id AND sm.user_id = :userId))",
            nativeQuery = true)
    Page<Post> findPopularPostsForUser(@Param("userId") Long userId, Pageable pageable);

    // ── News feed ───────────────────────────────────────────────────────────

    @Query("SELECT p FROM Post p JOIN p.subreddit s JOIN s.category c " +
            "WHERE LOWER(c.name) = 'news' AND s.visibility = 'PUBLIC' " +
            "ORDER BY p.createdAt DESC")
    Page<Post> findPublicNewsPosts(Pageable pageable);

    @Query("SELECT p FROM Post p JOIN p.subreddit s JOIN s.category c " +
            "WHERE LOWER(c.name) = 'news' " +
            "  AND (s.visibility = 'PUBLIC' OR s.createdBy.id = :userId " +
            "    OR EXISTS (SELECT m FROM s.members m WHERE m.id = :userId)) " +
            "ORDER BY p.createdAt DESC")
    Page<Post> findNewsPostsForUser(@Param("userId") Long userId, Pageable pageable);

    // ── Search (pageable, visibility-aware) ─────────────────────────────────

    @Query("SELECT p FROM Post p JOIN p.subreddit s " +
            "WHERE (LOWER(p.title) LIKE LOWER(CONCAT('%', :q, '%')) OR LOWER(p.content) LIKE LOWER(CONCAT('%', :q, '%'))) " +
            "  AND s.visibility = 'PUBLIC' " +
            "ORDER BY p.createdAt DESC")
    Page<Post> searchGlobalPublic(@Param("q") String q, Pageable pageable);

    @Query("SELECT p FROM Post p JOIN p.subreddit s " +
            "WHERE (LOWER(p.title) LIKE LOWER(CONCAT('%', :q, '%')) OR LOWER(p.content) LIKE LOWER(CONCAT('%', :q, '%'))) " +
            "  AND (s.visibility = 'PUBLIC' OR s.createdBy.id = :viewerId " +
            "    OR EXISTS (SELECT m FROM s.members m WHERE m.id = :viewerId)) " +
            "ORDER BY p.createdAt DESC")
    Page<Post> searchGlobalForViewer(@Param("q") String q, @Param("viewerId") Long viewerId, Pageable pageable);

    @Query("SELECT p FROM Post p JOIN p.subreddit s " +
            "WHERE p.user.username = :username " +
            "  AND (LOWER(p.title) LIKE LOWER(CONCAT('%', :q, '%')) OR LOWER(p.content) LIKE LOWER(CONCAT('%', :q, '%'))) " +
            "  AND s.visibility = 'PUBLIC' " +
            "ORDER BY p.createdAt DESC")
    Page<Post> searchByUserPublic(@Param("username") String username, @Param("q") String q, Pageable pageable);

    @Query("SELECT p FROM Post p JOIN p.subreddit s " +
            "WHERE p.user.username = :username " +
            "  AND (LOWER(p.title) LIKE LOWER(CONCAT('%', :q, '%')) OR LOWER(p.content) LIKE LOWER(CONCAT('%', :q, '%'))) " +
            "  AND (s.visibility = 'PUBLIC' OR s.createdBy.id = :viewerId " +
            "    OR EXISTS (SELECT m FROM s.members m WHERE m.id = :viewerId)) " +
            "ORDER BY p.createdAt DESC")
    Page<Post> searchByUserForViewer(@Param("username") String username, @Param("q") String q,
                                     @Param("viewerId") Long viewerId, Pageable pageable);

    @Query("SELECT p FROM Post p WHERE p.subreddit.name = :subredditName " +
            "  AND (LOWER(p.title) LIKE LOWER(CONCAT('%', :q, '%')) OR LOWER(p.content) LIKE LOWER(CONCAT('%', :q, '%'))) " +
            "ORDER BY p.createdAt DESC")
    Page<Post> searchBySubredditPaged(@Param("subredditName") String subredditName, @Param("q") String q, Pageable pageable);
}
