package com.worldbuilder.map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.worldbuilder.IntegrationTestBase;

class MapCharacterIntegrationTest extends IntegrationTestBase {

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
                        .content(objectMapper.writeValueAsString(Map.of("name", name, "summary", "摘要"))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void createMapWithDefaults() throws Exception {
        var session = login("a@example.com");
        long world = createWorld(session, "世界");

        mockMvc.perform(post("/api/worlds/{w}/maps", world).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("name", "迷雾森林"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("迷雾森林"))
                // World auto-creates a default 800px map at x=0; new maps cascade to its right.
                .andExpect(jsonPath("$.boardX").value(840.0))
                .andExpect(jsonPath("$.boardY").value(0.0))
                .andExpect(jsonPath("$.boardWidth").value(800.0))
                .andExpect(jsonPath("$.terrainSeed").isNumber())
                .andExpect(jsonPath("$.terrainTags").isArray())
                .andExpect(jsonPath("$.terrainTags.length()").value(0))
                .andExpect(jsonPath("$.imageAspect").doesNotExist());
    }

    @Test
    void createCustomMapWithSketchAndStyle() throws Exception {
        var session = login("a@example.com");
        long world = createWorld(session, "世界");
        String sketch = "{\"width\":800,\"height\":533,\"elements\":[{\"id\":\"s1\",\"type\":\"stamp\",\"terrain\":\"mountain\",\"x\":120,\"y\":80,\"scale\":1.0}]}";

        var result = mockMvc.perform(post("/api/worlds/{w}/maps", world).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "手绘大陆",
                                "mapStyle", "custom",
                                "sketchJson", sketch))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mapStyle").value("custom"))
                .andExpect(jsonPath("$.sketchJson").value(sketch))
                .andExpect(jsonPath("$.imageId").isEmpty())
                .andReturn();
        long mapId = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();

        // 更新草图
        String sketch2 = "{\"width\":800,\"height\":533,\"elements\":[]}";
        mockMvc.perform(patch("/api/maps/{id}", mapId).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("sketchJson", sketch2))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sketchJson").value(sketch2));
    }

    @Test
    void customMapCanAttachAndClearImage() throws Exception {
        var session = login("a@example.com");
        long world = createWorld(session, "世界");

        var image = new java.awt.image.BufferedImage(4, 3, java.awt.image.BufferedImage.TYPE_INT_RGB);
        var out = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(image, "png", out);
        var file = new org.springframework.mock.web.MockMultipartFile("file", "sketch.png", "image/png", out.toByteArray());
        var uploadResult = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .multipart("/api/uploads").file(file).session(session))
                .andExpect(status().isCreated())
                .andReturn();
        long uploadId = objectMapper.readTree(uploadResult.getResponse().getContentAsString()).get("id").asLong();

        var createResult = mockMvc.perform(post("/api/worlds/{w}/maps", world).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "带图地图", "mapStyle", "custom", "imageId", uploadId))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imageId").value(uploadId))
                .andExpect(jsonPath("$.imageAspect").value(0.75))
                .andReturn();
        long mapId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(patch("/api/maps/{id}", mapId).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("clearImage", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageId").isEmpty())
                .andExpect(jsonPath("$.imageAspect").isEmpty());
    }

    @Test
    void newMapsDoNotStackOnTopOfEachOther() throws Exception {
        var session = login("a@example.com");
        long world = createWorld(session, "世界");

        var first = mockMvc.perform(post("/api/worlds/{w}/maps", world).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("name", "地图一"))))
                .andExpect(status().isCreated())
                .andReturn();
        double firstX = objectMapper.readTree(first.getResponse().getContentAsString())
                .get("boardX").asDouble();

        var second = mockMvc.perform(post("/api/worlds/{w}/maps", world).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("name", "地图二"))))
                .andExpect(status().isCreated())
                .andReturn();
        double secondX = objectMapper.readTree(second.getResponse().getContentAsString())
                .get("boardX").asDouble();

        org.assertj.core.api.Assertions.assertThat(secondX).isGreaterThan(firstX + 800);
    }

    @Test
    void mapTerrainSeedAndTagsAreStoredAndUpdatable() throws Exception {
        var session = login("a@example.com");
        long world = createWorld(session, "世界");

        var result = mockMvc.perform(post("/api/worlds/{w}/maps", world).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "恶地", "terrainSeed", 12345,
                                "terrainTags", java.util.List.of("多山", "干旱")))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.terrainSeed").value(12345))
                .andExpect(jsonPath("$.terrainTags[0]").value("多山"))
                .andExpect(jsonPath("$.terrainTags[1]").value("干旱"))
                .andReturn();
        long mapId = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(patch("/api/maps/{id}", mapId).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("terrainSeed", 999))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.terrainSeed").value(999));

        mockMvc.perform(patch("/api/maps/{id}", mapId).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "terrainTags", java.util.List.of("多水")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.terrainTags.length()").value(1))
                .andExpect(jsonPath("$.terrainTags[0]").value("多水"));
    }

    @Test
    void mapOperationsAreScopedToOwner() throws Exception {
        var alice = login("alice@example.com");
        var bob = login("bob@example.com");
        long aliceWorld = createWorld(alice, "爱丽丝的世界");
        long map = createMap(alice, aliceWorld, "迷雾森林");

        mockMvc.perform(post("/api/worlds/{w}/maps", aliceWorld).session(bob)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("name", "入侵"))))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/maps/{id}", map).session(bob)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("name", "篡改"))))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/maps/{id}", map).session(bob))
                .andExpect(status().isNotFound());
    }

    @Test
    void patchMapUpdatesBoardPosition() throws Exception {
        var session = login("a@example.com");
        long world = createWorld(session, "世界");
        long map = createMap(session, world, "迷雾森林");

        mockMvc.perform(patch("/api/maps/{id}", map).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "boardX", 120.5, "boardY", -40.0, "boardWidth", 600.0))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.boardX").value(120.5))
                .andExpect(jsonPath("$.boardY").value(-40.0))
                .andExpect(jsonPath("$.boardWidth").value(600.0));
    }

    @Test
    void createAndGetCharacter() throws Exception {
        var session = login("a@example.com");
        long world = createWorld(session, "世界");
        long character = createCharacter(session, world, "艾伦");

        mockMvc.perform(get("/api/characters/{id}", character).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("艾伦"))
                .andExpect(jsonPath("$.summary").value("摘要"))
                .andExpect(jsonPath("$.placement").isEmpty());
    }

    @Test
    void characterOperationsAreScopedToOwner() throws Exception {
        var alice = login("alice@example.com");
        var bob = login("bob@example.com");
        long world = createWorld(alice, "爱丽丝的世界");
        long character = createCharacter(alice, world, "艾伦");

        mockMvc.perform(get("/api/characters/{id}", character).session(bob))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/characters/{id}", character).session(bob))
                .andExpect(status().isNotFound());
    }

    @Test
    void placeCharacterAndMoveBetweenMaps() throws Exception {
        var session = login("a@example.com");
        long world = createWorld(session, "世界");
        long mapA = createMap(session, world, "地图A");
        long mapB = createMap(session, world, "地图B");
        long character = createCharacter(session, world, "艾伦");

        mockMvc.perform(put("/api/worlds/{w}/characters/{c}/placement", world, character).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("mapId", mapA, "x", 0.5, "y", 0.25))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mapId").value(mapA))
                .andExpect(jsonPath("$.x").value(0.5))
                .andExpect(jsonPath("$.y").value(0.25));

        // Moving to another map updates the single placement.
        mockMvc.perform(put("/api/worlds/{w}/characters/{c}/placement", world, character).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("mapId", mapB, "x", 0.1, "y", 0.9))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mapId").value(mapB));

        mockMvc.perform(get("/api/characters/{id}", character).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.placement.mapId").value(mapB))
                .andExpect(jsonPath("$.placement.x").value(0.1))
                .andExpect(jsonPath("$.placement.y").value(0.9));
    }

    @Test
    void placementRejectsOutOfRangeCoordinates() throws Exception {
        var session = login("a@example.com");
        long world = createWorld(session, "世界");
        long map = createMap(session, world, "地图A");
        long character = createCharacter(session, world, "艾伦");

        mockMvc.perform(put("/api/worlds/{w}/characters/{c}/placement", world, character).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("mapId", map, "x", 1.5, "y", 0.5))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void placementRejectsForeignMapAndCharacter() throws Exception {
        var alice = login("alice@example.com");
        var bob = login("bob@example.com");
        long aliceWorld = createWorld(alice, "爱丽丝的世界");
        long bobWorld = createWorld(bob, "鲍勃的世界");
        long aliceMap = createMap(alice, aliceWorld, "地图A");
        long bobCharacter = createCharacter(bob, bobWorld, "鲍勃");

        mockMvc.perform(put("/api/worlds/{w}/characters/{c}/placement", aliceWorld, bobCharacter).session(alice)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("mapId", aliceMap, "x", 0.5, "y", 0.5))))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletePlacementIsIdempotent() throws Exception {
        var session = login("a@example.com");
        long world = createWorld(session, "世界");
        long character = createCharacter(session, world, "艾伦");

        mockMvc.perform(delete("/api/worlds/{w}/characters/{c}/placement", world, character).session(session))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/worlds/{w}/characters/{c}/placement", world, character).session(session))
                .andExpect(status().isNoContent());
    }
}
