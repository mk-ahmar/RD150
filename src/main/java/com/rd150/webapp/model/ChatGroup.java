package com.rd150.webapp.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "chat_groups")
public class ChatGroup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String name;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "created_by_id", nullable = false)
    private UserAccount createdBy;

    @Column(name = "messaging_allowed", nullable = false)
    private boolean messagingAllowed;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ChatGroup() {
    }

    public ChatGroup(String name, UserAccount createdBy, Instant createdAt) {
        this.name = name;
        this.createdBy = createdBy;
        this.messagingAllowed = true;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public UserAccount getCreatedBy() {
        return createdBy;
    }

    public boolean isMessagingAllowed() {
        return messagingAllowed;
    }

    public void setMessagingAllowed(boolean messagingAllowed) {
        this.messagingAllowed = messagingAllowed;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
