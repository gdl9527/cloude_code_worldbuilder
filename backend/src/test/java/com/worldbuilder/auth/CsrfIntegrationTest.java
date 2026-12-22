package com.worldbuilder.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import com.worldbuilder.IntegrationTestBase;

import jakarta.servlet.http.Cookie;

/**
 * Round-trip tests for the production CSRF configuration (cookie + plain header value),
 * mirroring how an SPA actually behaves.
 */
@SpringBootTest(properties = "app.security.csrf-enabled=true")
class CsrfIntegrationTest extends IntegrationTestBase {

    private String fetchTokenCookie() throws Exception {
        var result = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        String setCookie = result.getResponse().getHeader("Set-Cookie");
        assertThat(setCookie).as("GET /api/auth/csrf must issue the XSRF-TOKEN cookie").contains("XSRF-TOKEN=");
        return setCookie.split(";")[0].substring("XSRF-TOKEN=".length());
    }

    @Test
    void csrfEndpointIssuesTokenCookie() throws Exception {
        fetchTokenCookie();
    }

    @Test
    void writeWithRawCookieValueInHeaderSucceeds() throws Exception {
        String token = fetchTokenCookie();

        mockMvc.perform(post("/api/auth/register")
                        .cookie(new Cookie("XSRF-TOKEN", token))
                        .header("X-XSRF-TOKEN", token)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "a@example.com", "password", "secret123", "displayName", "用户"))))
                .andExpect(status().isCreated());
    }

    @Test
    void writeWithoutTokenIsRejected() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "a@example.com", "password", "secret123", "displayName", "用户"))))
                .andExpect(status().isForbidden());
    }
}
