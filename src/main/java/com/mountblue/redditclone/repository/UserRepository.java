package com.mountblue.redditclone.repository;

import com.mountblue.redditclone.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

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

}
