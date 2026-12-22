package com.worldbuilder.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.Map;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.match.MockRestRequestMatchers;
import org.springframework.web.client.RestClient;

import com.worldbuilder.IntegrationTestBase;

import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import org.springframework.http.HttpStatus;

class AiIntegrationTest extends IntegrationTestBase {

    @Autowired
    @Qualifier("aiProviderBuilder")
    private RestClient.Builder providerBuilder;

    @Autowired
    @Qualifier("aiDownloadBuilder")
    private RestClient.Builder downloadBuilder;

    private byte[] png(int width, int height) throws Exception {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        var out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    @Test
    void modelsEndpointListsConfiguredModels() throws Exception {
        var session = login("models@example.com");
        mockMvc.perform(get("/api/ai/models").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.models.length()").value(org.hamcrest.Matchers.greaterThan(0)))
                .andExpect(jsonPath("$.defaultModel").isNotEmpty());
    }

    @Test
    void generateDownloadsProviderImageAndStoresIt() throws Exception {
        var session = login("a@example.com");
        byte[] bytes = png(4, 3);

        var providerServer = MockRestServiceServer.bindTo(providerBuilder).build();
        providerServer.expect(MockRestRequestMatchers.requestTo("https://api.siliconflow.cn/v1/images/generations"))
                .andRespond(withSuccess("{\"data\":[{\"url\":\"https://fake-cdn.example.com/img.png\"}]}",
                        MediaType.APPLICATION_JSON));
        var cdnServer = MockRestServiceServer.bindTo(downloadBuilder).build();
        cdnServer.expect(MockRestRequestMatchers.requestTo("https://fake-cdn.example.com/img.png"))
                .andRespond(withSuccess(bytes, MediaType.IMAGE_PNG));

        var result = mockMvc.perform(post("/api/ai/images").session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("prompt", "一片迷雾森林"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.width").value(4))
                .andExpect(jsonPath("$.height").value(3))
                .andReturn();
        long id = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();

        var served = mockMvc.perform(get("/api/uploads/{id}", id).session(session))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(served.getResponse().getContentAsByteArray()).isEqualTo(bytes);

        providerServer.verify();
        cdnServer.verify();
    }

    @Test
    void generateAcceptsBase64Response() throws Exception {
        var session = login("a@example.com");
        byte[] bytes = png(2, 2);
        String b64 = Base64.getEncoder().encodeToString(bytes);

        var providerServer = MockRestServiceServer.bindTo(providerBuilder).build();
        providerServer.expect(MockRestRequestMatchers.requestTo("https://api.siliconflow.cn/v1/images/generations"))
                .andRespond(withSuccess("{\"data\":[{\"b64_json\":\"" + b64 + "\"}]}",
                        MediaType.APPLICATION_JSON));

        mockMvc.perform(post("/api/ai/images").session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("prompt", "一位骑士"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.width").value(2))
                .andExpect(jsonPath("$.height").value(2));

        providerServer.verify();
    }

    @Test
    void generateMapsProviderErrorsToBadGateway() throws Exception {
        var session = login("a@example.com");
        var providerServer = MockRestServiceServer.bindTo(providerBuilder).build();
        providerServer.expect(MockRestRequestMatchers.requestTo("https://api.siliconflow.cn/v1/images/generations"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"message\":\"invalid api key\"}"));

        mockMvc.perform(post("/api/ai/images").session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("prompt", "测试"))))
                .andExpect(status().isBadGateway());

        providerServer.verify();
    }

    @Test
    void generateRejectsUnknownModel() throws Exception {
        var session = login("a@example.com");
        mockMvc.perform(post("/api/ai/images").session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "prompt", "测试", "model", "not-a-configured-model"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void generateRejectsBlankPrompt() throws Exception {
        var session = login("a@example.com");
        mockMvc.perform(post("/api/ai/images").session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("prompt", "  "))))
                .andExpect(status().isBadRequest());
    }
}
