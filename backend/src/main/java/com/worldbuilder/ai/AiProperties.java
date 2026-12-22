package com.worldbuilder.ai;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * AI provider configuration (Alibaba Bailian / DashScope via Spring AI Alibaba).
 * The vendor is interchangeable via env vars; model lists drive the UI selectors.
 */
@ConfigurationProperties(prefix = "app.ai")
public class AiProperties {

    private String baseUrl = "https://dashscope.aliyuncs.com";
    private String apiKey = "";
    private List<String> chatModels = List.of("qwen3.8-max", "qwen3.8-flash");
    private String defaultChatModel = "qwen3.8-max";
    private List<String> models = List.of("qwen-image-3.0", "wan2.7-image");
    private String defaultModel = "qwen-image-3.0";
    private String renderModel = "qwen-image-3.0";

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

    public List<String> getChatModels() {
        return chatModels;
    }

    public void setChatModels(List<String> chatModels) {
        this.chatModels = chatModels;
    }

    public String getDefaultChatModel() {
        return defaultChatModel;
    }

    public void setDefaultChatModel(String defaultChatModel) {
        this.defaultChatModel = defaultChatModel;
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

    public String getRenderModel() {
        return renderModel;
    }

    public void setRenderModel(String renderModel) {
        this.renderModel = renderModel;
    }

    public boolean isEnabled() {
        return apiKey != null && !apiKey.isBlank();
    }
}
