package com.worldbuilder.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;

import com.worldbuilder.IntegrationTestBase;

class AiImportIntegrationTest extends IntegrationTestBase {

    private byte[] docx(String text) throws Exception {
        var out = new ByteArrayOutputStream();
        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFParagraph paragraph = doc.createParagraph();
            paragraph.createRun().setText(text);
            doc.write(out);
        }
        return out.toByteArray();
    }

    private String aiJson() {
        return """
                {
                  "world": {"name": "迷雾大陆", "description": "一个被迷雾笼罩的大陆"},
                  "maps": [{"name": "北境", "description": "寒冷", "terrainTags": ["多山", "干旱"], "imageNumber": null}],
                  "characters": [
                    {"name": "艾伦", "summary": "年轻剑士", "detailsMd": "# 艾伦\\n北境出身", "imageNumber": 1},
                    {"name": "莉亚", "summary": "女巫", "detailsMd": null, "imageNumber": null}
                  ],
                  "events": [
                    {"title": "北境之战", "timeLabel": "第三纪元 102 年", "timeOrder": 1,
                     "locationText": "北境城门", "mapName": "北境",
                     "detailsMd": "## 经过\\n大战", "participantNames": ["艾伦", "莉亚"], "imageNumber": null},
                    {"title": "重逢", "timeLabel": "第三纪元 105 年", "timeOrder": 2,
                     "locationText": null, "mapName": null, "detailsMd": null,
                     "participantNames": ["艾伦"], "imageNumber": null}
                  ]
                }
                """;
    }

    @Test
    void importTxtDocumentCreatesWorldMapsCharactersEventsAndImages() throws Exception {
        var session = login("importer@example.com");
        SCRIPTED_GATEWAY.chatResponse = aiJson();

        var doc = new MockMultipartFile("file", "setting.txt", "text/plain",
                "迷雾大陆设定文档，包含北境、艾伦、莉亚等。".getBytes(StandardCharsets.UTF_8));
        var image = new MockMultipartFile("images", "allen.png", "image/png",
                ScriptedTestGateway.png(2, 2));

        var result = mockMvc.perform(multipart("/api/import")
                        .file(doc)
                        .file(image)
                        .session(session))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.worldName").value("迷雾大陆"))
                .andExpect(jsonPath("$.maps").value(1))
                .andExpect(jsonPath("$.characters").value(2))
                .andExpect(jsonPath("$.events").value(2))
                .andReturn();
        long worldId = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("worldId").asLong();

        assertThat(SCRIPTED_GATEWAY.lastChatModel).isEqualTo("qwen3.8-max");
        assertThat(SCRIPTED_GATEWAY.lastChatApiKey).isEqualTo("test-key");

        // Board: one map with tags; characters with avatar attached to image 1.
        mockMvc.perform(get("/api/worlds/{w}/board", worldId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maps[0].name").value("北境"))
                .andExpect(jsonPath("$.maps[0].terrainTags[0]").value("多山"))
                .andExpect(jsonPath("$.characters[0].name").value("艾伦"))
                .andExpect(jsonPath("$.characters[0].avatarId").isNumber());

        // Timeline: two events in order with matched participants.
        mockMvc.perform(get("/api/worlds/{w}/timeline", worldId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("北境之战"))
                .andExpect(jsonPath("$[0].mapName").value("北境"))
                .andExpect(jsonPath("$[0].participants.length()").value(2))
                .andExpect(jsonPath("$[1].title").value("重逢"))
                .andExpect(jsonPath("$[1].participants[0].name").value("艾伦"));

        // Relationships: 艾伦-莉亚 share one event.
        mockMvc.perform(get("/api/worlds/{w}/relationships", worldId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.characters.length()").value(2))
                .andExpect(jsonPath("$.links.length()").value(1))
                .andExpect(jsonPath("$.links[0].weight").value(1));
    }

    @Test
    void importDocxDocumentWorks() throws Exception {
        var session = login("docx@example.com");
        SCRIPTED_GATEWAY.chatResponse = """
                {"world": {"name": "DOCX世界"}, "maps": [], "characters": [{"name": "阿七"}], "events": []}
                """;

        var doc = new MockMultipartFile("file", "setting.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                docx("DOCX 世界设定。"));

        mockMvc.perform(multipart("/api/import").file(doc).session(session))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.worldName").value("DOCX世界"))
                .andExpect(jsonPath("$.maps").value(0))
                .andExpect(jsonPath("$.characters").value(1))
                .andExpect(jsonPath("$.events").value(0));
    }

    @Test
    void importRejectsUnsupportedFileType() throws Exception {
        var session = login("bad@example.com");
        var doc = new MockMultipartFile("file", "setting.pdf", "application/pdf", new byte[]{1, 2, 3});

        mockMvc.perform(multipart("/api/import").file(doc).session(session))
                .andExpect(status().isBadRequest());
    }

    @Test
    void importMapsUnparseableAiOutputToBadGateway() throws Exception {
        var session = login("badjson@example.com");
        SCRIPTED_GATEWAY.chatResponse = "这不是 JSON";

        var doc = new MockMultipartFile("file", "setting.txt", "text/plain", "文档".getBytes());

        mockMvc.perform(multipart("/api/import").file(doc).session(session))
                .andExpect(status().isBadGateway());
    }

    @Test
    void importUsesEnvKeyFallback() throws Exception {
        var session = login("envkey@example.com");
        SCRIPTED_GATEWAY.chatResponse = """
                {"world": {"name": "ENV世界"}, "maps": [], "characters": [], "events": []}
                """;

        var doc = new MockMultipartFile("file", "setting.txt", "text/plain", "文档".getBytes());

        mockMvc.perform(multipart("/api/import").file(doc).session(session))
                .andExpect(status().isCreated());
        assertThat(SCRIPTED_GATEWAY.lastChatApiKey).isEqualTo("test-key");
    }
}
