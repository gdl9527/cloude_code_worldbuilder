package com.worldbuilder.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Tests the real DashScopeGateway editImage path against mocked HTTP:
 * synchronous multimodal-generation call (prompt in messages, reference in
 * image_urls) + CDN download.
 */
class DashScopeGatewayTest {

    private RestClient.Builder providerBuilder;
    private RestClient.Builder downloadBuilder;
    private DashScopeGateway gateway;

    @BeforeEach
    void setUp() {
        providerBuilder = RestClient.builder().baseUrl("https://dashscope.aliyuncs.com");
        downloadBuilder = RestClient.builder();
        gateway = new DashScopeGateway(providerBuilder, downloadBuilder, new ObjectMapper());
    }

    @Test
    void editImageUsesMultimodalEndpointAndDownloadsResult() {
        byte[] rendered = ScriptedTestGateway.png(8, 6);
        var providerServer = MockRestServiceServer.bindTo(providerBuilder).build();
        providerServer.expect(requestTo("https://dashscope.aliyuncs.com/api/v1/services/aigc/multimodal-generation/generation"))
                .andExpect(header("Authorization", "Bearer sk-test"))
                .andRespond(withSuccess(
                        "{\"output\":{\"choices\":[{\"message\":{\"content\":[{\"image\":\"https://fake-cdn.example.com/rendered.png\"}]}}]}}",
                        MediaType.APPLICATION_JSON));
        var cdnServer = MockRestServiceServer.bindTo(downloadBuilder).build();
        cdnServer.expect(requestTo("https://fake-cdn.example.com/rendered.png"))
                .andRespond(withSuccess(rendered, MediaType.IMAGE_PNG));

        byte[] result = gateway.editImage("qwen-image-3.0", "写实地图", ScriptedTestGateway.png(4, 3), "sk-test");

        assertThat(result).isEqualTo(rendered);
        providerServer.verify();
        cdnServer.verify();
    }

    @Test
    void editImageMapsHttpErrorsToAiProviderException() {
        var providerServer = MockRestServiceServer.bindTo(providerBuilder).build();
        providerServer.expect(requestTo("https://dashscope.aliyuncs.com/api/v1/services/aigc/multimodal-generation/generation"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"code\":\"InvalidApiKey\",\"message\":\"Invalid API-key provided.\"}"));

        assertThatThrownBy(() -> gateway.editImage("qwen-image-3.0", "写实地图",
                ScriptedTestGateway.png(4, 3), "sk-test"))
                .isInstanceOf(AiProviderException.class)
                .hasMessageContaining("401");

        providerServer.verify();
    }

    @Test
    void editImageRejectsResponsesWithoutImage() {
        var providerServer = MockRestServiceServer.bindTo(providerBuilder).build();
        providerServer.expect(requestTo("https://dashscope.aliyuncs.com/api/v1/services/aigc/multimodal-generation/generation"))
                .andRespond(withSuccess("{\"output\":{\"choices\":[]}}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> gateway.editImage("qwen-image-3.0", "写实地图",
                ScriptedTestGateway.png(4, 3), "sk-test"))
                .isInstanceOf(AiProviderException.class)
                .hasMessageContaining("未返回图片数据");

        providerServer.verify();
    }
}
