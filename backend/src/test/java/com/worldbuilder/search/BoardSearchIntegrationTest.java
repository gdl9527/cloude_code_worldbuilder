package com.worldbuilder.search;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.worldbuilder.IntegrationTestBase;

class BoardSearchIntegrationTest extends IntegrationTestBase {

    private long createMap(MockHttpSession session, long worldId, String name) throws Exception {
        var result = mockMvc.perform(post("/api/worlds/{w}/maps", worldId).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("name", name))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private long createCharacter(MockHttpSession session, long worldId, String name) throws Exception {
        var result = mockMvc.perform(post("/api/worlds/{w}/characters", worldId).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("name", name))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void boardReturnsWorldMapsAndCharactersWithPlacements() throws Exception {
        var session = login("a@example.com");
        long world = createWorld(session, "世界");
        // World creation auto-creates one default terrain map.
        long mapA = createMap(session, world, "地图A");
        long placed = createCharacter(session, world, "艾伦");
        createCharacter(session, world, "未放置的鲍勃");

        mockMvc.perform(put("/api/worlds/{w}/characters/{c}/placement", world, placed).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("mapId", mapA, "x", 0.4, "y", 0.6))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/worlds/{w}/board", world).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.world.name").value("世界"))
                .andExpect(jsonPath("$.maps.length()").value(2)) // 默认地图 + 地图A
                .andExpect(jsonPath("$.maps[0].name").value("默认地图"))
                .andExpect(jsonPath("$.maps[0].terrainSeed").isNumber())
                .andExpect(jsonPath("$.characters.length()").value(2))
                .andExpect(jsonPath("$.characters[0].placement.mapId").value(mapA))
                .andExpect(jsonPath("$.characters[0].placement.x").value(0.4))
                .andExpect(jsonPath("$.characters[1].placement").isEmpty());
    }

    @Test
    void boardIsScopedToOwner() throws Exception {
        var alice = login("alice@example.com");
        var bob = login("bob@example.com");
        long aliceWorld = createWorld(alice, "爱丽丝的世界");

        mockMvc.perform(get("/api/worlds/{w}/board", aliceWorld).session(bob))
                .andExpect(status().isNotFound());
    }

    @Test
    void searchGroupsResultsByType() throws Exception {
        var session = login("a@example.com");
        long world = createWorld(session, "世界");
        createMap(session, world, "迷雾森林");
        createCharacter(session, world, "艾伦");
        mockMvc.perform(post("/api/worlds/{w}/events", world).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "迷雾之战", "timeLabel", "某时", "timeOrder", "1"))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/worlds/{w}/search", world).session(session).param("q", "迷雾"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maps.length()").value(1))
                .andExpect(jsonPath("$.maps[0].name").value("迷雾森林"))
                .andExpect(jsonPath("$.characters.length()").value(0))
                .andExpect(jsonPath("$.events.length()").value(1))
                .andExpect(jsonPath("$.events[0].title").value("迷雾之战"));

        mockMvc.perform(get("/api/worlds/{w}/search", world).session(session).param("q", "艾伦"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.characters.length()").value(1))
                .andExpect(jsonPath("$.maps.length()").value(0));
    }

    @Test
    void searchTreatsWildcardCharactersLiterally() throws Exception {
        var session = login("a@example.com");
        long world = createWorld(session, "世界");
        createCharacter(session, world, "100%纯血");
        createCharacter(session, world, "苹果");

        // Searching for "%" must only match the literal percent sign, not everything.
        mockMvc.perform(get("/api/worlds/{w}/search", world).session(session).param("q", "%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.characters.length()").value(1))
                .andExpect(jsonPath("$.characters[0].name").value("100%纯血"));
    }
}
