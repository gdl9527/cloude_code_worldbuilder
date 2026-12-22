package com.worldbuilder.ai;

/**
 * Thin facade over the AI provider (Bailian/DashScope via Spring AI Alibaba).
 * Services depend on this interface so integration tests can stub the provider.
 * All methods throw AiProviderException on provider failures.
 */
public interface AiProviderGateway {

    /** Chat completion; returns the assistant's text content. */
    String chat(String model, String systemPrompt, String userPrompt, String apiKey);

    /** Text-to-image generation; returns the raw image bytes. */
    byte[] generateImage(String model, String prompt, String apiKey);

    /** Reference-guided image editing (sketch -> realistic map); returns raw bytes. */
    byte[] editImage(String model, String prompt, byte[] referencePng, String apiKey);
}
