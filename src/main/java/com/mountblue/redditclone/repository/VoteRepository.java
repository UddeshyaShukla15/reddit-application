package com.mountblue.redditclone.repository;

import com.mountblue.redditclone.entity.Post;
import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.entity.Vote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VoteRepository extends JpaRepository<Vote, Long> {
    Optional<Vote> findByUserAndPost(User user, Post post);
    long countByPostAndValue(Post post, int value);
    /** Used by profile upvoted/downvoted tabs — returns all votes for a user, newest first. */
    List<Vote> findByUserOrderByIdDesc(User user);
}
