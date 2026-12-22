package com.worldbuilder.ai;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.worldbuilder.ai.ImportDtos.ImportResultDto;
import com.worldbuilder.character.Character;
import com.worldbuilder.character.CharacterMapper;
import com.worldbuilder.common.BadRequestException;
import com.worldbuilder.event.Event;
import com.worldbuilder.event.EventMapper;
import com.worldbuilder.event.EventParticipant;
import com.worldbuilder.event.EventParticipantMapper;
import com.worldbuilder.map.MapMapper;
import com.worldbuilder.upload.UploadDtos.UploadDto;
import com.worldbuilder.upload.UploadService;
import com.worldbuilder.world.World;
import com.worldbuilder.world.WorldMapper;

/**
 * Document import: extracts text from a setting document (.txt/.md/.docx), asks the
 * configured chat model to structure it into world/maps/characters/events, then
 * creates everything. Uploaded images are attached to entities by the model's
 * imageNumber hints.
 */
@Service
public class ImportService {

    private static final int MAX_DOC_CHARS = 30_000;
    private static final int MAX_IMAGES = 10;
    private static final List<String> ALLOWED_TAGS = List.of("多山", "干旱", "多沼泽", "多森林", "多水");

    private final WorldMapper worldMapper;
    private final MapMapper mapMapper;
    private final CharacterMapper characterMapper;
    private final EventMapper eventMapper;
    private final EventParticipantMapper participantMapper;
    private final UploadService uploadService;
    private final AiKeyService keyService;
    private final AiProviderGateway gateway;
    private final AiProperties props;
    private final Clock clock;
    private final ObjectMapper objectMapper;

    public ImportService(WorldMapper worldMapper, MapMapper mapMapper,
                         CharacterMapper characterMapper, EventMapper eventMapper,
                         EventParticipantMapper participantMapper,
                         UploadService uploadService, AiKeyService keyService,
                         AiProviderGateway gateway, AiProperties props,
                         Clock clock, ObjectMapper objectMapper) {
        this.worldMapper = worldMapper;
        this.mapMapper = mapMapper;
        this.characterMapper = characterMapper;
        this.eventMapper = eventMapper;
        this.participantMapper = participantMapper;
        this.uploadService = uploadService;
        this.keyService = keyService;
        this.gateway = gateway;
        this.props = props;
        this.clock = clock;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public ImportResultDto importDocument(long userId, MultipartFile file, List<MultipartFile> images,
                                         String encryptedKey) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("请上传设定文档");
        }
        if (images != null && images.size() > MAX_IMAGES) {
            throw new BadRequestException("图片最多 " + MAX_IMAGES + " 张");
        }
        String apiKey = keyService.resolveKey(userId, encryptedKey);
        if (apiKey == null) {
            throw new AiProviderException(
                    "未配置 AI API Key：请在导入框输入 Key，或勾选保存后长期使用，或在 backend/.env 设置 AI_API_KEY");
        }

        String document = extractText(file);
        if (document.isBlank()) {
            throw new BadRequestException("文档内容为空");
        }

        // Store images first so the model can reference them by number.
        List<UploadDto> uploads = new ArrayList<>();
        if (images != null) {
            for (MultipartFile image : images) {
                if (image.isEmpty()) {
                    continue;
                }
                try {
                    uploads.add(uploadService.storeBytes(userId, image.getBytes()));
                } catch (IOException e) {
                    throw new BadRequestException("图片读取失败");
                }
            }
        }

        JsonNode parsed = callChatModel(apiKey, document, uploads, file.getOriginalFilename());
        return createEntities(userId, parsed, uploads);
    }

    private String extractText(MultipartFile file) {
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String lower = name.toLowerCase();
        try {
            if (lower.endsWith(".docx")) {
                try (XWPFDocument doc = new XWPFDocument(file.getInputStream());
                     XWPFWordExtractor extractor = new XWPFWordExtractor(doc)) {
                    return limit(extractor.getText());
                }
            }
            if (lower.endsWith(".txt") || lower.endsWith(".md")) {
                String text = new String(file.getBytes(), StandardCharsets.UTF_8);
                if (!text.isEmpty() && text.charAt(0) == '\uFEFF') {
                    text = text.substring(1);
                }
                return limit(text);
            }
            throw new BadRequestException("仅支持 txt / md / docx 文档");
        } catch (BadRequestException e) {
            throw e;
        } catch (IOException e) {
            throw new BadRequestException("文档读取失败");
        }
    }

    private static String limit(String text) {
        return text.length() > MAX_DOC_CHARS ? text.substring(0, MAX_DOC_CHARS) : text;
    }

    /** Calls the chat model and returns the parsed JSON payload. */
    private JsonNode callChatModel(String apiKey, String document, List<UploadDto> uploads,
                                   String fileName) {
        StringBuilder imagesHint = new StringBuilder();
        for (int i = 0; i < uploads.size(); i++) {
            imagesHint.append("图片").append(i + 1).append(": ").append(fileName).append("-").append(i + 1).append("\n");
        }
        String system = """
                你是小说设定解析器。从设定文档中提取世界、地图、人物、事件，只输出一个 JSON 对象，不要输出任何其他内容。格式：
                {"world":{"name":"世界名","description":"简介"},
                 "maps":[{"name":"地图名","description":"简介","terrainTags":["多山"],"imageNumber":1}],
                 "characters":[{"name":"人物名","summary":"一句话摘要","detailsMd":"详细设定(Markdown)","imageNumber":1}],
                 "events":[{"title":"事件名","timeLabel":"时间文本","timeOrder":1,"locationText":"地点文字","mapName":"发生的地图名","detailsMd":"事件详情(Markdown)","participantNames":["人物A","人物B"],"imageNumber":2}]}
                规则：terrainTags 只能从 [多山,干旱,多沼泽,多森林,多水] 中选；timeOrder 按文档顺序从 1 递增的数字；participantNames/mapName 必须是文档中出现过的名称；imageNumber 是把提供的图片分配给最匹配的人物/地图/事件（1 开始，没有匹配则为 null）；文档没提到地图时 maps 为空数组；名称缺失时用合理的中文默认值。
                """;
        String user = "设定文档文件名：" + fileName + "\n\n设定文档内容：\n" + document
                + (uploads.isEmpty() ? "" : "\n\n提供的图片：\n" + imagesHint);

        try {
            String content = gateway.chat(props.getDefaultChatModel(), system, user, apiKey);
            if (content == null || content.isBlank()) {
                throw new AiProviderException("AI 未返回解析结果");
            }
            return objectMapper.readTree(extractJson(content));
        } catch (IOException e) {
            throw new AiProviderException("AI 返回内容无法解析为 JSON，请重试");
        }
    }

    private static String extractJson(String content) {
        String trimmed = content.trim();
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1);
        }
        return trimmed;
    }

    /** Creates world + maps + characters + events from the parsed JSON. */
    private ImportResultDto createEntities(long userId, JsonNode root, List<UploadDto> uploads) {
        LocalDateTime now = LocalDateTime.now(clock);
        JsonNode worldNode = root.path("world");
        String worldName = worldNode.path("name").asText("").trim();
        if (worldName.isEmpty()) {
            worldName = "导入的世界";
        }
        World world = new World(userId, worldName, worldNode.path("description").asText(null));
        world.setCreatedAt(now);
        world.setUpdatedAt(now);
        worldMapper.insert(world);

        Map<Long, Long> uploadById = new HashMap<>();
        for (int i = 0; i < uploads.size(); i++) {
            uploadById.put((long) (i + 1), uploads.get(i).id());
        }

        // Maps (imageNumber -> cover-like image, maps have no image anymore: skip image attach
        // but keep the mapping so characters/events can use those uploads).
        Map<String, Long> mapIdByName = new LinkedHashMap<>();
        int mapCount = 0;
        for (JsonNode mapNode : root.path("maps")) {
            String name = mapNode.path("name").asText("").trim();
            if (name.isEmpty()) {
                name = "地图" + (mapCount + 1);
            }
            com.worldbuilder.map.Map map = new com.worldbuilder.map.Map();
            map.setWorldId(world.getId());
            map.setName(name);
            map.setMapStyle("terrain");
            map.setDescription(mapNode.path("description").asText(null));
            map.setTerrainSeed(ThreadLocalRandom.current().nextLong());
            map.setTerrainTags(filterTags(mapNode.path("terrainTags")));
            double x = mapCount == 0 ? 0 : mapCount * 840.0;
            map.setBoardX(x);
            map.setBoardY(0d);
            map.setBoardWidth(800d);
            map.setCreatedAt(now);
            map.setUpdatedAt(now);
            mapMapper.insert(map);
            mapIdByName.put(name, map.getId());
            mapCount++;
        }

        // Characters (imageNumber -> avatar).
        Map<String, Long> characterIdByName = new LinkedHashMap<>();
        int characterCount = 0;
        for (JsonNode charNode : root.path("characters")) {
            String name = charNode.path("name").asText("").trim();
            if (name.isEmpty()) {
                name = "人物" + (characterCount + 1);
            }
            Character character = new Character();
            character.setWorldId(world.getId());
            character.setName(name);
            character.setSummary(charNode.path("summary").asText(null));
            character.setDetailsMd(charNode.path("detailsMd").asText(null));
            character.setAvatarId(uploadById.get(imageNumber(charNode)));
            character.setCreatedAt(now);
            character.setUpdatedAt(now);
            characterMapper.insert(character);
            characterIdByName.put(name, character.getId());
            characterCount++;
        }

        // Events (mapName -> map, participantNames -> characters, imageNumber -> cover).
        int eventCount = 0;
        double nextOrder = 1;
        for (JsonNode eventNode : root.path("events")) {
            String title = eventNode.path("title").asText("").trim();
            if (title.isEmpty()) {
                title = "事件" + (eventCount + 1);
            }
            Event event = new Event();
            event.setWorldId(world.getId());
            event.setTitle(title);
            event.setDetailsMd(eventNode.path("detailsMd").asText(null));
            event.setTimeLabel(eventNode.path("timeLabel").asText("未知时间").trim());
            event.setTimeOrder(BigDecimal.valueOf(orderOf(eventNode, nextOrder)));
            event.setMapId(mapIdByName.get(eventNode.path("mapName").asText("").trim()));
            event.setLocationText(eventNode.path("locationText").asText(null));
            event.setCoverId(uploadById.get(imageNumber(eventNode)));
            event.setCreatedAt(now);
            event.setUpdatedAt(now);
            eventMapper.insert(event);

            List<EventParticipant> participants = new ArrayList<>();
            Set<Long> seen = new HashSet<>();
            for (JsonNode nameNode : eventNode.path("participantNames")) {
                Long characterId = resolveCharacter(characterIdByName, nameNode.asText());
                if (characterId != null && seen.add(characterId)) {
                    participants.add(new EventParticipant(event.getId(), characterId, null));
                }
            }
            if (!participants.isEmpty()) {
                participantMapper.insertBatch(participants);
            }
            nextOrder = orderOf(eventNode, nextOrder) + 1;
            eventCount++;
        }

        return new ImportResultDto(world.getId(), world.getName(), mapCount, characterCount, eventCount);
    }

    private static double orderOf(JsonNode eventNode, double fallback) {
        JsonNode order = eventNode.path("timeOrder");
        if (order.isNumber()) {
            return order.asDouble();
        }
        if (order.isTextual()) {
            try {
                return Double.parseDouble(order.asText());
            } catch (NumberFormatException ignored) {
                // fall through
            }
        }
        return fallback;
    }

    private static Long imageNumber(JsonNode node) {
        JsonNode imageNumber = node.path("imageNumber");
        if (imageNumber.isInt()) {
            return (long) imageNumber.asInt();
        }
        return null;
    }

    private static String filterTags(JsonNode tagsNode) {
        Set<String> tags = new LinkedHashSet<>();
        if (tagsNode.isArray()) {
            for (JsonNode tag : tagsNode) {
                String value = tag.asText("").trim();
                if (ALLOWED_TAGS.contains(value)) {
                    tags.add(value);
                }
            }
        }
        return String.join(",", tags);
    }

    /** Exact name match first, then contains, then null. */
    private static Long resolveCharacter(Map<String, Long> byName, String name) {
        String key = name == null ? "" : name.trim();
        if (key.isEmpty()) {
            return null;
        }
        Long exact = byName.get(key);
        if (exact != null) {
            return exact;
        }
        return byName.entrySet().stream()
                .filter(e -> e.getKey().contains(key) || key.contains(e.getKey()))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
    }
}
