package com.rd150.webapp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:grouptestdb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1"
})
class GroupIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private record TestUser(long id, String username, Cookie cookie) {
    }

    private TestUser registerWithUsername(
        String firstName,
        String lastName,
        String email,
        String username
    ) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
            "firstName", firstName,
            "lastName", lastName,
            "email", email,
            "password", "MonochromePass2026!"
        ));
        MvcResult res = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isCreated())
            .andReturn();

        Cookie cookie = res.getResponse().getCookie("rd_session");
        assertThat(cookie).isNotNull();

        MvcResult usernameRes = mockMvc.perform(post("/api/users/username")
                .cookie(cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("username", username))))
            .andExpect(status().isOk())
            .andReturn();

        JsonNode json = objectMapper.readTree(usernameRes.getResponse().getContentAsString());
        long id = json.path("user").path("id").asLong();
        return new TestUser(id, username, cookie);
    }

    private void connectFriends(TestUser sender, TestUser recipient) throws Exception {
        MvcResult reqRes = mockMvc.perform(post("/api/friends/requests")
                .cookie(sender.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("username", recipient.username()))))
            .andExpect(status().isCreated())
            .andReturn();

        long reqId = objectMapper.readTree(reqRes.getResponse().getContentAsString())
            .path("request").path("id").asLong();

        mockMvc.perform(post("/api/friends/requests/" + reqId + "/accept")
                .cookie(recipient.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.request.status").value("ACCEPTED"));
    }

    @Test
    void fullGroupCreationAdminRolesMessagingLockAndRemovalLifecycle() throws Exception {
        // Unauthenticated requests are rejected
        mockMvc.perform(get("/api/groups"))
            .andExpect(status().isUnauthorized());

        // User without username cannot use groups
        MvcResult noUsernameReg = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "firstName", "Pending",
                    "lastName", "User",
                    "email", "pending.group@example.com",
                    "password", "MonochromePass2026!"
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        Cookie noUsernameCookie = noUsernameReg.getResponse().getCookie("rd_session");
        mockMvc.perform(get("/api/groups").cookie(noUsernameCookie))
            .andExpect(status().isForbidden());

        TestUser alice = registerWithUsername("Alice", "Vance", "alice.grp@example.com", "alice_grp");
        TestUser bob = registerWithUsername("Bob", "Stone", "bob.grp@example.com", "bob_grp");
        TestUser charlie = registerWithUsername("Charlie", "Reed", "charlie.grp@example.com", "charlie_grp");
        TestUser dana = registerWithUsername("Dana", "Cole", "dana.grp@example.com", "dana_grp");

        // Graph: Alice <-> Bob, Bob <-> Charlie; Dana is connected to nobody
        connectFriends(alice, bob);
        connectFriends(bob, charlie);

        // Blank group name rejected
        mockMvc.perform(post("/api/groups")
                .cookie(alice.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"   \", \"memberIds\": []}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.name").isNotEmpty());

        // Cannot create a group with a non-friend (Charlie is not Alice's friend)
        mockMvc.perform(post("/api/groups")
                .cookie(alice.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "name", "Secret Club",
                    "memberIds", List.of(bob.id(), charlie.id())
                ))))
            .andExpect(status().isForbidden());

        // Alice creates a group with her friend Bob -> Alice is automatically ADMIN
        MvcResult createRes = mockMvc.perform(post("/api/groups")
                .cookie(alice.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "name", "  Weekend   Crew ",
                    "memberIds", List.of(bob.id())
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.group.name").value("Weekend Crew"))
            .andExpect(jsonPath("$.group.createdById").value(alice.id()))
            .andExpect(jsonPath("$.group.messagingAllowed").value(true))
            .andExpect(jsonPath("$.group.myRole").value("ADMIN"))
            .andExpect(jsonPath("$.group.memberCount").value(2))
            .andExpect(jsonPath("$.group.members[0].userId").value(alice.id()))
            .andExpect(jsonPath("$.group.members[0].role").value("ADMIN"))
            .andExpect(jsonPath("$.group.members[0].creator").value(true))
            .andExpect(jsonPath("$.group.members[1].userId").value(bob.id()))
            .andExpect(jsonPath("$.group.members[1].role").value("MEMBER"))
            .andExpect(jsonPath("$.group.members[1].creator").value(false))
            .andReturn();

        long groupId = objectMapper.readTree(createRes.getResponse().getContentAsString())
            .path("group").path("id").asLong();

        // Both Alice and Bob see the group in their group list
        mockMvc.perform(get("/api/groups").cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.groups.length()").value(1))
            .andExpect(jsonPath("$.groups[0].myRole").value("ADMIN"));

        mockMvc.perform(get("/api/groups").cookie(bob.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.groups.length()").value(1))
            .andExpect(jsonPath("$.groups[0].myRole").value("MEMBER"));

        mockMvc.perform(get("/api/groups/" + groupId).cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.group.members[0].status").value("ONLINE"));

        // Non-member Charlie cannot view group or messages
        mockMvc.perform(get("/api/groups/" + groupId).cookie(charlie.cookie()))
            .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/groups/" + groupId + "/messages").cookie(charlie.cookie()))
            .andExpect(status().isForbidden());

        // Non-admin participant Bob cannot add friends, promote, revoke messaging, or remove participants
        mockMvc.perform(post("/api/groups/" + groupId + "/members")
                .cookie(bob.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("userIds", List.of(charlie.id())))))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/groups/" + groupId + "/members/" + bob.id() + "/promote")
                .cookie(bob.cookie()))
            .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/groups/" + groupId + "/messaging")
                .cookie(bob.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"messagingAllowed\": false}"))
            .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/groups/" + groupId + "/members/" + alice.id())
                .cookie(bob.cookie()))
            .andExpect(status().isForbidden());

        // Admin Alice cannot add Charlie (not Alice's friend)
        mockMvc.perform(post("/api/groups/" + groupId + "/members")
                .cookie(alice.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("userIds", List.of(charlie.id())))))
            .andExpect(status().isForbidden());

        // Admin Alice makes Bob an admin as well
        mockMvc.perform(post("/api/groups/" + groupId + "/members/" + bob.id() + "/promote")
                .cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.group.members[1].userId").value(bob.id()))
            .andExpect(jsonPath("$.group.members[1].role").value("ADMIN"));

        // Now admin Bob can add his friend Charlie to the group
        mockMvc.perform(post("/api/groups/" + groupId + "/members")
                .cookie(bob.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("userIds", List.of(charlie.id())))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.group.memberCount").value(3))
            .andExpect(jsonPath("$.group.members[2].userId").value(charlie.id()))
            .andExpect(jsonPath("$.group.members[2].role").value("MEMBER"));

        // Duplicate add returns 409 Conflict
        mockMvc.perform(post("/api/groups/" + groupId + "/members")
                .cookie(bob.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("userIds", List.of(charlie.id())))))
            .andExpect(status().isConflict());

        // All participants can message when messagingAllowed is true
        MvcResult msg1Res = mockMvc.perform(post("/api/groups/" + groupId + "/messages")
                .cookie(charlie.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\": \"Hello everyone!\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.message.senderUsername").value("charlie_grp"))
            .andExpect(jsonPath("$.message.senderRole").value("MEMBER"))
            .andReturn();

        long firstMsgId = objectMapper.readTree(msg1Res.getResponse().getContentAsString())
            .path("message").path("id").asLong();

        // Admin Bob revokes messaging in the group
        mockMvc.perform(put("/api/groups/" + groupId + "/messaging")
                .cookie(bob.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"messagingAllowed\": false}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.group.messagingAllowed").value(false));

        // Regular participant Charlie cannot send messages or signal typing while revoked
        mockMvc.perform(post("/api/groups/" + groupId + "/messages")
                .cookie(charlie.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\": \"Trying while revoked\"}"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/groups/" + groupId + "/typing")
                .cookie(charlie.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"typing\": true}"))
            .andExpect(status().isForbidden());

        // Admins Alice and Bob can still message while restricted to admins
        MvcResult adminMsgRes = mockMvc.perform(post("/api/groups/" + groupId + "/messages")
                .cookie(alice.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\": \"Admin announcement\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.message.senderRole").value("ADMIN"))
            .andReturn();

        long adminMsgId = objectMapper.readTree(adminMsgRes.getResponse().getContentAsString())
            .path("message").path("id").asLong();

        // Charlie still sees messages incrementally and sees messagingAllowed=false
        mockMvc.perform(get("/api/groups/" + groupId + "/messages")
                .param("afterId", String.valueOf(firstMsgId))
                .cookie(charlie.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.messagingAllowed").value(false))
            .andExpect(jsonPath("$.myRole").value("MEMBER"))
            .andExpect(jsonPath("$.messages.length()").value(1))
            .andExpect(jsonPath("$.messages[0].content").value("Admin announcement"));

        // Admin Alice re-allows messaging in the group
        mockMvc.perform(put("/api/groups/" + groupId + "/messaging")
                .cookie(alice.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"messagingAllowed\": true}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.group.messagingAllowed").value(true));

        // Regular participant Charlie replies directly to Alice's announcement message
        mockMvc.perform(post("/api/groups/" + groupId + "/messages")
                .cookie(charlie.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "content", "Glad to be able to reply!",
                    "replyToMessageId", adminMsgId
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.message.replyTo.id").value(adminMsgId))
            .andExpect(jsonPath("$.message.replyTo.senderUsername").value("alice_grp"))
            .andExpect(jsonPath("$.message.replyTo.content").value("Admin announcement"));

        // Replying to a nonexistent group message returns 404 Not Found
        mockMvc.perform(post("/api/groups/" + groupId + "/messages")
                .cookie(charlie.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "content", "Reply to missing",
                    "replyToMessageId", 999999L
                ))))
            .andExpect(status().isNotFound());

        // Group typing indicator lifecycle: non-member Dana is forbidden; members & admins publish typingUsers
        mockMvc.perform(post("/api/groups/" + groupId + "/typing")
                .cookie(dana.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"typing\": true}"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/groups/" + groupId + "/typing")
                .cookie(bob.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"typing\": true}"))
            .andExpect(status().isOk());

        mockMvc.perform(post("/api/groups/" + groupId + "/typing")
                .cookie(charlie.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"typing\": true}"))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/groups/" + groupId + "/messages").cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.typingUsers.length()").value(2))
            .andExpect(jsonPath("$.typingUsers[0].username").value("bob_grp"))
            .andExpect(jsonPath("$.typingUsers[1].username").value("charlie_grp"));

        mockMvc.perform(get("/api/groups").cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.groups[0].typingUsers.length()").value(2));

        // Sending a message clears Charlie's typing indicator automatically; explicit false clears Bob's
        mockMvc.perform(post("/api/groups/" + groupId + "/messages")
                .cookie(charlie.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\": \"Finished group thought\"}"))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/groups/" + groupId + "/typing")
                .cookie(bob.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"typing\": false}"))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/groups/" + groupId + "/messages").cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.typingUsers.length()").value(0));

        // Non-admin Charlie cannot rename the group or remove admin access
        mockMvc.perform(put("/api/groups/" + groupId + "/name")
                .cookie(charlie.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"Hijacked Name\"}"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/groups/" + groupId + "/members/" + bob.id() + "/demote")
                .cookie(charlie.cookie()))
            .andExpect(status().isForbidden());

        // Blank rename fails validation
        mockMvc.perform(put("/api/groups/" + groupId + "/name")
                .cookie(bob.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"   \"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.name").isNotEmpty());

        // Admin Bob renames the group
        mockMvc.perform(put("/api/groups/" + groupId + "/name")
                .cookie(bob.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"  Sunday   Crew  \"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.group.name").value("Sunday Crew"));

        mockMvc.perform(get("/api/groups").cookie(charlie.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.groups[0].name").value("Sunday Crew"));

        // Promoted admin Bob cannot remove admin access from creator Alice or himself
        mockMvc.perform(post("/api/groups/" + groupId + "/members/" + alice.id() + "/demote")
                .cookie(bob.cookie()))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/groups/" + groupId + "/members/" + bob.id() + "/demote")
                .cookie(bob.cookie()))
            .andExpect(status().isBadRequest());

        // Admin Alice removes Bob from admin post without removing him from the group
        mockMvc.perform(post("/api/groups/" + groupId + "/members/" + bob.id() + "/demote")
                .cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.group.memberCount").value(3))
            .andExpect(jsonPath("$.group.members[1].userId").value(bob.id()))
            .andExpect(jsonPath("$.group.members[1].role").value("MEMBER"));

        // Demoted Bob can no longer rename the group or remove participants
        mockMvc.perform(put("/api/groups/" + groupId + "/name")
                .cookie(bob.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"Should Fail\"}"))
            .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/groups/" + groupId + "/members/" + charlie.id())
                .cookie(bob.cookie()))
            .andExpect(status().isForbidden());

        // Admin Alice can re-promote Bob back to ADMIN
        mockMvc.perform(post("/api/groups/" + groupId + "/members/" + bob.id() + "/promote")
                .cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.group.members[1].userId").value(bob.id()))
            .andExpect(jsonPath("$.group.members[1].role").value("ADMIN"));

        // Non-admin Charlie cannot remove participants
        mockMvc.perform(delete("/api/groups/" + groupId + "/members/" + bob.id())
                .cookie(charlie.cookie()))
            .andExpect(status().isForbidden());

        // Promoted admin Bob cannot remove the group creator Alice
        mockMvc.perform(delete("/api/groups/" + groupId + "/members/" + alice.id())
                .cookie(bob.cookie()))
            .andExpect(status().isForbidden());

        // Admin cannot remove themselves
        mockMvc.perform(delete("/api/groups/" + groupId + "/members/" + alice.id())
                .cookie(alice.cookie()))
            .andExpect(status().isBadRequest());

        // Admin Bob removes participant Charlie
        mockMvc.perform(delete("/api/groups/" + groupId + "/members/" + charlie.id())
                .cookie(bob.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.group.memberCount").value(2));

        // Removed Charlie no longer sees group and gets 403 on all group actions
        mockMvc.perform(get("/api/groups").cookie(charlie.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.groups.length()").value(0));

        mockMvc.perform(get("/api/groups/" + groupId + "/messages").cookie(charlie.cookie()))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/groups/" + groupId + "/messages")
                .cookie(charlie.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\": \"After removal\"}"))
            .andExpect(status().isForbidden());

        // Remaining members still see Charlie's past messages intact
        mockMvc.perform(get("/api/groups/" + groupId + "/messages").cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.messages.length()").value(4))
            .andExpect(jsonPath("$.hasMoreOlder").value(false))
            .andExpect(jsonPath("$.messages[0].senderRole").value("FORMER_MEMBER"));

        // Cursor pagination via beforeId returns only messages strictly before adminMsgId
        mockMvc.perform(get("/api/groups/" + groupId + "/messages")
                .param("beforeId", String.valueOf(adminMsgId))
                .cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.messages.length()").value(1))
            .andExpect(jsonPath("$.messages[0].id").value(firstMsgId))
            .andExpect(jsonPath("$.hasMoreOlder").value(false));

        // Creator Alice can remove promoted admin Bob, and Dana (stranger) has no access
        mockMvc.perform(delete("/api/groups/" + groupId + "/members/" + bob.id())
                .cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.group.memberCount").value(1));

        mockMvc.perform(get("/api/groups/" + groupId).cookie(dana.cookie()))
            .andExpect(status().isForbidden());

        // Alice can re-add Bob as a regular MEMBER
        mockMvc.perform(post("/api/groups/" + groupId + "/members")
                .cookie(alice.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("userIds", List.of(bob.id())))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.group.memberCount").value(2))
            .andExpect(jsonPath("$.group.members[1].userId").value(bob.id()))
            .andExpect(jsonPath("$.group.members[1].role").value("MEMBER"));

        // Creating a group with omitted memberIds assigns creator as ADMIN and allows adding friends later
        MvcResult soloGroupRes = mockMvc.perform(post("/api/groups")
                .cookie(alice.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"Study Notes\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.group.memberCount").value(1))
            .andExpect(jsonPath("$.group.myRole").value("ADMIN"))
            .andReturn();

        long soloGroupId = objectMapper.readTree(soloGroupRes.getResponse().getContentAsString())
            .path("group").path("id").asLong();
        assertThat(soloGroupId).isPositive();

        // Missing group returns 404 Not Found
        mockMvc.perform(get("/api/groups/999999").cookie(alice.cookie()))
            .andExpect(status().isNotFound());

        // Cannot reply to a message belonging to a different group
        mockMvc.perform(post("/api/groups/" + soloGroupId + "/messages")
                .cookie(alice.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "content", "Cross-group reply attempt",
                    "replyToMessageId", firstMsgId
                ))))
            .andExpect(status().isForbidden());
    }
}
