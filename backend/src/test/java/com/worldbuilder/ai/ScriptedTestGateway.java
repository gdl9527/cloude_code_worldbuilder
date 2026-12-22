package com.worldbuilder.ai;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import javax.imageio.ImageIO;

/**
 * Scripted AiProviderGateway for integration tests: no real provider calls.
 * Tests configure the canned responses and inspect the recorded calls.
 */
public class ScriptedTestGateway implements AiProviderGateway {

    public String chatResponse = "";
    public byte[] imageBytes = png(2, 2);
    public AiProviderException failure = null;

    public String lastChatApiKey;
    public String lastChatModel;
    public String lastGenerateApiKey;
    public String lastGenerateModel;
    public String lastEditApiKey;
    public String lastEditModel;
    public byte[] lastEditReference;

    public static byte[] png(int width, int height) {
        try {
            var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            var out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private void maybeFail() {
        if (failure != null) {
            throw failure;
        }
    }

    @Override
    public String chat(String model, String systemPrompt, String userPrompt, String apiKey) {
        lastChatApiKey = apiKey;
        lastChatModel = model;
        maybeFail();
        return chatResponse;
    }

    @Override
    public byte[] generateImage(String model, String prompt, String apiKey) {
        lastGenerateApiKey = apiKey;
        lastGenerateModel = model;
        maybeFail();
        return imageBytes;
    }

    @Override
    public byte[] editImage(String model, String prompt, byte[] referencePng, String apiKey) {
        lastEditApiKey = apiKey;
        lastEditModel = model;
        lastEditReference = referencePng;
        maybeFail();
        return imageBytes;
    }
}
