package com.worldbuilder.ai;

import java.util.Base64;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Bailian (DashScope) implementation of AiProviderGateway:
 * - chat: qwen models via DashScopeChatModel (Spring AI Alibaba)
 * - text-to-image: qwen-image / wan2.7-image via DashScopeImageModel
 * - reference editing: OpenAI-compatible images/edits endpoint (qwen-image models)
 */
@Component
public class DashScopeGateway implements AiProviderGateway {

    private final RestClient.Builder providerBuilder; // base = dashscope, no auth
    private final RestClient.Builder downloadBuilder;
    private final ObjectMapper objectMapper;

    public DashScopeGateway(@Qualifier("aiProviderBuilder") RestClient.Builder providerBuilder,
                            @Qualifier("aiDownloadBuilder") RestClient.Builder downloadBuilder,
                            ObjectMapper objectMapper) {
        this.providerBuilder = providerBuilder;
        this.downloadBuilder = downloadBuilder;
        this.objectMapper = objectMapper;
    }

    @Override
    public String chat(String model, String systemPrompt, String userPrompt, String apiKey) {
        try {
            // Bailian OpenAI-compatible chat endpoint (works with workspace keys).
            String response = providerBuilder.build()
                    .post()
                    .uri("/compatible-mode/v1/chat/completions")
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(java.util.Map.of(
                            "model", model,
                            "messages", java.util.List.of(
                                    java.util.Map.of("role", "system", "content", systemPrompt),
                                    java.util.Map.of("role", "user", "content", userPrompt)),
                            "temperature", 0.3))
                    .retrieve()
                    .body(String.class);

            String content = objectMapper.readTree(response)
                    .path("choices").path(0).path("message").path("content").asText(null);
            if (content == null || content.isBlank()) {
                throw new AiProviderException("AI 未返回文本：" + truncate(response));
            }
            return content;
        } catch (AiProviderException e) {
            throw e;
        } catch (RestClientResponseException e) {
            throw new AiProviderException("AI 对话失败（" + e.getStatusCode().value() + "）："
                    + truncate(e.getResponseBodyAsString()));
        } catch (Exception e) {
            throw new AiProviderException("AI 对话失败：" + e.getMessage());
        }
    }

    @Override
    public byte[] generateImage(String model, String prompt, String apiKey) {
        try {
            // DashScope synchronous multimodal protocol (text-only messages =
            // text-to-image). The user's key type does not support the async API.
            String response = providerBuilder.build()
                    .post()
                    .uri("/api/v1/services/aigc/multimodal-generation/generation")
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(java.util.Map.of(
                            "model", model,
                            "input", java.util.Map.of(
                                    "messages", java.util.List.of(java.util.Map.of(
                                            "role", "user",
                                            "content", java.util.List.of(java.util.Map.of("text", prompt)))))))
                    .retrieve()
                    .body(String.class);

            JsonNode root = objectMapper.readTree(response);
            String url = root.path("output").path("choices").path(0)
                    .path("message").path("content").path(0).path("image").asText(null);
            if (url == null || url.isBlank()) {
                throw new AiProviderException("AI 未返回图片数据：" + truncate(response));
            }
            return download(url);
        } catch (AiProviderException e) {
            throw e;
        } catch (RestClientResponseException e) {
            throw new AiProviderException("AI 生成失败（" + e.getStatusCode().value() + "）："
                    + truncate(e.getResponseBodyAsString()));
        } catch (Exception e) {
            throw new AiProviderException("AI 生成失败：" + e.getMessage());
        }
    }

    @Override
    public byte[] editImage(String model, String prompt, byte[] referencePng, String apiKey) {
        try {
            String reference = "data:image/png;base64," + Base64.getEncoder().encodeToString(referencePng);
            // DashScope synchronous multimodal protocol (Wan 2.7 / Qwen-Image 3.0):
            // prompt goes in messages, reference images go in input.image_urls.
            String response = providerBuilder.build()
                    .post()
                    .uri("/api/v1/services/aigc/multimodal-generation/generation")
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(java.util.Map.of(
                            "model", model,
                            "input", java.util.Map.of(
                                    "messages", java.util.List.of(java.util.Map.of(
                                            "role", "user",
                                            "content", java.util.List.of(java.util.Map.of("text", prompt)))),
                                    "image_urls", java.util.List.of(reference))))
                    .retrieve()
                    .body(String.class);

            JsonNode root = objectMapper.readTree(response);
            String url = root.path("output").path("choices").path(0)
                    .path("message").path("content").path(0).path("image").asText(null);
            if (url == null || url.isBlank()) {
                throw new AiProviderException("AI 未返回图片数据：" + truncate(response));
            }
            return download(url);
        } catch (AiProviderException e) {
            throw e;
        } catch (RestClientResponseException e) {
            throw new AiProviderException("AI 渲染失败（" + e.getStatusCode().value() + "）："
                    + truncate(e.getResponseBodyAsString()));
        } catch (Exception e) {
            throw new AiProviderException("AI 渲染失败：" + e.getMessage());
        }
    }

    private byte[] download(String url) {
        try {
            // OSS signed URLs must be used verbatim: uri(String) would treat the
            // URL as a template and re-encode '%', breaking the signature.
            byte[] bytes = downloadBuilder.build()
                    .get()
                    .uri(java.net.URI.create(url))
                    .retrieve()
                    .body(byte[].class);
            if (bytes == null || bytes.length == 0) {
                throw new AiProviderException("图片下载失败");
            }
            return bytes;
        } catch (AiProviderException e) {
            throw e;
        } catch (Exception e) {
            throw new AiProviderException("图片下载失败：" + e.getMessage());
        }
    }

    private static String truncate(String message) {
        return message.length() > 300 ? message.substring(0, 300) + "…" : message;
    }
}
