package com.rd150.webapp.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(
    name = "chat_messages",
    indexes = @Index(name = "idx_chat_messages_req_id", columnList = "chat_request_id, id")
)
public class ChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "chat_request_id", nullable = false)
    private ChatRequest chatRequest;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "sender_id", nullable = false)
    private UserAccount sender;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reply_to_id")
    private ChatMessage replyTo;

    @Column(nullable = false, length = 2000)
    private String content;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "read_at")
    private Instant readAt;

    protected ChatMessage() {
    }

    public ChatMessage(
        ChatRequest chatRequest,
        UserAccount sender,
        String content,
        Instant createdAt
    ) {
        this(chatRequest, sender, content, null, createdAt);
    }

    public ChatMessage(
        ChatRequest chatRequest,
        UserAccount sender,
        String content,
        ChatMessage replyTo,
        Instant createdAt
    ) {
        this.chatRequest = chatRequest;
        this.sender = sender;
        this.content = content;
        this.replyTo = replyTo;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public ChatRequest getChatRequest() {
        return chatRequest;
    }

    public UserAccount getSender() {
        return sender;
    }

    public ChatMessage getReplyTo() {
        return replyTo;
    }

    public String getContent() {
        return content;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getDeliveredAt() {
        return deliveredAt;
    }

    public Instant getReadAt() {
        return readAt;
    }

    public ChatMessageStatus getReceiptStatus() {
        if (readAt != null) {
            return ChatMessageStatus.READ;
        }
        if (deliveredAt != null) {
            return ChatMessageStatus.DELIVERED;
        }
        return ChatMessageStatus.SENT;
    }
}
