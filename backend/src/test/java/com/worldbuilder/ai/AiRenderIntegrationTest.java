package com.worldbuilder.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;

import com.worldbuilder.IntegrationTestBase;

class AiRenderIntegrationTest extends IntegrationTestBase {

    private long createCustomMapWithSketchImage(MockHttpSession session, long worldId, String name) throws Exception {
        // Decoy upload first so the sketch upload id differs from the user id
        // (guards against id/userId argument swaps in the render service).
        mockMvc.perform(multipart("/api/uploads")
                        .file(new MockMultipartFile("file", "decoy.png", "image/png",
                                ScriptedTestGateway.png(1, 1))).session(session))
                .andExpect(status().isCreated());

        byte[] sketchBytes = ScriptedTestGateway.png(4, 3);
        var uploadResult = mockMvc.perform(multipart("/api/uploads")
                        .file(new MockMultipartFile("file", "sketch.png", "image/png", sketchBytes)).session(session))
                .andExpect(status().isCreated())
                .andReturn();
        long uploadId = objectMapper.readTree(uploadResult.getResponse().getContentAsString()).get("id").asLong();

        var mapResult = mockMvc.perform(post("/api/worlds/{w}/maps", worldId).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", name, "mapStyle", "custom", "imageId", uploadId))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(mapResult.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void renderMapPassesSketchToEditModelAndStoresResult() throws Exception {
        var session = login("render@example.com");
        long world = createWorld(session, "世界");
        long mapId = createCustomMapWithSketchImage(session, world, "手绘大陆");

        SCRIPTED_GATEWAY.imageBytes = ScriptedTestGateway.png(8, 6);

        var result = mockMvc.perform(post("/api/ai/render-map").session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "mapId", mapId, "prompt", "写实风格奇幻地图"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.width").value(8))
                .andExpect(jsonPath("$.height").value(6))
                .andReturn();
        long renderUploadId = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
        assertThat(renderUploadId).isPositive();

        assertThat(SCRIPTED_GATEWAY.lastEditApiKey).isEqualTo("test-key");
        assertThat(SCRIPTED_GATEWAY.lastEditModel).isEqualTo("qwen-image-3.0");
        assertThat(SCRIPTED_GATEWAY.lastEditReference).isEqualTo(ScriptedTestGateway.png(4, 3));
    }

    @Test
    void renderMapRequiresSketchImage() throws Exception {
        var session = login("nosketch@example.com");
        long world = createWorld(session, "世界");

        var mapResult = mockMvc.perform(post("/api/worlds/{w}/maps", world).session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "无草图", "mapStyle", "custom"))))
                .andExpect(status().isCreated())
                .andReturn();
        long mapId = objectMapper.readTree(mapResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/ai/render-map").session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("mapId", mapId))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void renderMapIsScopedToOwner() throws Exception {
        var alice = login("alice@example.com");
        var bob = login("bob@example.com");
        long aliceWorld = createWorld(alice, "爱丽丝的世界");
        long mapId = createCustomMapWithSketchImage(alice, aliceWorld, "手绘大陆");

        mockMvc.perform(post("/api/ai/render-map").session(bob)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("mapId", mapId))))
                .andExpect(status().isNotFound());
    }

    @Test
    void renderMapMapsProviderErrorsToBadGateway() throws Exception {
        var session = login("providererr@example.com");
        long world = createWorld(session, "世界");
        long mapId = createCustomMapWithSketchImage(session, world, "手绘大陆");

        SCRIPTED_GATEWAY.failure = new AiProviderException("AI 渲染失败（401）：Unauthorized");

        mockMvc.perform(post("/api/ai/render-map").session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("mapId", mapId))))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.detail").value("AI 渲染失败（401）：Unauthorized"));
    }
}
