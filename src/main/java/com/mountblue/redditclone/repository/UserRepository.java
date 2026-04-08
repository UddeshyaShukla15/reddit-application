package com.mountblue.redditclone.repository;

import com.mountblue.redditclone.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    Optional<User> findByEmailOrUsername(String email, String username);

    Optional<User> findByUsername(String username);

    Optional<User> findById(Long id);


    @Query("SELECT COALESCE(SUM((p.upvoteCount * 2) - p.downvoteCount), 0) " +
            "FROM Post p WHERE p.user.id = :userId")
    int getPostKarmaByUserId(@Param("userId") Long userId);

//    @Query("SELECT COALESCE(SUM(v.value), 0) " +
//            "FROM Vote v JOIN v.post p " +
//            "WHERE p.user.id = :userId")
//    int getPostKarmaByUserId(@Param("userId") Long userId);

    @Query("SELECT COALESCE(SUM(CASE WHEN cv.value = 1 THEN 1 WHEN cv.value = -1 THEN -1 ELSE 0 END), 0) " +
            "FROM Comment c JOIN CommentVote cv ON c.id = cv.comment.id " +
            "WHERE c.user.id = :userId")
    int getCommentKarmaByUserId(@Param("userId") Long userId);

    @Query("SELECT u FROM User u WHERE u.id <> :excludeId AND LOWER(u.username) LIKE LOWER(CONCAT('%', :q, '%')) ORDER BY u.username")
    List<User> searchByUsernameExcluding(@Param("excludeId") Long excludeId, @Param("q") String q, Pageable pageable);

    @Query("SELECT u FROM User u WHERE LOWER(u.username) LIKE LOWER(CONCAT('%', :q, '%')) ORDER BY u.username")
    List<User> searchByUsername(@Param("q") String q);

    @Query("SELECT u FROM User u WHERE LOWER(u.username) LIKE LOWER(CONCAT('%', :q, '%')) ORDER BY u.username")
    Page<User> searchByUsernamePaged(@Param("q") String q, Pageable pageable);

}
