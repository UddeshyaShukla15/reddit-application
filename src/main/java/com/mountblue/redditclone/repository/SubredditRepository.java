package com.mountblue.redditclone.repository;

import com.mountblue.redditclone.entity.Subreddit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SubredditRepository extends JpaRepository<Subreddit, Long> {

    Optional<Subreddit> findByName(String name);

    boolean existsByName(String name);

    List<Subreddit> findByCategoryId(Long categoryId);

    @Query("SELECT s FROM Subreddit s WHERE LOWER(s.name) LIKE LOWER(CONCAT('%', :q, '%')) OR LOWER(s.description) LIKE LOWER(CONCAT('%', :q, '%')) ORDER BY s.name")
    List<Subreddit> searchByNameOrDescription(@Param("q") String q);

    // In SubredditRepository or a MembershipRepository
    @Query("SELECT COUNT(m) > 0 FROM Subreddit s JOIN s.members m WHERE s.id = :subId AND m.id = :userId")
    boolean isMember(@Param("subId") Long subId, @Param("userId") Long userId);
}
