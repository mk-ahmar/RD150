package com.rd150.webapp.controller;

import com.rd150.webapp.dto.ChatRequestSummary;
import com.rd150.webapp.dto.FriendsOverviewResponse;
import com.rd150.webapp.dto.SendChatRequestDto;
import com.rd150.webapp.model.UserAccount;
import com.rd150.webapp.service.CurrentUserResolver;
import com.rd150.webapp.service.FriendService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/friends")
public class FriendController {

    private final CurrentUserResolver currentUserResolver;
    private final FriendService friendService;

    public FriendController(
        CurrentUserResolver currentUserResolver,
        FriendService friendService
    ) {
        this.currentUserResolver = currentUserResolver;
        this.friendService = friendService;
    }

    @GetMapping("/requests")
    public ResponseEntity<FriendsOverviewResponse> getOverview(HttpServletRequest servletRequest) {
        UserAccount currentUser = currentUserResolver.requireWithUsername(servletRequest);
        return ResponseEntity
            .ok()
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(friendService.getOverview(currentUser));
    }

    @PostMapping("/requests")
    public ResponseEntity<Map<String, Object>> sendRequest(
        @Valid @RequestBody SendChatRequestDto request,
        HttpServletRequest servletRequest
    ) {
        UserAccount currentUser = currentUserResolver.requireWithUsername(servletRequest);
        ChatRequestSummary summary = friendService.sendRequest(currentUser, request.username());
        HttpStatus status =
            "ACCEPTED".equals(summary.status()) ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity
            .status(status)
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(Map.of("request", summary));
    }

    @PostMapping("/requests/{requestId}/accept")
    public ResponseEntity<Map<String, Object>> acceptRequest(
        @PathVariable Long requestId,
        HttpServletRequest servletRequest
    ) {
        UserAccount currentUser = currentUserResolver.requireWithUsername(servletRequest);
        ChatRequestSummary summary = friendService.acceptRequest(currentUser, requestId);
        return ResponseEntity
            .ok()
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(Map.of("request", summary));
    }

    @PostMapping("/requests/{requestId}/decline")
    public ResponseEntity<Map<String, Object>> declineRequest(
        @PathVariable Long requestId,
        HttpServletRequest servletRequest
    ) {
        UserAccount currentUser = currentUserResolver.requireWithUsername(servletRequest);
        ChatRequestSummary summary = friendService.declineRequest(currentUser, requestId);
        return ResponseEntity
            .ok()
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(Map.of("request", summary));
    }

    @DeleteMapping("/requests/{requestId}")
    public ResponseEntity<Map<String, Object>> cancelRequest(
        @PathVariable Long requestId,
        HttpServletRequest servletRequest
    ) {
        UserAccount currentUser = currentUserResolver.requireWithUsername(servletRequest);
        friendService.cancelRequest(currentUser, requestId);
        return ResponseEntity
            .ok()
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(Map.of("ok", true));
    }
}
