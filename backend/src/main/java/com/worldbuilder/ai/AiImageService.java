package com.worldbuilder.ai;

import java.util.List;

import org.springframework.stereotype.Service;

import com.worldbuilder.ai.AiDtos.AiModelDto;
import com.worldbuilder.ai.AiDtos.AiModelsDto;
import com.worldbuilder.ai.AiDtos.AiSettingsDto;
import com.worldbuilder.ai.AiDtos.GenerateImageRequest;
import com.worldbuilder.common.BadRequestException;
import com.worldbuilder.upload.UploadDtos.UploadDto;
import com.worldbuilder.upload.UploadService;

/**
 * AI image generation (avatars / covers) via the provider gateway.
 * Key resolution priority: request key > saved key file > env AI_API_KEY.
 */
@Service
public class AiImageService {

    private final AiProperties props;
    private final UploadService uploadService;
    private final AiKeyService keyService;
    private final AiProviderGateway gateway;

    public AiImageService(AiProperties props, UploadService uploadService,
                          AiKeyService keyService, AiProviderGateway gateway) {
        this.props = props;
        this.uploadService = uploadService;
        this.keyService = keyService;
        this.gateway = gateway;
    }

    public String publicKeyBase64() {
        return keyService.publicKeyBase64();
    }

    public AiModelsDto models(long userId) {
        List<AiModelDto> models = props.getModels().stream()
                .map(id -> new AiModelDto(id, id))
                .toList();
        return new AiModelsDto(models, props.getDefaultModel(), isEnabled(userId));
    }

    public AiSettingsDto settings(long userId) {
        return new AiSettingsDto(keyService.hasSavedKey(userId));
    }

    /** Stores the (transport-decrypted) key in the local encrypted keystore. */
    public AiSettingsDto updateSettings(long userId, String encryptedKey) {
        keyService.saveKey(userId, keyService.decryptTransportKey(encryptedKey));
        return new AiSettingsDto(true);
    }

    public AiSettingsDto clearSettings(long userId) {
        keyService.clearKey(userId);
        return new AiSettingsDto(false);
    }

    public UploadDto generate(long userId, GenerateImageRequest request) {
        String model = request.model() == null || request.model().isBlank()
                ? props.getDefaultModel()
                : request.model().trim();
        if (!props.getModels().contains(model)) {
            throw new BadRequestException("未知的模型：" + model);
        }
        String apiKey = keyService.resolveKey(userId, request.encryptedKey());
        if (apiKey == null) {
            throw new AiProviderException(
                    "未配置 AI API Key：请在生成框输入 Key，或勾选保存后长期使用，或在 backend/.env 设置 AI_API_KEY");
        }
        byte[] bytes = gateway.generateImage(model, request.prompt().trim(), apiKey);
        return uploadService.storeBytes(userId, bytes);
    }

    private boolean isEnabled(long userId) {
        return props.isEnabled() || keyService.hasSavedKey(userId);
    }
}
