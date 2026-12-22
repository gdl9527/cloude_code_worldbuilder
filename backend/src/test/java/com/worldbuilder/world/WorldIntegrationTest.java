package com.worldbuilder.world;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.worldbuilder.IntegrationTestBase;

class WorldIntegrationTest extends IntegrationTestBase {

    @Test
    void creatingWorldRequiresLogin() throws Exception {
        mockMvc.perform(post("/api/worlds")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("name", "世界"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createAndGetWorld() throws Exception {
        var session = login("a@example.com");
        long id = createWorld(session, "艾泽拉斯");

        mockMvc.perform(get("/api/worlds/{id}", id).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("艾泽拉斯"))
                .andExpect(jsonPath("$.description").value("描述"));
    }

    @Test
    void listShowsOnlyOwnWorlds() throws Exception {
        var alice = login("alice@example.com");
        var bob = login("bob@example.com");

        createWorld(alice, "爱丽丝的世界");
        createWorld(bob, "鲍勃的世界");

        mockMvc.perform(get("/api/worlds").session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("爱丽丝的世界"));

        mockMvc.perform(get("/api/worlds").session(bob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("鲍勃的世界"));
    }

    @Test
    void otherUsersWorldIsInvisible() throws Exception {
        var alice = login("alice@example.com");
        var bob = login("bob@example.com");
        long aliceWorld = createWorld(alice, "爱丽丝的世界");

        mockMvc.perform(get("/api/worlds/{id}", aliceWorld).session(bob))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/worlds/{id}", aliceWorld).session(bob)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("name", "篡改"))))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/worlds/{id}", aliceWorld).session(bob))
                .andExpect(status().isNotFound());

        // Alice still sees her world untouched.
        mockMvc.perform(get("/api/worlds/{id}", aliceWorld).session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("爱丽丝的世界"));
    }

    @Test
    void patchUpdatesNameAndDescription() throws Exception {
        var session = login("a@example.com");
        long id = createWorld(session, "旧名字");

        mockMvc.perform(patch("/api/worlds/{id}", id).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "新名字", "description", "新描述"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("新名字"))
                .andExpect(jsonPath("$.description").value("新描述"));
    }

    @Test
    void deleteRemovesWorld() throws Exception {
        var session = login("a@example.com");
        long id = createWorld(session, "待删除");

        mockMvc.perform(delete("/api/worlds/{id}", id).session(session))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/worlds/{id}", id).session(session))
                .andExpect(status().isNotFound());
    }

    @Test
    void patchRequiresNameWhenProvided() throws Exception {
        var session = login("a@example.com");
        long id = createWorld(session, "世界");

        mockMvc.perform(patch("/api/worlds/{id}", id).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("name", ""))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void creatingWorldAutoCreatesDefaultTerrainMap() throws Exception {
        var session = login("a@example.com");
        long id = createWorld(session, "世界");

        mockMvc.perform(get("/api/worlds/{w}/board", id).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maps.length()").value(1))
                .andExpect(jsonPath("$.maps[0].name").value("默认地图"))
                .andExpect(jsonPath("$.maps[0].terrainSeed").isNumber())
                .andExpect(jsonPath("$.maps[0].terrainTags").isArray());
    }

    @Test
    void patchRejectsWhitespaceOnlyName() throws Exception {
        var session = login("a@example.com");
        long id = createWorld(session, "世界");

        mockMvc.perform(patch("/api/worlds/{id}", id).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("name", "   "))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void timestampsAreUtc() throws Exception {
        var session = login("a@example.com");
        long id = createWorld(session, "世界");

        var result = mockMvc.perform(get("/api/worlds/{id}", id).session(session))
                .andExpect(status().isOk())
                .andReturn();
        var createdAt = java.time.Instant.parse(objectMapper
                .readTree(result.getResponse().getContentAsString()).get("createdAt").asText());

        var now = java.time.Instant.now();
        org.assertj.core.api.Assertions.assertThat(createdAt).isBetween(now.minusSeconds(120), now.plusSeconds(120));
    }

    @Test
    void patchResponseCarriesFreshUpdatedAt() throws Exception {
        var session = login("a@example.com");
        long id = createWorld(session, "世界");

        var created = objectMapper.readTree(
                        mockMvc.perform(get("/api/worlds/{id}", id).session(session))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString())
                .get("createdAt").asText();

        Thread.sleep(10); // ensure the timestamp can actually advance

        var updated = objectMapper.readTree(
                        mockMvc.perform(patch("/api/worlds/{id}", id).session(session)
                                        .contentType("application/json")
                                        .content(objectMapper.writeValueAsString(Map.of("name", "新名字"))))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString())
                .get("updatedAt").asText();

        org.assertj.core.api.Assertions.assertThat(java.time.Instant.parse(updated))
                .isAfter(java.time.Instant.parse(created));
    }
}
