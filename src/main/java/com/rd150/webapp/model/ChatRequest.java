package com.rd150.webapp.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(
    name = "chat_requests",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_chat_requests_pair",
        columnNames = {"user_low_id", "user_high_id"}
    )
)
public class ChatRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_low_id", nullable = false)
    private Long userLowId;

    @Column(name = "user_high_id", nullable = false)
    private Long userHighId;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "sender_id", nullable = false)
    private UserAccount sender;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false)
    private UserAccount recipient;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ChatRequestStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "responded_at")
    private Instant respondedAt;

    protected ChatRequest() {
    }

    public ChatRequest(UserAccount sender, UserAccount recipient, Instant createdAt) {
        this.userLowId = Math.min(sender.getId(), recipient.getId());
        this.userHighId = Math.max(sender.getId(), recipient.getId());
        this.sender = sender;
        this.recipient = recipient;
        this.status = ChatRequestStatus.PENDING;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Long getUserLowId() {
        return userLowId;
    }

    public Long getUserHighId() {
        return userHighId;
    }

    public UserAccount getSender() {
        return sender;
    }

    public UserAccount getRecipient() {
        return recipient;
    }

    public ChatRequestStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getRespondedAt() {
        return respondedAt;
    }

    public boolean involves(Long userId) {
        return sender.getId().equals(userId) || recipient.getId().equals(userId);
    }

    public UserAccount otherParty(Long userId) {
        return sender.getId().equals(userId) ? recipient : sender;
    }

    public void accept(Instant now) {
        this.status = ChatRequestStatus.ACCEPTED;
        this.respondedAt = now;
    }

    public void decline(Instant now) {
        this.status = ChatRequestStatus.DECLINED;
        this.respondedAt = now;
    }

    public void reopen(UserAccount newSender, UserAccount newRecipient, Instant now) {
        this.sender = newSender;
        this.recipient = newRecipient;
        this.status = ChatRequestStatus.PENDING;
        this.createdAt = now;
        this.respondedAt = null;
    }
}
