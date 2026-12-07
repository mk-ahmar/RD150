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
    name = "group_messages",
    indexes = @Index(name = "idx_group_messages_group_id", columnList = "group_id, id")
)
public class GroupMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id", nullable = false)
    private ChatGroup group;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "sender_id", nullable = false)
    private UserAccount sender;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reply_to_id")
    private GroupMessage replyTo;

    @Column(nullable = false, length = 2000)
    private String content;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected GroupMessage() {
    }

    public GroupMessage(
        ChatGroup group,
        UserAccount sender,
        String content,
        Instant createdAt
    ) {
        this(group, sender, content, null, createdAt);
    }

    public GroupMessage(
        ChatGroup group,
        UserAccount sender,
        String content,
        GroupMessage replyTo,
        Instant createdAt
    ) {
        this.group = group;
        this.sender = sender;
        this.content = content;
        this.replyTo = replyTo;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public ChatGroup getGroup() {
        return group;
    }

    public UserAccount getSender() {
        return sender;
    }

    public GroupMessage getReplyTo() {
        return replyTo;
    }

    public String getContent() {
        return content;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
