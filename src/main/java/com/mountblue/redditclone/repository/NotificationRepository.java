package com.mountblue.redditclone.repository;

import com.mountblue.redditclone.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByReceiverIdOrderByCreatedAtDesc(Long userId);

    long countByReceiverIdAndIsReadFalse(Long userId);

    void deleteByReferenceId(Long referenceId);

}
