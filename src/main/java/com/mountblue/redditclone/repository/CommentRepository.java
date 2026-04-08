package com.mountblue.redditclone.repository;

import com.mountblue.redditclone.entity.Comment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

    // ── Search (pageable, visibility-aware) ─────────────────────────────────

    @Query("SELECT c FROM Comment c JOIN c.post p JOIN p.subreddit s " +
            "WHERE LOWER(c.text) LIKE LOWER(CONCAT('%', :q, '%')) " +
            "  AND s.visibility = 'PUBLIC' " +
            "ORDER BY c.createdAt DESC")
    Page<Comment> searchGlobalPublic(@Param("q") String q, Pageable pageable);

    @Query("SELECT c FROM Comment c JOIN c.post p JOIN p.subreddit s " +
            "WHERE LOWER(c.text) LIKE LOWER(CONCAT('%', :q, '%')) " +
            "  AND (s.visibility = 'PUBLIC' OR s.createdBy.id = :viewerId " +
            "    OR EXISTS (SELECT m FROM s.members m WHERE m.id = :viewerId)) " +
            "ORDER BY c.createdAt DESC")
    Page<Comment> searchGlobalForViewer(@Param("q") String q, @Param("viewerId") Long viewerId, Pageable pageable);

    @Query("SELECT c FROM Comment c JOIN c.post p JOIN p.subreddit s " +
            "WHERE c.user.username = :username " +
            "  AND LOWER(c.text) LIKE LOWER(CONCAT('%', :q, '%')) " +
            "  AND s.visibility = 'PUBLIC' " +
            "ORDER BY c.createdAt DESC")
    Page<Comment> searchByUserPublic(@Param("username") String username, @Param("q") String q, Pageable pageable);

    @Query("SELECT c FROM Comment c JOIN c.post p JOIN p.subreddit s " +
            "WHERE c.user.username = :username " +
            "  AND LOWER(c.text) LIKE LOWER(CONCAT('%', :q, '%')) " +
            "  AND (s.visibility = 'PUBLIC' OR s.createdBy.id = :viewerId " +
            "    OR EXISTS (SELECT m FROM s.members m WHERE m.id = :viewerId)) " +
            "ORDER BY c.createdAt DESC")
    Page<Comment> searchByUserForViewer(@Param("username") String username, @Param("q") String q,
                                        @Param("viewerId") Long viewerId, Pageable pageable);

    @Query("SELECT c FROM Comment c WHERE c.post.subreddit.name = :subredditName " +
            "  AND LOWER(c.text) LIKE LOWER(CONCAT('%', :q, '%')) " +
            "ORDER BY c.createdAt DESC")
    Page<Comment> searchBySubredditPaged(@Param("subredditName") String subredditName, @Param("q") String q, Pageable pageable);
}