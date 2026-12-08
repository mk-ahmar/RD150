package com.rd150.webapp.controller;

import com.rd150.webapp.dto.AddGroupMembersRequest;
import com.rd150.webapp.dto.CreateGroupRequest;
import com.rd150.webapp.dto.GroupDetailResponse;
import com.rd150.webapp.dto.GroupMessageResponse;
import com.rd150.webapp.dto.GroupMessagesPageResponse;
import com.rd150.webapp.dto.GroupSummaryResponse;
import com.rd150.webapp.dto.RenameGroupRequest;
import com.rd150.webapp.dto.SendMessageRequest;
import com.rd150.webapp.dto.TypingStatusRequest;
import com.rd150.webapp.dto.UpdateGroupMessagingRequest;
import com.rd150.webapp.model.UserAccount;
import com.rd150.webapp.service.CurrentUserResolver;
import com.rd150.webapp.service.GroupService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/groups")
public class GroupController {
    private final CurrentUserResolver currentUserResolver;
    private final GroupService groupService;
    public GroupController(CurrentUserResolver currentUserResolver, GroupService groupService) {
        this.currentUserResolver = currentUserResolver;
        this.groupService = groupService;
    }
    @GetMapping
    public ResponseEntity<Map<String, Object>> listGroups(HttpServletRequest request) {
        UserAccount currentUser = currentUserResolver.requireWithUsername(request);
        List<GroupSummaryResponse> groups = groupService.listGroups(currentUser);
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store").body(Map.of("groups", groups));
    }
    @PostMapping
    public ResponseEntity<Map<String, Object>> createGroup(@Valid @RequestBody CreateGroupRequest request, HttpServletRequest servletRequest) {
        UserAccount currentUser = currentUserResolver.requireWithUsername(servletRequest);
        GroupDetailResponse created = groupService.createGroup(currentUser, request);
        return ResponseEntity.status(HttpStatus.CREATED).header(HttpHeaders.CACHE_CONTROL, "no-store").body(Map.of("group", created));
    }
    @GetMapping("/{groupId}")
    public ResponseEntity<Map<String, Object>> getGroupDetail(@PathVariable Long groupId, HttpServletRequest request) {
        UserAccount currentUser = currentUserResolver.requireWithUsername(request);
        GroupDetailResponse detail = groupService.getGroupDetail(currentUser, groupId);
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store").body(Map.of("group", detail));
    }
    @PostMapping("/{groupId}/members")
    public ResponseEntity<Map<String, Object>> addMembers(@PathVariable Long groupId, @Valid @RequestBody AddGroupMembersRequest request, HttpServletRequest servletRequest) {
        GroupDetailResponse updated = groupService.addMembers(currentUserResolver.requireWithUsername(servletRequest), groupId, request);
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store").body(Map.of("group", updated));
    }
    @PostMapping("/{groupId}/members/{userId}/promote")
    public ResponseEntity<Map<String, Object>> promoteToAdmin(@PathVariable Long groupId, @PathVariable Long userId, HttpServletRequest request) {
        GroupDetailResponse updated = groupService.promoteToAdmin(currentUserResolver.requireWithUsername(request), groupId, userId);
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store").body(Map.of("group", updated));
    }
    @PostMapping("/{groupId}/members/{userId}/demote")
    public ResponseEntity<Map<String, Object>> demoteFromAdmin(@PathVariable Long groupId, @PathVariable Long userId, HttpServletRequest request) {
        GroupDetailResponse updated = groupService.demoteFromAdmin(currentUserResolver.requireWithUsername(request), groupId, userId);
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store").body(Map.of("group", updated));
    }
    @DeleteMapping("/{groupId}/members/{userId}")
    public ResponseEntity<Map<String, Object>> removeParticipant(@PathVariable Long groupId, @PathVariable Long userId, HttpServletRequest request) {
        GroupDetailResponse updated = groupService.removeParticipant(currentUserResolver.requireWithUsername(request), groupId, userId);
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store").body(Map.of("group", updated));
    }
    @PutMapping("/{groupId}/name")
    public ResponseEntity<Map<String, Object>> renameGroup(@PathVariable Long groupId, @Valid @RequestBody RenameGroupRequest request, HttpServletRequest servletRequest) {
        GroupDetailResponse updated = groupService.renameGroup(currentUserResolver.requireWithUsername(servletRequest), groupId, request);
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store").body(Map.of("group", updated));
    }
    @PutMapping("/{groupId}/messaging")
    public ResponseEntity<Map<String, Object>> updateMessaging(@PathVariable Long groupId, @Valid @RequestBody UpdateGroupMessagingRequest request, HttpServletRequest servletRequest) {
        GroupDetailResponse updated = groupService.updateMessaging(currentUserResolver.requireWithUsername(servletRequest), groupId, request);
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store").body(Map.of("group", updated));
    }
    @GetMapping("/{groupId}/messages")
    public ResponseEntity<GroupMessagesPageResponse> getMessages(@PathVariable Long groupId,
        @RequestParam(name = "afterId", required = false) Long afterId,
        @RequestParam(name = "beforeId", required = false) Long beforeId, HttpServletRequest request) {
        GroupMessagesPageResponse page = groupService.getMessages(currentUserResolver.requireWithUsername(request), groupId, afterId, beforeId);
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store").body(page);
    }
    @PostMapping("/{groupId}/messages")
    public ResponseEntity<Map<String, Object>> sendMessage(@PathVariable Long groupId, @Valid @RequestBody SendMessageRequest request, HttpServletRequest servletRequest) {
        GroupMessageResponse created = groupService.sendMessage(currentUserResolver.requireWithUsername(servletRequest), groupId, request);
        return ResponseEntity.status(HttpStatus.CREATED).header(HttpHeaders.CACHE_CONTROL, "no-store").body(Map.of("message", created));
    }
    @PostMapping("/{groupId}/typing")
    public ResponseEntity<Map<String, Object>> updateTyping(@PathVariable Long groupId, @Valid @RequestBody TypingStatusRequest request, HttpServletRequest servletRequest) {
        groupService.updateTypingStatus(currentUserResolver.requireWithUsername(servletRequest), groupId, Boolean.TRUE.equals(request.typing()));
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store").body(Map.of("ok", true));
    }
}
