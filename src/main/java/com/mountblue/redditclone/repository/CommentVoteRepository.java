package com.mountblue.redditclone.repository;

import com.mountblue.redditclone.entity.Comment;
import com.mountblue.redditclone.entity.CommentVote;
import com.mountblue.redditclone.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CommentVoteRepository extends JpaRepository<CommentVote, Long> {
    Optional<CommentVote> findByUserAndComment(User user, Comment comment);
    long countByCommentAndValue(Comment comment, int value);
}
