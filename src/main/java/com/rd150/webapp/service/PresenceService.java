package com.rd150.webapp.service;

import com.rd150.webapp.model.PresenceStatus;
import com.rd150.webapp.repository.UserSessionRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Resolves MS Teams-style presence:
 * - ONLINE: user has an active session and recent foreground heartbeat.
 * - AWAY: user has an active session in DB but is idle or tab-hidden.
 * - OFFLINE: user has no active non-expired session in DB.
 */
@Service
public class PresenceService {

    private static final Duration ONLINE_TTL = Duration.ofSeconds(45);

    private final UserSessionRepository sessionRepository;
    private final ConcurrentHashMap<Long, Instant> onlineUntilByUserId = new ConcurrentHashMap<>();

    public PresenceService(UserSessionRepository sessionRepository) {
        this.sessionRepository = sessionRepository;
    }

    public void markOnline(Long userId) {
        if (userId != null) {
            onlineUntilByUserId.put(userId, Instant.now().plus(ONLINE_TTL));
        }
    }

    public void markAway(Long userId) {
        if (userId != null) {
            onlineUntilByUserId.remove(userId);
        }
    }

    @Transactional(readOnly = true)
    public Map<Long, PresenceStatus> resolveStatuses(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }
        Instant now = Instant.now();
        Set<Long> activeSessionUserIds = new HashSet<>(
            sessionRepository.findActiveUserIds(userIds, now)
        );
        Map<Long, PresenceStatus> resolved = new HashMap<>();
        for (Long userId : userIds) {
            if (userId == null) {
                continue;
            }
            if (!activeSessionUserIds.contains(userId)) {
                onlineUntilByUserId.remove(userId);
                resolved.put(userId, PresenceStatus.OFFLINE);
                continue;
            }
            Instant onlineUntil = onlineUntilByUserId.get(userId);
            if (onlineUntil != null && onlineUntil.isAfter(now)) {
                resolved.put(userId, PresenceStatus.ONLINE);
            } else {
                if (onlineUntil != null) {
                    onlineUntilByUserId.remove(userId, onlineUntil);
                }
                resolved.put(userId, PresenceStatus.AWAY);
            }
        }
        return resolved;
    }

    @Transactional(readOnly = true)
    public PresenceStatus resolveStatus(Long userId) {
        if (userId == null) {
            return PresenceStatus.OFFLINE;
        }
        return resolveStatuses(List.of(userId)).getOrDefault(userId, PresenceStatus.OFFLINE);
    }
}
