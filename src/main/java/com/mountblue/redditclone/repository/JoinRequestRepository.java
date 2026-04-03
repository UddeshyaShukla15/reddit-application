package com.mountblue.redditclone.repository;

import com.mountblue.redditclone.entity.JoinRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JoinRequestRepository extends JpaRepository<JoinRequest, Long> {
    List<JoinRequest> findBySubredditIdAndStatus(Long subredditId, JoinRequest.Status status);
    List<JoinRequest> findByUserId(Long userId);
    List<JoinRequest> findByUserIdAndSubredditId(Long userId, Long subredditId);
}
