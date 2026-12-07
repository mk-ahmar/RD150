package com.rd150.webapp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:pwresettestdb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1"
})
class PasswordResetIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void forgotPasswordEmailOnlyAndAuthenticatedResetLifecycle() throws Exception {
        // Register user
        MvcResult regRes = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "firstName", "Maya",
                    "lastName", "Lin",
                    "email", "maya.reset@example.com",
                    "password", "InitialPass2026!"
                ))))
            .andExpect(status().isCreated())
            .andReturn();

        Cookie sessionBeforeForgot = regRes.getResponse().getCookie("rd_session");
        assertThat(sessionBeforeForgot).isNotNull();

        // Unknown email rejected with 404 and email error
        mockMvc.perform(post("/api/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"nobody@example.com\"}"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.errors.email").isNotEmpty());

        // Invalid email rejected with 400
        mockMvc.perform(post("/api/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"bad-email\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.email").isNotEmpty());

        // Forgot password accepts ONLY email (case-insensitive)
        MvcResult forgotRes = mockMvc.perform(post("/api/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"  MAYA.RESET@Example.COM \"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("maya.reset@example.com"))
            .andExpect(jsonPath("$.resetToken").isNotEmpty())
            .andReturn();

        String resetToken = objectMapper.readTree(forgotRes.getResponse().getContentAsString())
            .path("resetToken").asText();

        // Too-short new password rejected
        mockMvc.perform(post("/api/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "token", resetToken,
                    "newPassword", "short"
                ))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.newPassword").isNotEmpty());

        // Valid reset completes cleanly
        mockMvc.perform(post("/api/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "token", resetToken,
                    "newPassword", "UpdatedPass2026!"
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ok").value(true));

        // Reset token is single-use
        mockMvc.perform(post("/api/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "token", resetToken,
                    "newPassword", "AnotherPass2026!"
                ))))
            .andExpect(status().isBadRequest());

        // Old sessions are invalidated on forgot-password reset
        mockMvc.perform(get("/api/auth/me").cookie(sessionBeforeForgot))
            .andExpect(status().isUnauthorized());

        // Old password fails; new password logs in
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", "maya.reset@example.com",
                    "password", "InitialPass2026!"
                ))))
            .andExpect(status().isUnauthorized());

        MvcResult login1 = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", "maya.reset@example.com",
                    "password", "UpdatedPass2026!"
                ))))
            .andExpect(status().isOk())
            .andReturn();
        Cookie olderSession = login1.getResponse().getCookie("rd_session");

        MvcResult login2 = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", "maya.reset@example.com",
                    "password", "UpdatedPass2026!"
                ))))
            .andExpect(status().isOk())
            .andReturn();
        Cookie currentSession = login2.getResponse().getCookie("rd_session");
        assertThat(olderSession).isNotNull();
        assertThat(currentSession).isNotNull();

        // Unauthenticated /api/users/password rejected
        mockMvc.perform(put("/api/users/password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "currentPassword", "UpdatedPass2026!",
                    "newPassword", "FinalPass2026!"
                ))))
            .andExpect(status().isUnauthorized());

        // Wrong currentPassword rejected with 400 and field error
        mockMvc.perform(put("/api/users/password")
                .cookie(currentSession)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "currentPassword", "WrongPass!",
                    "newPassword", "FinalPass2026!"
                ))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.currentPassword").isNotEmpty());

        // Authenticated reset succeeds, keeps current session active, and revokes older session
        mockMvc.perform(put("/api/users/password")
                .cookie(currentSession)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "currentPassword", "UpdatedPass2026!",
                    "newPassword", "FinalPass2026!"
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ok").value(true));

        mockMvc.perform(get("/api/auth/me").cookie(currentSession))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/me").cookie(olderSession))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", "maya.reset@example.com",
                    "password", "FinalPass2026!"
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.email").value("maya.reset@example.com"));
    }
}
