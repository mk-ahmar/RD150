package com.rd150.webapp.service;

import com.rd150.webapp.dto.TypingUserResponse;
import com.rd150.webapp.model.UserAccount;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * Tracks ephemeral typing indicators in memory with a short TTL to avoid database write overhead.
 */
@Service
public class TypingStatusService {

    private static final Duration TYPING_TTL = Duration.ofSeconds(4);

    private record DirectTypingKey(Long chatRequestId, Long userId) {
    }

    private record GroupTypingEntry(
        Long userId,
        String username,
        String fullName,
        Instant expiresAt
    ) {
    }

    private final ConcurrentHashMap<DirectTypingKey, Instant> directTypers =
        new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, ConcurrentHashMap<Long, GroupTypingEntry>> groupTypers =
        new ConcurrentHashMap<>();

    public void setDirectTyping(Long chatRequestId, Long userId, boolean typing) {
        if (chatRequestId == null || userId == null) {
            return;
        }
        DirectTypingKey key = new DirectTypingKey(chatRequestId, userId);
        if (typing) {
            directTypers.put(key, Instant.now().plus(TYPING_TTL));
        } else {
            directTypers.remove(key);
        }
    }

    public void clearDirectTyping(Long chatRequestId, Long userId) {
        setDirectTyping(chatRequestId, userId, false);
    }

    public boolean isDirectPeerTyping(Long chatRequestId, Long peerUserId) {
        if (chatRequestId == null || peerUserId == null) {
            return false;
        }
        DirectTypingKey key = new DirectTypingKey(chatRequestId, peerUserId);
        Instant expiresAt = directTypers.get(key);
        if (expiresAt == null) {
            return false;
        }
        if (!expiresAt.isAfter(Instant.now())) {
            directTypers.remove(key, expiresAt);
            return false;
        }
        return true;
    }

    public void setGroupTyping(Long groupId, UserAccount user, boolean typing) {
        if (groupId == null || user == null || user.getId() == null) {
            return;
        }
        if (!typing) {
            clearGroupTyping(groupId, user.getId());
            return;
        }
        ConcurrentHashMap<Long, GroupTypingEntry> groupMap = groupTypers.computeIfAbsent(
            groupId,
            ignored -> new ConcurrentHashMap<>()
        );
        groupMap.put(
            user.getId(),
            new GroupTypingEntry(
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                Instant.now().plus(TYPING_TTL)
            )
        );
    }

    public void clearGroupTyping(Long groupId, Long userId) {
        if (groupId == null || userId == null) {
            return;
        }
        ConcurrentHashMap<Long, GroupTypingEntry> groupMap = groupTypers.get(groupId);
        if (groupMap != null) {
            groupMap.remove(userId);
            if (groupMap.isEmpty()) {
                groupTypers.remove(groupId, groupMap);
            }
        }
    }

    public List<TypingUserResponse> getGroupTypers(Long groupId, Long excludeUserId) {
        if (groupId == null) {
            return List.of();
        }
        ConcurrentHashMap<Long, GroupTypingEntry> groupMap = groupTypers.get(groupId);
        if (groupMap == null || groupMap.isEmpty()) {
            return List.of();
        }
        Instant now = Instant.now();
        List<TypingUserResponse> active = new ArrayList<>();
        for (Map.Entry<Long, GroupTypingEntry> entry : groupMap.entrySet()) {
            GroupTypingEntry actor = entry.getValue();
            if (!actor.expiresAt().isAfter(now)) {
                groupMap.remove(entry.getKey(), actor);
                continue;
            }
            if (!actor.userId().equals(excludeUserId)) {
                active.add(new TypingUserResponse(actor.userId(), actor.username(), actor.fullName()));
            }
        }
        if (groupMap.isEmpty()) {
            groupTypers.remove(groupId, groupMap);
        }
        active.sort(Comparator.comparing(TypingUserResponse::username, String.CASE_INSENSITIVE_ORDER));
        return active;
    }
}
