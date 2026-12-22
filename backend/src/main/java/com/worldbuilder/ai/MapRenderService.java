package com.worldbuilder.ai;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.worldbuilder.common.BadRequestException;
import com.worldbuilder.common.NotFoundException;
import com.worldbuilder.map.MapMapper;
import com.worldbuilder.upload.UploadDtos.UploadDto;
import com.worldbuilder.upload.UploadService;
import com.worldbuilder.world.WorldMapper;

/**
 * Renders a custom map sketch into a realistic map: the sketch PNG is passed as
 * the reference image to the provider's image editing model (default qwen-image
 * on Bailian), which keeps the layout while producing a realistic map.
 */
@Service
public class MapRenderService {

    private static final Logger log = LoggerFactory.getLogger(MapRenderService.class);

    private static final String DEFAULT_STYLE_SUFFIX =
            "保持参考图的地形布局与位置关系，将示意图渲染为写实的奇幻地图，俯视视角。";

    private final MapMapper mapMapper;
    private final WorldMapper worldMapper;
    private final UploadService uploadService;
    private final AiKeyService keyService;
    private final AiProperties props;
    private final AiProviderGateway gateway;

    public MapRenderService(MapMapper mapMapper, WorldMapper worldMapper,
                            UploadService uploadService, AiKeyService keyService,
                            AiProperties props, AiProviderGateway gateway) {
        this.mapMapper = mapMapper;
        this.worldMapper = worldMapper;
        this.uploadService = uploadService;
        this.keyService = keyService;
        this.props = props;
        this.gateway = gateway;
    }

    public UploadDto render(long userId, long mapId, String prompt, String encryptedKey) {
        com.worldbuilder.map.Map map = mapMapper.findById(mapId)
                .orElseThrow(() -> new NotFoundException("地图不存在"));
        if (!worldMapper.existsByIdAndUserId(map.getWorldId(), userId)) {
            throw new NotFoundException("世界不存在");
        }
        if (map.getImageId() == null) {
            throw new BadRequestException("请先保存草图，再生成渲染图");
        }
        String apiKey = keyService.resolveKey(userId, encryptedKey);
        if (apiKey == null) {
            throw new AiProviderException(
                    "未配置 AI API Key：请在生成框输入 Key，或勾选保存后长期使用，或在 backend/.env 设置 AI_API_KEY");
        }

        byte[] sketchBytes;
        try {
            sketchBytes = uploadService.load(map.getImageId(), userId)
                    .resource().getInputStream().readAllBytes();
        } catch (IOException e) {
            throw new NotFoundException("草图图片不存在");
        }
        String fullPrompt = (prompt == null || prompt.isBlank() ? "" : prompt.trim() + "\n")
                + DEFAULT_STYLE_SUFFIX;

        try {
            byte[] rendered = gateway.editImage(props.getRenderModel(), fullPrompt, sketchBytes, apiKey);
            return uploadService.storeBytes(userId, rendered);
        } catch (AiProviderException e) {
            log.warn("AI render failed: model={} key={} message={}", props.getRenderModel(),
                    maskKey(apiKey), e.getMessage());
            throw e;
        }
    }

    /** First 6 chars + length only; never logs the full key. */
    private static String maskKey(String key) {
        if (key == null || key.isBlank()) {
            return "<empty>";
        }
        String prefix = key.length() > 6 ? key.substring(0, 6) : key;
        return prefix + "***(" + key.length() + ")";
    }
}
