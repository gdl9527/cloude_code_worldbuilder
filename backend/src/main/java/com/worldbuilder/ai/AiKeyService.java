package com.worldbuilder.ai;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import javax.crypto.spec.SecretKeySpec;
import java.security.spec.MGF1ParameterSpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.worldbuilder.common.BadRequestException;

/**
 * AI API key storage without the database:
 * - Transport: the SPA encrypts the key with this service's RSA public key
 *   (OAEP/SHA-256); only the backend can decrypt it.
 * - At rest: keys are stored per user in the keystore dir, AES-256-GCM
 *   encrypted with a master key (auto-generated at keystore/master.key).
 */
@Service
public class AiKeyService {

    private static final int GCM_IV_LENGTH = 12;
    private static final int GCM_TAG_BITS = 128;
    private static final int MAX_KEY_CHARS = 180;

    private final KeyPair transportKeyPair;
    private final SecretKey masterKey;
    private final Path keystoreDir;
    private final AiProperties aiProperties;
    private final SecureRandom secureRandom = new SecureRandom();

    public AiKeyService(@Value("${app.keystore-dir}") String keystoreDir,
                        AiProperties aiProperties) {
        this.keystoreDir = Path.of(keystoreDir).toAbsolutePath().normalize();
        this.aiProperties = aiProperties;
        this.transportKeyPair = generateTransportKeyPair();
        this.masterKey = loadOrCreateMasterKey();
    }

    /**
     * Resolves the effective API key: request (transport-encrypted) > saved key file >
     * env AI_API_KEY. Returns null when nothing is configured.
     */
    public String resolveKey(long userId, String encryptedKey) {
        if (encryptedKey != null && !encryptedKey.isBlank()) {
            return decryptTransportKey(encryptedKey);
        }
        String saved = savedKey(userId);
        if (saved != null && !saved.isBlank()) {
            return saved;
        }
        return aiProperties.isEnabled() ? aiProperties.getApiKey() : null;
    }

    /** SPKI base64 of the RSA public key, for the SPA to encrypt keys in transit. */
    public String publicKeyBase64() {
        return Base64.getEncoder().encodeToString(transportKeyPair.getPublic().getEncoded());
    }

    /** Decrypts a transport payload (RSA-OAEP) and validates it as an API key string. */
    public String decryptTransportKey(String encryptedBase64) {
        byte[] plain;
        try {
            Cipher cipher = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
            // WebCrypto's RSA-OAEP uses MGF1 with the same hash (SHA-256); SunJCE's named
            // transform alone defaults MGF1 to SHA-1, so the spec must be explicit.
            OAEPParameterSpec spec = new OAEPParameterSpec(
                    "SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT);
            cipher.init(Cipher.DECRYPT_MODE, transportKeyPair.getPrivate(), spec);
            plain = cipher.doFinal(Base64.getDecoder().decode(encryptedBase64));
        } catch (Exception e) {
            throw new BadRequestException("密钥解密失败，请重新输入");
        }
        String key = new String(plain, StandardCharsets.UTF_8).trim();
        if (key.isEmpty()) {
            throw new BadRequestException("API Key 不能为空");
        }
        if (key.length() > MAX_KEY_CHARS) {
            throw new BadRequestException("API Key 过长（最多 " + MAX_KEY_CHARS + " 字符）");
        }
        return key;
    }

    public boolean hasSavedKey(long userId) {
        return Files.exists(keyFile(userId));
    }

    public void saveKey(long userId, String plaintextKey) {
        try {
            byte[] iv = new byte[GCM_IV_LENGTH];
            secureRandom.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, masterKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] ciphertext = cipher.doFinal(plaintextKey.getBytes(StandardCharsets.UTF_8));
            byte[] blob = new byte[iv.length + ciphertext.length];
            System.arraycopy(iv, 0, blob, 0, iv.length);
            System.arraycopy(ciphertext, 0, blob, iv.length, ciphertext.length);
            Files.createDirectories(keystoreDir);
            Files.write(keyFile(userId), Base64.getEncoder().encode(blob));
        } catch (Exception e) {
            throw new IllegalStateException("密钥文件写入失败", e);
        }
    }

    public void clearKey(long userId) {
        try {
            Files.deleteIfExists(keyFile(userId));
        } catch (Exception e) {
            throw new IllegalStateException("密钥文件删除失败", e);
        }
    }

    /** Returns the saved plaintext key for the user, or null when none is stored. */
    public String savedKey(long userId) {
        Path file = keyFile(userId);
        if (!Files.exists(file)) {
            return null;
        }
        try {
            byte[] blob = Base64.getDecoder().decode(Files.readAllBytes(file));
            byte[] iv = Arrays.copyOfRange(blob, 0, GCM_IV_LENGTH);
            byte[] ciphertext = Arrays.copyOfRange(blob, GCM_IV_LENGTH, blob.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, masterKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("密钥文件解密失败", e);
        }
    }

    private Path keyFile(long userId) {
        return keystoreDir.resolve("user-" + userId + ".key");
    }

    private static KeyPair generateTransportKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException("RSA 密钥对生成失败", e);
        }
    }

    private SecretKey loadOrCreateMasterKey() {
        try {
            Path masterFile = keystoreDir.resolve("master.key");
            if (Files.exists(masterFile)) {
                byte[] key = Files.readAllBytes(masterFile);
                if (key.length != 32) {
                    throw new IllegalStateException("keystore/master.key 长度不正确（应为 32 字节）");
                }
                return new SecretKeySpec(key, "AES");
            }
            KeyGenerator generator = KeyGenerator.getInstance("AES");
            generator.init(256);
            SecretKey generated = generator.generateKey();
            Files.createDirectories(keystoreDir);
            Files.write(masterFile, generated.getEncoded());
            return generated;
        } catch (Exception e) {
            throw new IllegalStateException("keystore 主密钥初始化失败", e);
        }
    }
}
