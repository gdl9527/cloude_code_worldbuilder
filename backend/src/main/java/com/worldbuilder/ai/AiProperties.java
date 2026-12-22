package com.worldbuilder.ai;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * AI image provider configuration. Uses the OpenAI-compatible images API shape, so
 * the vendor is interchangeable via env vars (defaults target SiliconFlow).
 */
@ConfigurationProperties(prefix = "app.ai")
public class AiProperties {

    private String baseUrl = "https://api.siliconflow.cn/v1";
    private String apiKey = "";
    private List<String> models = List.of("black-forest-labs/FLUX.1-schnell", "Kwai-Kolors/Kolors");
    private String defaultModel = "black-forest-labs/FLUX.1-schnell";
    private String imageSize = "1024x1024";

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public List<String> getModels() {
        return models;
    }

    public void setModels(List<String> models) {
        this.models = models;
    }

    public String getDefaultModel() {
        return defaultModel;
    }

    public void setDefaultModel(String defaultModel) {
        this.defaultModel = defaultModel;
    }

    public String getImageSize() {
        return imageSize;
    }

    public void setImageSize(String imageSize) {
        this.imageSize = imageSize;
    }

    public boolean isEnabled() {
        return apiKey != null && !apiKey.isBlank();
    }
}
