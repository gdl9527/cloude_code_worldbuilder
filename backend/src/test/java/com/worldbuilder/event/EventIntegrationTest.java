package com.worldbuilder.event;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.worldbuilder.IntegrationTestBase;

class EventIntegrationTest extends IntegrationTestBase {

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

    private long createEvent(MockHttpSession session, long worldId, String title, String order,
                             Long mapId, List<Long> characterIds) throws Exception {
        Map<String, Object> body = new java.util.HashMap<>(Map.of(
                "title", title, "timeLabel", "第三纪元", "timeOrder", order));
        if (mapId != null) {
            body.put("mapId", mapId);
        }
        if (characterIds != null) {
            body.put("participants", characterIds.stream()
                    .map(id -> Map.of("characterId", id, "roleNote", "主角"))
                    .toList());
        }
        var result = mockMvc.perform(post("/api/worlds/{w}/events", worldId).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void createEventWithParticipantsExpandsTheirNames() throws Exception {
        var session = login("a@example.com");
        long world = createWorld(session, "世界");
        long map = createMap(session, world, "迷雾森林");
        long allen = createCharacter(session, world, "艾伦");

        mockMvc.perform(post("/api/worlds/{w}/events", world).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "迷雾之战", "timeLabel", "第三纪元 102 年春", "timeOrder", "5",
                                "mapId", map, "locationText", "迷雾森林北门",
                                "participants", List.of(Map.of("characterId", allen, "roleNote", "主角"))))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("迷雾之战"))
                .andExpect(jsonPath("$.timeLabel").value("第三纪元 102 年春"))
                .andExpect(jsonPath("$.timeOrder").value("5"))
                .andExpect(jsonPath("$.participants[0].characterId").value(allen))
                .andExpect(jsonPath("$.participants[0].name").value("艾伦"))
                .andExpect(jsonPath("$.participants[0].roleNote").value("主角"));
    }

    @Test
    void createEventRejectsForeignParticipant() throws Exception {
        var alice = login("alice@example.com");
        var bob = login("bob@example.com");
        long aliceWorld = createWorld(alice, "爱丽丝的世界");
        long bobWorld = createWorld(bob, "鲍勃的世界");
        long bobCharacter = createCharacter(bob, bobWorld, "鲍勃");

        mockMvc.perform(post("/api/worlds/{w}/events", aliceWorld).session(alice)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "事件", "timeLabel", "某时", "timeOrder", "1",
                                "participants", List.of(Map.of("characterId", bobCharacter))))))
                .andExpect(status().isNotFound());
    }

    @Test
    void patchEventReplacesParticipants() throws Exception {
        var session = login("a@example.com");
        long world = createWorld(session, "世界");
        long allen = createCharacter(session, world, "艾伦");
        long bob = createCharacter(session, world, "鲍勃");
        long event = createEvent(session, world, "旧事件", "1", null, List.of(allen));

        mockMvc.perform(patch("/api/events/{id}", event).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "participants", List.of(Map.of("characterId", bob, "roleNote", "见证人"))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participants.length()").value(1))
                .andExpect(jsonPath("$.participants[0].characterId").value(bob))
                .andExpect(jsonPath("$.participants[0].roleNote").value("见证人"));
    }

    @Test
    void timelineIsSortedByTimeOrderThenId() throws Exception {
        var session = login("a@example.com");
        long world = createWorld(session, "世界");
        createEvent(session, world, "事件5", "5", null, null);
        createEvent(session, world, "事件2", "2", null, null);
        createEvent(session, world, "事件10", "10", null, null);

        mockMvc.perform(get("/api/worlds/{w}/timeline", world).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].title").value("事件2"))
                .andExpect(jsonPath("$[1].title").value("事件5"))
                .andExpect(jsonPath("$[2].title").value("事件10"));
    }

    @Test
    void timelineFiltersByCharacterAndMap() throws Exception {
        var session = login("a@example.com");
        long world = createWorld(session, "世界");
        long mapA = createMap(session, world, "地图A");
        long mapB = createMap(session, world, "地图B");
        long allen = createCharacter(session, world, "艾伦");
        long bob = createCharacter(session, world, "鲍勃");

        createEvent(session, world, "艾伦在地图A", "1", mapA, List.of(allen));
        createEvent(session, world, "鲍勃在地图A", "2", mapA, List.of(bob));
        createEvent(session, world, "艾伦在地图B", "3", mapB, List.of(allen));
        createEvent(session, world, "无参与者的自然事件", "4", mapA, null);

        mockMvc.perform(get("/api/worlds/{w}/timeline", world).session(session)
                        .param("characterId", String.valueOf(allen)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("艾伦在地图A"))
                .andExpect(jsonPath("$[1].title").value("艾伦在地图B"));

        mockMvc.perform(get("/api/worlds/{w}/timeline", world).session(session)
                        .param("mapId", String.valueOf(mapA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[2].title").value("无参与者的自然事件"));

        mockMvc.perform(get("/api/worlds/{w}/timeline", world).session(session)
                        .param("mapId", String.valueOf(mapA))
                        .param("characterId", String.valueOf(allen)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("艾伦在地图A"))
                .andExpect(jsonPath("$[0].mapName").value("地图A"))
                .andExpect(jsonPath("$[0].participants[0].name").value("艾伦"));
    }

    @Test
    void nextTimeOrderDefaultsToOneAndFollowsMax() throws Exception {
        var session = login("a@example.com");
        long world = createWorld(session, "世界");

        mockMvc.perform(get("/api/worlds/{w}/events/next-time-order", world).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timeOrder").value("1"));

        createEvent(session, world, "事件", "7.5", null, null);

        mockMvc.perform(get("/api/worlds/{w}/events/next-time-order", world).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timeOrder").value("8.5"));
    }

    @Test
    void deletingMapKeepsEventButClearsItsMap() throws Exception {
        var session = login("a@example.com");
        long world = createWorld(session, "世界");
        long map = createMap(session, world, "地图A");
        long event = createEvent(session, world, "事件", "1", map, null);

        mockMvc.perform(delete("/api/maps/{id}", map).session(session))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/events/{id}", event).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("事件"))
                .andExpect(jsonPath("$.mapId").isEmpty());
    }

    @Test
    void eventCanHaveACoverImageAndClearIt() throws Exception {
        var session = login("a@example.com");
        long world = createWorld(session, "世界");

        var image = new java.awt.image.BufferedImage(2, 2, java.awt.image.BufferedImage.TYPE_INT_RGB);
        var out = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(image, "png", out);
        var file = new org.springframework.mock.web.MockMultipartFile("file", "cover.png", "image/png", out.toByteArray());
        var uploadResult = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .multipart("/api/uploads").file(file).session(session))
                .andExpect(status().isCreated())
                .andReturn();
        long coverId = objectMapper.readTree(uploadResult.getResponse().getContentAsString()).get("id").asLong();

        var createResult = mockMvc.perform(post("/api/worlds/{w}/events", world).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "带封面的事件", "timeLabel", "某时", "timeOrder", "1",
                                "coverId", coverId))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.coverId").value(coverId))
                .andReturn();
        long eventId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/events/{id}", eventId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coverId").value(coverId));

        mockMvc.perform(patch("/api/events/{id}", eventId).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("clearCover", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coverId").isEmpty());
    }

    @Test
    void eventRejectsForeignCoverImage() throws Exception {
        var alice = login("alice@example.com");
        var bob = login("bob@example.com");
        long aliceWorld = createWorld(alice, "爱丽丝的世界");

        var image = new java.awt.image.BufferedImage(2, 2, java.awt.image.BufferedImage.TYPE_INT_RGB);
        var out = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(image, "png", out);
        var file = new org.springframework.mock.web.MockMultipartFile("file", "cover.png", "image/png", out.toByteArray());
        var uploadResult = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .multipart("/api/uploads").file(file).session(bob))
                .andExpect(status().isCreated())
                .andReturn();
        long bobCover = objectMapper.readTree(uploadResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/worlds/{w}/events", aliceWorld).session(alice)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "偷图事件", "timeLabel", "某时", "timeOrder", "1",
                                "coverId", bobCover))))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletingCharacterRemovesItFromEvents() throws Exception {
        var session = login("a@example.com");
        long world = createWorld(session, "世界");
        long allen = createCharacter(session, world, "艾伦");
        long event = createEvent(session, world, "事件", "1", null, List.of(allen));

        mockMvc.perform(delete("/api/characters/{id}", allen).session(session))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/events/{id}", event).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participants.length()").value(0));
    }
}
