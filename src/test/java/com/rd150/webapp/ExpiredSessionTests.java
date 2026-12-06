package com.rd150.webapp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
    "app.auth.session-ttl=-1s",
    "spring.datasource.url=jdbc:h2:mem:expiredtestdb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1"
})
class ExpiredSessionTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void expiredSessionTokensAreRejected() throws Exception {
        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "firstName": "Grace",
                      "lastName": "Hopper",
                      "email": "grace@example.com",
                      "password": "Compiler1952!"
                    }
                    """))
            .andExpect(status().isCreated())
            .andReturn();

        Cookie sessionCookie = regResult.getResponse().getCookie("rd_session");
        assertThat(sessionCookie).isNotNull();

        mockMvc.perform(get("/api/auth/me").cookie(sessionCookie))
            .andExpect(status().isUnauthorized());
    }
}
