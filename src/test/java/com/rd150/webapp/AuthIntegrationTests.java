package com.rd150.webapp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class AuthIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void staticUiUsesStrictlyMonochromePalette() throws IOException {
        Pattern hexPattern = Pattern.compile("#([0-9a-fA-F]{3}|[0-9a-fA-F]{6})\\b");
        Pattern rgbPattern = Pattern.compile("rgba?\\(\\s*(\\d+)\\s*,\\s*(\\d+)\\s*,\\s*(\\d+)");
        Pattern hslPattern = Pattern.compile("hsla?\\(", Pattern.CASE_INSENSITIVE);

        List<String> files = List.of(
            "src/main/resources/static/styles.css",
            "src/main/resources/static/index.html",
            "src/main/resources/static/favicon.svg",
            "src/main/resources/static/chat-doodles.svg"
        );

        String stylesCss = Files.readString(Path.of("src/main/resources/static/styles.css"));
        assertThat(stylesCss).contains("--btn-bg: #b1c8de;");
        assertThat(stylesCss).contains("--danger-bg: #eba7a2;");
        assertThat(stylesCss).contains("--danger-ink: #ed1607;");
        assertThat(stylesCss).contains("--status-online: #16a34a;");
        assertThat(stylesCss).contains("--status-away: #eab308;");

        for (String relPath : files) {
            String content = Files.readString(Path.of(relPath));

            Matcher hexMatcher = hexPattern.matcher(content);
            while (hexMatcher.find()) {
                String hex = hexMatcher.group(1).toLowerCase();
                if (("0ea5e9".equals(hex)
                        || "b1c8de".equals(hex)
                        || "eba7a2".equals(hex)
                        || "ed1607".equals(hex)
                        || "16a34a".equals(hex)
                        || "eab308".equals(hex))
                    && "src/main/resources/static/styles.css".equals(relPath)) {
                    // Explicit sky-blue read receipt (#0ea5e9), button color (#b1c8de),
                    // password save button (#eba7a2/#ed1607), and MS Teams status colors (#16a34a/#eab308).
                    continue;
                }
                if (hex.length() == 3) {
                    assertThat(hex.charAt(0)).as("hex #%s in %s", hex, relPath).isEqualTo(hex.charAt(1));
                    assertThat(hex.charAt(1)).as("hex #%s in %s", hex, relPath).isEqualTo(hex.charAt(2));
                } else {
                    String r = hex.substring(0, 2);
                    String g = hex.substring(2, 4);
                    String b = hex.substring(4, 6);
                    assertThat(r).as("hex #%s in %s", hex, relPath).isEqualTo(g);
                    assertThat(g).as("hex #%s in %s", hex, relPath).isEqualTo(b);
                }
            }

            Matcher rgbMatcher = rgbPattern.matcher(content);
            while (rgbMatcher.find()) {
                String r = rgbMatcher.group(1);
                String g = rgbMatcher.group(2);
                String b = rgbMatcher.group(3);
                assertThat(r).as("rgb(%s,%s,%s) in %s", r, g, b, relPath).isEqualTo(g);
                assertThat(g).as("rgb(%s,%s,%s) in %s", r, g, b, relPath).isEqualTo(b);
            }

            assertThat(hslPattern.matcher(content).find())
                .as("No hsl() colors allowed in %s", relPath)
                .isFalse();
        }
    }

    @Test
    void landingPageServesHtmlWithSecurityHeaders() throws Exception {
        mockMvc.perform(get("/"))
            .andExpect(status().isOk())
            .andExpect(forwardedUrl("index.html"));

        MvcResult indexResult = mockMvc.perform(get("/index.html"))
            .andExpect(status().isOk())
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(header().string("X-Frame-Options", "DENY"))
            .andExpect(header().exists("Content-Security-Policy"))
            .andReturn();

        assertThat(indexResult.getResponse().getContentAsString()).contains("Create your account");
        assertThat(indexResult.getResponse().getContentAsString()).contains("TON618");
        assertThat(indexResult.getResponse().getContentAsString()).contains("shape-rendering=\"crispEdges\"");
        assertThat(indexResult.getResponse().getContentAsString()).contains("MD KASHF AHMAR");
        assertThat(indexResult.getResponse().getContentAsString()).contains("chat-typing-bar");
        assertThat(indexResult.getResponse().getContentAsString()).doesNotContain("MONO —");
        assertThat(indexResult.getResponse().getContentAsString()).doesNotContain("sound-toggle-btn");
        assertThat(indexResult.getResponse().getContentAsString())
            .doesNotContain("Monochrome Minimalist Interface");

        mockMvc.perform(get("/styles.css"))
            .andExpect(status().isOk());

        MvcResult faviconResult = mockMvc.perform(get("/favicon.svg"))
            .andExpect(status().isOk())
            .andReturn();
        assertThat(faviconResult.getResponse().getContentAsString())
            .contains("shape-rendering=\"crispEdges\"")
            .contains("#000000");

        MvcResult doodlesResult = mockMvc.perform(get("/chat-doodles.svg"))
            .andExpect(status().isOk())
            .andReturn();
        assertThat(doodlesResult.getResponse().getContentAsString())
            .contains("<polygon")
            .contains("opacity=");

        MvcResult appJsResult = mockMvc.perform(get("/app.js"))
            .andExpect(status().isOk())
            .andReturn();
        String appJs = appJsResult.getResponse().getContentAsString();
        assertThat(appJs)
            .contains("async function loadMessages")
            .contains("async function loadGroupMessages")
            .contains("handleRenameGroupSubmit")
            .contains("/demote")
            .contains("configureAmbientAudioSession")
            .contains("handleChatComposerInput")
            .contains("friendChatCache")
            .contains("AbortController")
            .contains("/api/users/presence");
    }

    @Test
    void fullAuthLifecycleRegisterMeDuplicateLogoutAndDirectLogin() throws Exception {
        // Unauthenticated /me fails with 401
        mockMvc.perform(get("/api/auth/me"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.user").isEmpty());

        // Validation errors return structured field map
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "firstName": "   ",
                      "lastName": "Lovelace",
                      "email": "not-an-email",
                      "password": "short"
                    }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.firstName").value("First name is required."))
            .andExpect(jsonPath("$.errors.email").value("Enter a valid email address."))
            .andExpect(jsonPath("$.errors.password").isNotEmpty());

        // Register new user
        MvcResult registerResult = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "firstName": "  Ada  ",
                      "lastName": "  Lovelace ",
                      "email": "  Ada@Example.COM ",
                      "password": "AnalyticalEngine1843"
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.user.firstName").value("Ada"))
            .andExpect(jsonPath("$.user.lastName").value("Lovelace"))
            .andExpect(jsonPath("$.user.fullName").value("Ada Lovelace"))
            .andExpect(jsonPath("$.user.email").value("ada@example.com"))
            .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
            .andReturn();

        Cookie regCookie = registerResult.getResponse().getCookie("rd_session");
        assertThat(regCookie).isNotNull();
        assertThat(regCookie.isHttpOnly()).isTrue();

        // Active session cookie resolves /me
        mockMvc.perform(get("/api/auth/me").cookie(regCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.fullName").value("Ada Lovelace"));

        // Duplicate email registration returns 409 Conflict
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "firstName": "Ada",
                      "lastName": "Lovelace",
                      "email": "ADA@example.com",
                      "password": "AnalyticalEngine1843"
                    }
                    """))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.errors.email").isNotEmpty());

        // Logout clears cookie and revokes session server-side
        MvcResult logoutResult = mockMvc.perform(post("/api/auth/logout").cookie(regCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ok").value(true))
            .andReturn();

        Cookie clearedCookie = logoutResult.getResponse().getCookie("rd_session");
        assertThat(clearedCookie).isNotNull();
        assertThat(clearedCookie.getMaxAge()).isZero();

        mockMvc.perform(get("/api/auth/me").cookie(regCookie))
            .andExpect(status().isUnauthorized());

        // Wrong password returns 401
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "email": "ada@example.com",
                      "password": "WrongPassword"
                    }
                    """))
            .andExpect(status().isUnauthorized());

        // Direct login succeeds and issues fresh session cookie
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "email": "ADA@example.com",
                      "password": "AnalyticalEngine1843"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.fullName").value("Ada Lovelace"))
            .andReturn();

        Cookie loginCookie = loginResult.getResponse().getCookie("rd_session");
        assertThat(loginCookie).isNotNull();

        mockMvc.perform(get("/api/auth/me").cookie(loginCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.fullName").value("Ada Lovelace"));
    }
}
