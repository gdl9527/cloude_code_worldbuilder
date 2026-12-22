package com.worldbuilder;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Map;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.ObjectMapper;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base class for integration tests against the local MySQL test schema.
 * Truncates all tables before each test so tests stay independent.
 */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class IntegrationTestBase {

    private static final List<String> TABLES = List.of(
            "event_participants", "placements", "events", "characters",
            "maps", "uploads", "worlds", "users");

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanDatabase() {
        String database = jdbcTemplate.queryForObject("SELECT DATABASE()", String.class);
        Assertions.assertThat(database)
                .as("集成测试必须连接以 _test 结尾的数据库，当前是 " + database)
                .endsWith("_test");

        jdbcTemplate.execute((ConnectionCallback<Void>) connection -> {
            try {
                try (Statement statement = connection.createStatement()) {
                    statement.execute("SET FOREIGN_KEY_CHECKS=0");
                    for (String table : TABLES) {
                        statement.execute("TRUNCATE TABLE " + table);
                    }
                }
            } finally {
                // Always restore on the same connection, even if a TRUNCATE failed.
                try (Statement statement = connection.createStatement()) {
                    statement.execute("SET FOREIGN_KEY_CHECKS=1");
                }
            }
            return null;
        });
    }

    /** Registers and logs in a user; returns the authenticated session. */
    protected MockHttpSession login(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email, "password", "secret123", "displayName", "用户"))))
                .andExpect(status().isCreated());

        var result = mockMvc.perform(post("/api/auth/login")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email, "password", "secret123"))))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    /** Creates a world owned by the given session's user and returns its id. */
    protected long createWorld(MockHttpSession session, String name) throws Exception {
        var result = mockMvc.perform(post("/api/worlds").session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", name, "description", "描述"))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("id").asLong();
    }
}
