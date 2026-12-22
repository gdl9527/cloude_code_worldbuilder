package com.worldbuilder.ai;

import java.io.IOException;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.worldbuilder.ai.AiDtos.AiModelDto;
import com.worldbuilder.ai.AiDtos.AiModelsDto;
import com.worldbuilder.ai.AiDtos.GenerateImageRequest;
import com.worldbuilder.common.BadRequestException;
import com.worldbuilder.upload.UploadDtos.UploadDto;
import com.worldbuilder.upload.UploadService;

/**
 * Generates images through an OpenAI-compatible images API (default: SiliconFlow).
 * The vendor/model/key are configurable, so switching providers is an env change.
 */
@Service
public class AiImageService {

    private static final int MAX_PROVIDER_MESSAGE_LENGTH = 300;

    private final AiProperties props;
    private final RestClient.Builder providerBuilder;
    private final RestClient.Builder downloadBuilder;
    private final UploadService uploadService;
    private final ObjectMapper objectMapper;

    public AiImageService(AiProperties props,
                          @Qualifier("aiProviderBuilder") RestClient.Builder providerBuilder,
                          @Qualifier("aiDownloadBuilder") RestClient.Builder downloadBuilder,
                          UploadService uploadService,
                          ObjectMapper objectMapper) {
        this.props = props;
        this.providerBuilder = providerBuilder;
        this.downloadBuilder = downloadBuilder;
        this.uploadService = uploadService;
        this.objectMapper = objectMapper;
    }

    public AiModelsDto models() {
        List<AiModelDto> models = props.getModels().stream()
                .map(id -> new AiModelDto(id, id))
                .toList();
        return new AiModelsDto(models, props.getDefaultModel(), props.isEnabled());
    }

    public UploadDto generate(long userId, GenerateImageRequest request) {
        String model = request.model() == null || request.model().isBlank()
                ? props.getDefaultModel()
                : request.model().trim();
        if (!props.getModels().contains(model)) {
            throw new BadRequestException("未知的模型：" + model);
        }
        if (!props.isEnabled()) {
            throw new AiProviderException("未配置 AI API Key，请在 backend/.env 中设置 AI_API_KEY");
        }

        byte[] imageBytes;
        try {
            String response = providerBuilder.build()
                    .post()
                    .uri("/images/generations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "model", model,
                            "prompt", request.prompt().trim(),
                            "image_size", props.getImageSize()))
                    .retrieve()
                    .body(String.class);
            imageBytes = extractImage(response);
        } catch (RestClientResponseException e) {
            throw new AiProviderException(providerError(e));
        } catch (IOException e) {
            throw new AiProviderException("无法连接 AI 服务：" + e.getMessage(), e);
        }

        return uploadService.storeBytes(userId, imageBytes);
    }

    /** Supports both {"data":[{"url": "…"}]} and {"data":[{"b64_json": "…"}]} shapes. */
    private byte[] extractImage(String responseBody) throws IOException {
        JsonNode root = objectMapper.readTree(responseBody);
        JsonNode data = root.path("data");
        if (!data.isArray() || data.isEmpty()) {
            throw new AiProviderException("AI 服务未返回图片数据");
        }
        JsonNode first = data.get(0);
        String url = first.path("url").asText(null);
        if (url != null && !url.isBlank()) {
            return downloadBuilder.build()
                    .get()
                    .uri(url)
                    .retrieve()
                    .body(byte[].class);
        }
        String b64 = first.path("b64_json").asText(null);
        if (b64 != null && !b64.isBlank()) {
            return Base64.getDecoder().decode(b64);
        }
        throw new AiProviderException("AI 服务未返回图片数据");
    }

    private String providerError(RestClientResponseException e) {
        String detail = e.getResponseBodyAsString();
        String message = detail == null || detail.isBlank() ? e.getStatusText() : detail;
        if (message.length() > MAX_PROVIDER_MESSAGE_LENGTH) {
            message = message.substring(0, MAX_PROVIDER_MESSAGE_LENGTH) + "…";
        }
        return "AI 服务调用失败（" + e.getStatusCode().value() + "）：" + message;
    }
}
