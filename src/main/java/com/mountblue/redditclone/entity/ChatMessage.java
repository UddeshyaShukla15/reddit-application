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

    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Column(name = "chat_room_id")
    private Long chatRoomId;   // bigint in DB so must be Long, not String

    @PrePersist
    public void prePersist() {
        if (this.sentAt == null) this.sentAt = LocalDateTime.now();
    }
}
