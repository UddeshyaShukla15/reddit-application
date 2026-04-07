package com.mountblue.redditclone.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Entity
@Table(name = "chat_messages")
@Getter
@Setter
public class ChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sender_username")
    private String senderUsername;

    @Column(name = "sender_id")
    private Long senderId;

    @Column(name = "receiver_username")
    private String receiverUsername;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    // Prefer `sent_at` if present; keep `created_at` for backward compatibility if your table has both.
    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "chat_room_id")
    private Long chatRoomId;   // bigint in DB so must be Long, not String

    @PrePersist
    public void prePersist() {
        if (this.sentAt == null) this.sentAt = LocalDateTime.now();
        if (this.createdAt == null) this.createdAt = this.sentAt;
    }
}
