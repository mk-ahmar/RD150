package com.rd150.webapp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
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
    "spring.datasource.url=jdbc:h2:mem:chattestdb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1"
})
class FriendsAndChatIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private record TestUser(long id, Cookie cookie) {
    }

    private TestUser registerUser(String firstName, String lastName, String email) throws Exception {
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

        JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
        long id = json.path("user").path("id").asLong();
        Cookie cookie = res.getResponse().getCookie("rd_session");
        assertThat(cookie).isNotNull();
        return new TestUser(id, cookie);
    }

    @Test
    void usernameSetupFriendSearchRequestsAndTwoWayChatLifecycle() throws Exception {
        TestUser alice = registerUser("Alice", "Vance", "alice.chat@example.com");
        TestUser bob = registerUser("Bob", "Stone", "bob.chat@example.com");
        TestUser charlie = registerUser("Charlie", "Reed", "charlie.chat@example.com");

        // Must set username before searching or sending requests
        mockMvc.perform(get("/api/users/search").param("q", "bob").cookie(alice.cookie()))
            .andExpect(status().isForbidden());

        // Invalid username rejected
        mockMvc.perform(post("/api/users/username")
                .cookie(alice.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"ab\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.username").isNotEmpty());

        // Alice sets unique username (leading @ and uppercase normalized)
        mockMvc.perform(post("/api/users/username")
                .cookie(alice.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"@Alice_One\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.username").value("alice_one"));

        // Duplicate username rejected (case-insensitive)
        mockMvc.perform(post("/api/users/username")
                .cookie(bob.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"ALICE_ONE\"}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.errors.username").isNotEmpty());

        // Bob and Charlie set their unique usernames
        mockMvc.perform(post("/api/users/username")
                .cookie(bob.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"bob_two\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.username").value("bob_two"));

        mockMvc.perform(post("/api/users/username")
                .cookie(charlie.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"charlie_three\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.username").value("charlie_three"));

        // Search excludes self and hides email addresses
        mockMvc.perform(get("/api/users/search").param("q", "@bob").cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.users.length()").value(1))
            .andExpect(jsonPath("$.users[0].username").value("bob_two"))
            .andExpect(jsonPath("$.users[0].relationshipStatus").value("NONE"))
            .andExpect(jsonPath("$.users[0].email").doesNotExist());

        mockMvc.perform(get("/api/users/search").param("q", "alice").cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.users.length()").value(0));

        // Alice sends chat request to Bob
        MvcResult sendRes = mockMvc.perform(post("/api/friends/requests")
                .cookie(alice.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"bob_two\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.request.status").value("PENDING"))
            .andReturn();

        long reqId = objectMapper.readTree(sendRes.getResponse().getContentAsString())
            .path("request").path("id").asLong();

        // Cannot chat before friend accepts
        mockMvc.perform(post("/api/chats/" + bob.id() + "/messages")
                .cookie(alice.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\": \"Hello before accept\"}"))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/chats/" + alice.id() + "/messages").cookie(bob.cookie()))
            .andExpect(status().isForbidden());

        // Sender or unrelated user cannot accept Bob's incoming request
        mockMvc.perform(post("/api/friends/requests/" + reqId + "/accept").cookie(alice.cookie()))
            .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/friends/requests/" + reqId + "/accept").cookie(charlie.cookie()))
            .andExpect(status().isForbidden());

        // Bob declines, then Alice re-requests, then Bob accepts
        mockMvc.perform(post("/api/friends/requests/" + reqId + "/decline").cookie(bob.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.request.status").value("DECLINED"));

        mockMvc.perform(post("/api/chats/" + bob.id() + "/messages")
                .cookie(alice.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\": \"Hello after decline\"}"))
            .andExpect(status().isForbidden());

        MvcResult reReqRes = mockMvc.perform(post("/api/friends/requests")
                .cookie(alice.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"bob_two\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.request.status").value("PENDING"))
            .andReturn();

        long reReqId = objectMapper.readTree(reReqRes.getResponse().getContentAsString())
            .path("request").path("id").asLong();

        mockMvc.perform(post("/api/friends/requests/" + reReqId + "/accept").cookie(bob.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.request.status").value("ACCEPTED"));

        // Both see each other in friends overview
        mockMvc.perform(get("/api/friends/requests").cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.friends.length()").value(1))
            .andExpect(jsonPath("$.friends[0].friend.username").value("bob_two"));

        mockMvc.perform(get("/api/friends/requests").cookie(bob.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.friends.length()").value(1))
            .andExpect(jsonPath("$.friends[0].friend.username").value("alice_one"));

        // Alice sends a message: initially SENT (>), then DELIVERED (>>) when Bob's app syncs,
        // then READ (sky-blue >>) when Bob reads the conversation.
        MvcResult msg1Res = mockMvc.perform(post("/api/chats/" + bob.id() + "/messages")
                .cookie(alice.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\": \"Hey Bob!\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.message.senderUsername").value("alice_one"))
            .andExpect(jsonPath("$.message.content").value("Hey Bob!"))
            .andExpect(jsonPath("$.message.status").value("SENT"))
            .andReturn();

        long firstMsgId = objectMapper.readTree(msg1Res.getResponse().getContentAsString())
            .path("message").path("id").asLong();

        mockMvc.perform(get("/api/chats/" + bob.id() + "/messages").cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.deliveredUpToId").value(0))
            .andExpect(jsonPath("$.readUpToId").value(0))
            .andExpect(jsonPath("$.messages[0].status").value("SENT"));

        // Bob fetches overview -> message reaches Bob's client (DELIVERED)
        mockMvc.perform(get("/api/friends/requests").cookie(bob.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.friends[0].lastMessage").value("Hey Bob!"));

        mockMvc.perform(get("/api/chats/" + bob.id() + "/messages")
                .param("afterId", String.valueOf(firstMsgId))
                .cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.deliveredUpToId").value(firstMsgId))
            .andExpect(jsonPath("$.readUpToId").value(0));

        mockMvc.perform(get("/api/friends/requests").cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.friends[0].lastMessageStatus").value("DELIVERED"));

        MvcResult msg2Res = mockMvc.perform(post("/api/chats/" + alice.id() + "/messages")
                .cookie(bob.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\": \"Hi Alice, glad to connect!\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.message.senderUsername").value("bob_two"))
            .andExpect(jsonPath("$.message.status").value("SENT"))
            .andReturn();

        long secondMsgId = objectMapper.readTree(msg2Res.getResponse().getContentAsString())
            .path("message").path("id").asLong();

        // Unapproved third user Charlie still cannot read or mark read on Alice-Bob chat
        mockMvc.perform(get("/api/chats/" + bob.id() + "/messages").cookie(charlie.cookie()))
            .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/chats/" + bob.id() + "/read").cookie(charlie.cookie()))
            .andExpect(status().isForbidden());

        // Bob opens and marks chat read -> Alice sees READ watermark on firstMsgId
        mockMvc.perform(post("/api/chats/" + alice.id() + "/read")
                .cookie(bob.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"upToId\": " + firstMsgId + "}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.readCount").value(1));

        mockMvc.perform(get("/api/chats/" + bob.id() + "/messages")
                .param("afterId", String.valueOf(secondMsgId))
                .cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.deliveredUpToId").value(firstMsgId))
            .andExpect(jsonPath("$.readUpToId").value(firstMsgId));

        mockMvc.perform(get("/api/chats/" + bob.id() + "/messages").cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.messages[0].status").value("READ"))
            .andExpect(jsonPath("$.messages[0].readAt").isNotEmpty());

        // Bob reads full chat and incremental messages after firstMsgId
        mockMvc.perform(get("/api/chats/" + alice.id() + "/messages").cookie(bob.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.messages.length()").value(2))
            .andExpect(jsonPath("$.messages[0].content").value("Hey Bob!"))
            .andExpect(jsonPath("$.messages[1].content").value("Hi Alice, glad to connect!"));

        mockMvc.perform(get("/api/chats/" + alice.id() + "/messages")
                .param("afterId", String.valueOf(firstMsgId))
                .cookie(bob.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.messages.length()").value(1))
            .andExpect(jsonPath("$.messages[0].content").value("Hi Alice, glad to connect!"));

        // Alice replies directly to Bob's second message (WhatsApp-style quoted reply)
        mockMvc.perform(post("/api/chats/" + bob.id() + "/messages")
                .cookie(alice.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "content", "Same here, Bob!",
                    "replyToMessageId", secondMsgId
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.message.replyTo.id").value(secondMsgId))
            .andExpect(jsonPath("$.message.replyTo.senderUsername").value("bob_two"))
            .andExpect(jsonPath("$.message.replyTo.content").value("Hi Alice, glad to connect!"));

        mockMvc.perform(get("/api/chats/" + alice.id() + "/messages").cookie(bob.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.messages.length()").value(3))
            .andExpect(jsonPath("$.hasMoreOlder").value(false))
            .andExpect(jsonPath("$.messages[2].replyTo.id").value(secondMsgId))
            .andExpect(jsonPath("$.messages[2].replyTo.content").value("Hi Alice, glad to connect!"));

        // Cursor pagination via beforeId fetches older messages strictly before the given ID
        mockMvc.perform(get("/api/chats/" + alice.id() + "/messages")
                .param("beforeId", String.valueOf(secondMsgId))
                .cookie(bob.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.messages.length()").value(1))
            .andExpect(jsonPath("$.messages[0].id").value(firstMsgId))
            .andExpect(jsonPath("$.messages[0].content").value("Hey Bob!"))
            .andExpect(jsonPath("$.hasMoreOlder").value(false));

        // Mutual reverse request auto-accepts, and sender can cancel pending requests
        MvcResult charlieReq = mockMvc.perform(post("/api/friends/requests")
                .cookie(charlie.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"bob_two\"}"))
            .andExpect(status().isCreated())
            .andReturn();

        long charlieReqId = objectMapper.readTree(charlieReq.getResponse().getContentAsString())
            .path("request").path("id").asLong();

        mockMvc.perform(delete("/api/friends/requests/" + charlieReqId).cookie(charlie.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ok").value(true));

        mockMvc.perform(post("/api/friends/requests")
                .cookie(charlie.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"alice_one\"}"))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/friends/requests")
                .cookie(alice.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"charlie_three\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.request.status").value("ACCEPTED"));

        // Cannot reply to a message from a different 1:1 conversation
        mockMvc.perform(post("/api/chats/" + charlie.id() + "/messages")
                .cookie(alice.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "content", "Cross-chat reply attempt",
                    "replyToMessageId", secondMsgId
                ))))
            .andExpect(status().isForbidden());

        // Typing indicator lifecycle: unconnected user cannot signal typing; accepted friend sees peerTyping
        mockMvc.perform(post("/api/chats/" + charlie.id() + "/typing")
                .cookie(bob.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"typing\": true}"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/chats/" + bob.id() + "/typing")
                .cookie(alice.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"typing\": true}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ok").value(true));

        mockMvc.perform(get("/api/chats/" + alice.id() + "/messages").cookie(bob.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.peerTyping").value(true));

        mockMvc.perform(get("/api/friends/requests").cookie(bob.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.friends[?(@.friend.username == 'alice_one')].peerTyping")
                .value(org.hamcrest.Matchers.hasItem(true)));

        // Alice still sees peerTyping=false because Bob is not typing
        mockMvc.perform(get("/api/chats/" + bob.id() + "/messages").cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.peerTyping").value(false));

        // Sending a message clears Alice's typing status immediately
        mockMvc.perform(post("/api/chats/" + bob.id() + "/messages")
                .cookie(alice.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\": \"Done typing\"}"))
            .andExpect(status().isCreated());

        mockMvc.perform(get("/api/chats/" + alice.id() + "/messages").cookie(bob.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.peerTyping").value(false))
            .andExpect(jsonPath("$.peerStatus").value("ONLINE"));

        // Presence states: Bob active -> ONLINE, Bob away -> AWAY, Bob logged out -> OFFLINE
        mockMvc.perform(get("/api/chats/" + bob.id() + "/messages").cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.peerStatus").value("ONLINE"));

        mockMvc.perform(post("/api/users/presence")
                .cookie(bob.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\": false}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("AWAY"));

        mockMvc.perform(get("/api/chats/" + bob.id() + "/messages").cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.peerStatus").value("AWAY"));

        mockMvc.perform(get("/api/friends/requests").cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.friends[?(@.friend.username == 'bob_two')].friend.status")
                .value(org.hamcrest.Matchers.hasItem("AWAY")));

        mockMvc.perform(get("/api/users/search").param("q", "bob").cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.users[0].status").value("AWAY"));

        mockMvc.perform(post("/api/auth/logout").cookie(bob.cookie()))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/chats/" + bob.id() + "/messages").cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.peerStatus").value("OFFLINE"));

        mockMvc.perform(get("/api/friends/requests").cookie(alice.cookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.friends[?(@.friend.username == 'bob_two')].friend.status")
                .value(org.hamcrest.Matchers.hasItem("OFFLINE")));
    }

    @Test
    void profileUpdateChangesNameUsernameAndEmailSafely() throws Exception {
        TestUser dana = registerUser("Dana", "Cole", "dana.profile@example.com");
        TestUser evan = registerUser("Evan", "Ward", "evan.profile@example.com");

        // Must complete initial username setup before updating full profile
        mockMvc.perform(post("/api/users/username")
                .cookie(dana.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"dana_cole\"}"))
            .andExpect(status().isOk());

        mockMvc.perform(post("/api/users/username")
                .cookie(evan.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"evan_ward\"}"))
            .andExpect(status().isOk());

        // Rejects conflicting username or email belonging to another user
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .put("/api/users/profile")
                .cookie(dana.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "firstName": "Dana",
                      "lastName": "Cole",
                      "username": "evan_ward",
                      "email": "dana.profile@example.com"
                    }
                    """))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.errors.username").isNotEmpty());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .put("/api/users/profile")
                .cookie(dana.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "firstName": "Dana",
                      "lastName": "Cole",
                      "username": "dana_cole",
                      "email": "evan.profile@example.com"
                    }
                    """))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.errors.email").isNotEmpty());

        // Successful profile update updates name, username, and email
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .put("/api/users/profile")
                .cookie(dana.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "firstName": "  Danae  ",
                      "lastName": "  Cross ",
                      "username": " @Danae_Cross ",
                      "email": "  DANAE.CROSS@Example.COM "
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.firstName").value("Danae"))
            .andExpect(jsonPath("$.user.lastName").value("Cross"))
            .andExpect(jsonPath("$.user.fullName").value("Danae Cross"))
            .andExpect(jsonPath("$.user.username").value("danae_cross"))
            .andExpect(jsonPath("$.user.email").value("danae.cross@example.com"));

        // Updated email works for direct login
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "email": "danae.cross@example.com",
                      "password": "MonochromePass2026!"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.username").value("danae_cross"))
            .andExpect(jsonPath("$.user.fullName").value("Danae Cross"));
    }
}
