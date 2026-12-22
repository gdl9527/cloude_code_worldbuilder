package com.worldbuilder.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.worldbuilder.IntegrationTestBase;

class AuthIntegrationTest extends IntegrationTestBase {

    private Map<String, String> registerBody(String email) {
        return Map.of("email", email, "password", "secret123", "displayName", "测试用户");
    }

    @Test
    void registerCreatesAccountAndReturnsUser() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(registerBody("a@example.com"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("a@example.com"))
                .andExpect(jsonPath("$.displayName").value("测试用户"))
                .andExpect(jsonPath("$.id").isNumber());
    }

    @Test
    void registerLogsTheUserIn() throws Exception {
        var result = mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(registerBody("a@example.com"))))
                .andExpect(status().isCreated())
                .andReturn();

        var session = (MockHttpSession) result.getRequest().getSession(false);
        org.assertj.core.api.Assertions.assertThat(session).isNotNull();

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("a@example.com"));
    }

    @Test
    void registerRejectsDuplicateEmailWithConflict() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(registerBody("a@example.com"))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(registerBody("a@example.com"))))
                .andExpect(status().isConflict());
    }

    @Test
    void registerRejectsInvalidEmail() throws Exception {
        var body = Map.of("email", "not-an-email", "password", "secret123", "displayName", "x");
        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void loginRejectsWrongPassword() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(registerBody("a@example.com"))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/login")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(
                                Map.of("email", "a@example.com", "password", "wrong"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void meIsUnauthorizedWithoutSession() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sessionSurvivesAcrossRequestsAndLogoutInvalidatesIt() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(registerBody("a@example.com"))))
                .andExpect(status().isCreated());

        var loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(
                                Map.of("email", "a@example.com", "password", "secret123"))))
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        org.assertj.core.api.Assertions.assertThat(session).isNotNull();

        // Simulates a page refresh: the browser sends the same session cookie again.
        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("a@example.com"));

        mockMvc.perform(post("/api/auth/logout").session(session))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void csrfEndpointIsPublicAndSucceeds() throws Exception {
        mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk());
    }

    @Test
    void registerRejectsPasswordOver72Utf8Bytes() throws Exception {
        var body = Map.of("email", "a@example.com",
                "password", "密".repeat(25), // 25 chars but 75 UTF-8 bytes, over BCrypt's 72-byte limit
                "displayName", "x");
        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void loginRejectsPasswordOver72Utf8Bytes() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(registerBody("a@example.com"))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/login")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(
                                Map.of("email", "a@example.com", "password", "密".repeat(25)))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void registerRejectsEmailOver255Chars() throws Exception {
        String longEmail = "a".repeat(64) + "@" + ("b".repeat(63) + ".").repeat(3) + "com";
        var body = Map.of("email", longEmail, "password", "secret123", "displayName", "x");
        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unauthenticatedRequestPreservesOriginalErrorStatus() throws Exception {
        // Wrong-method request on a public endpoint: 405 must not be rewritten to 401
        // by the ERROR dispatch passing through the security filter chain again.
        mockMvc.perform(get("/api/auth/login"))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void unauthenticatedResponsesDoNotCreateSessions() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(result -> {
                    String setCookie = result.getResponse().getHeader("Set-Cookie");
                    org.assertj.core.api.Assertions
                            .assertThat(setCookie == null || !setCookie.contains("JSESSIONID"))
                            .as("匿名 401 响应不应创建会话（Set-Cookie=%s）", setCookie)
                            .isTrue();
                });
    }
}
