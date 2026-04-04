package com.mountblue.redditclone.service;

import com.mountblue.redditclone.entity.Notification;
import com.mountblue.redditclone.entity.User;
import com.mountblue.redditclone.repository.NotificationRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    public void send(User receiver, String message) {
        Notification n = new Notification();
        n.setReceiver(receiver);
        n.setMessage(message);
        notificationRepository.save(n);
    }

    public void send(User receiver, String message, Long refId) {
        Notification n = new Notification();
        n.setReceiver(receiver);
        n.setMessage(message);
        n.setReferenceId(refId);
        notificationRepository.save(n);
    }

    public List<Notification> getUserNotifications(Long userId) {
        return notificationRepository.findByReceiverIdOrderByCreatedAtDesc(userId);
    }

    public long getUnreadCount(Long userId) {
        return notificationRepository.countByReceiverIdAndIsReadFalse(userId);
    }

    public void markAsRead(Long notificationId) {
        notificationRepository.findById(notificationId).ifPresent(n -> {
            n.setRead(true);
            notificationRepository.save(n);
        });
    }

    @Transactional
    public void deleteByReferenceId(Long referenceId) {
        notificationRepository.deleteByReferenceId(referenceId);
    }
}