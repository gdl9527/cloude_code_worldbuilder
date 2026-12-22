package com.worldbuilder.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Map;

import javax.crypto.Cipher;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.worldbuilder.IntegrationTestBase;

class AiIntegrationTest extends IntegrationTestBase {

    /** Fetches the backend's RSA public key and encrypts like the SPA would (OAEP/SHA-256). */
    private String encryptForTransport(MockHttpSession session, String plaintext) throws Exception {
        var result = mockMvc.perform(get("/api/ai/public-key").session(session))
                .andExpect(status().isOk())
                .andReturn();
        String spkiBase64 = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("publicKey").asText();
        PublicKey key = KeyFactory.getInstance("RSA")
                .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(spkiBase64)));
        Cipher cipher = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
        cipher.init(Cipher.ENCRYPT_MODE, key, new javax.crypto.spec.OAEPParameterSpec(
                "SHA-256", "MGF1", java.security.spec.MGF1ParameterSpec.SHA256,
                javax.crypto.spec.PSource.PSpecified.DEFAULT));
        return Base64.getEncoder().encodeToString(
                cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8)));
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
    void generateUsesEnvKeyAndStoresResult() throws Exception {
        var session = login("a@example.com");

        var result = mockMvc.perform(post("/api/ai/images").session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("prompt", "一片迷雾森林"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.width").value(2))
                .andExpect(jsonPath("$.height").value(2))
                .andReturn();
        long id = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();

        assertThat(SCRIPTED_GATEWAY.lastGenerateApiKey).isEqualTo("test-key");
        assertThat(SCRIPTED_GATEWAY.lastGenerateModel).isEqualTo("qwen-image-3.0");

        var served = mockMvc.perform(get("/api/uploads/{id}", id).session(session))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(served.getResponse().getContentAsByteArray())
                .isEqualTo(ScriptedTestGateway.png(2, 2));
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

    @Test
    void generateMapsProviderErrorsToBadGateway() throws Exception {
        var session = login("providererr@example.com");
        SCRIPTED_GATEWAY.failure = new AiProviderException("余额不足");

        mockMvc.perform(post("/api/ai/images").session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("prompt", "测试"))))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.detail").value("余额不足"));
    }

    @Test
    void settingsSaveStoresEncryptedKeyFileAndGenerateUsesIt() throws Exception {
        var session = login("saved@example.com");

        mockMvc.perform(get("/api/ai/settings").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasSavedKey").value(false));

        String encrypted = encryptForTransport(session, "user-saved-key");
        mockMvc.perform(put("/api/ai/settings").session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("encryptedKey", encrypted))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasSavedKey").value(true));

        // Key file exists on disk and does NOT contain the plaintext key.
        Path keyFile = Path.of("target/test-keystore/user-1.key");
        assertThat(Files.exists(keyFile)).isTrue();
        assertThat(Files.readString(keyFile)).doesNotContain("user-saved-key");

        mockMvc.perform(post("/api/ai/images").session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("prompt", "使用已保存 Key"))))
                .andExpect(status().isCreated());
        assertThat(SCRIPTED_GATEWAY.lastGenerateApiKey).isEqualTo("user-saved-key");
    }

    @Test
    void generateUsesProvidedKeyOverSavedAndEnv() throws Exception {
        var session = login("provided@example.com");

        mockMvc.perform(put("/api/ai/settings").session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "encryptedKey", encryptForTransport(session, "user-saved-key")))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/ai/images").session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "prompt", "携带一次性 Key",
                                "encryptedKey", encryptForTransport(session, "one-time-key")))))
                .andExpect(status().isCreated());
        assertThat(SCRIPTED_GATEWAY.lastGenerateApiKey).isEqualTo("one-time-key");
    }

    @Test
    void clearingSavedKeyFallsBackToEnvKey() throws Exception {
        var session = login("clear@example.com");

        mockMvc.perform(put("/api/ai/settings").session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of(
                                "encryptedKey", encryptForTransport(session, "user-saved-key")))))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/ai/settings").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasSavedKey").value(false));

        mockMvc.perform(post("/api/ai/images").session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("prompt", "回落到环境 Key"))))
                .andExpect(status().isCreated());
        assertThat(SCRIPTED_GATEWAY.lastGenerateApiKey).isEqualTo("test-key");
    }

    @Test
    void rejectGarbageEncryptedKey() throws Exception {
        var session = login("garbage@example.com");
        mockMvc.perform(put("/api/ai/settings").session(session)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("encryptedKey", "bm90LXZhbGlk"))))
                .andExpect(status().isBadRequest());
    }
}
