package com.worldbuilder.upload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;

import com.worldbuilder.IntegrationTestBase;

class UploadIntegrationTest extends IntegrationTestBase {

    private byte[] png(int width, int height) throws Exception {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        var out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private long upload(MockHttpSession session, byte[] bytes) throws Exception {
        var file = new MockMultipartFile("file", "map.png", "image/png", bytes);
        var result = mockMvc.perform(multipart("/api/uploads").file(file).session(session))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void uploadPngStoresDimensionsAndServesItBack() throws Exception {
        var session = login("a@example.com");
        byte[] bytes = png(4, 3);

        var result = mockMvc.perform(multipart("/api/uploads")
                        .file(new MockMultipartFile("file", "map.png", "image/png", bytes)).session(session))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.width").value(4))
                .andExpect(jsonPath("$.height").value(3))
                .andExpect(jsonPath("$.byteSize").value(bytes.length))
                .andReturn();
        long id = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();

        var served = mockMvc.perform(get("/api/uploads/{id}", id).session(session))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andReturn();
        assertThat(served.getResponse().getContentAsByteArray()).isEqualTo(bytes);
    }

    @Test
    void uploadRejectsNonImageContent() throws Exception {
        var session = login("a@example.com");
        var file = new MockMultipartFile("file", "fake.png", "image/png", "definitely not an image".getBytes());

        mockMvc.perform(multipart("/api/uploads").file(file).session(session))
                .andExpect(status().isBadRequest());
    }

    @Test
    void uploadsArePrivateToTheirOwner() throws Exception {
        var alice = login("alice@example.com");
        var bob = login("bob@example.com");
        long id = upload(alice, png(2, 2));

        mockMvc.perform(get("/api/uploads/{id}", id).session(bob))
                .andExpect(status().isNotFound());
    }

    @Test
    void uploadRequiresLogin() throws Exception {
        mockMvc.perform(multipart("/api/uploads")
                        .file(new MockMultipartFile("file", "map.png", "image/png", png(2, 2))))
                .andExpect(status().isUnauthorized());
    }
}
