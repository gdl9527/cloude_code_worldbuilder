package com.worldbuilder.map;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.worldbuilder.common.NotFoundException;
import com.worldbuilder.map.MapDtos.CreateMapRequest;
import com.worldbuilder.map.MapDtos.MapDto;
import com.worldbuilder.map.MapDtos.UpdateMapRequest;
import com.worldbuilder.upload.UploadMapper;
import com.worldbuilder.world.WorldMapper;

@Service
@Transactional
public class MapService {

    private static final double DEFAULT_BOARD_WIDTH = 800;

    private final MapMapper mapMapper;
    private final WorldMapper worldMapper;
    private final UploadMapper uploadMapper;
    private final Clock clock;

    public MapService(MapMapper mapMapper, WorldMapper worldMapper, UploadMapper uploadMapper, Clock clock) {
        this.mapMapper = mapMapper;
        this.worldMapper = worldMapper;
        this.uploadMapper = uploadMapper;
        this.clock = clock;
    }

    public MapDto create(long worldId, long userId, CreateMapRequest request) {
        requireWorld(worldId, userId);
        Map map = new Map();
        map.setWorldId(worldId);
        map.setName(request.name().trim());
        map.setDescription(request.description());
        map.setImageId(requireOwnImage(request.imageId(), userId));
        map.setBoardX(request.boardX() != null ? request.boardX() : 0);
        map.setBoardY(request.boardY() != null ? request.boardY() : 0);
        map.setBoardWidth(request.boardWidth() != null ? request.boardWidth() : DEFAULT_BOARD_WIDTH);
        LocalDateTime now = LocalDateTime.now(clock);
        map.setCreatedAt(now);
        map.setUpdatedAt(now);
        mapMapper.insert(map);
        return toDto(map, userId);
    }

    public MapDto update(long id, long userId, UpdateMapRequest request) {
        Map map = mapMapper.findById(id)
                .orElseThrow(() -> new NotFoundException("地图不存在"));
        requireWorld(map.getWorldId(), userId);
        if (request.name() != null) {
            map.setName(request.name().trim());
        }
        if (request.description() != null) {
            map.setDescription(request.description());
        }
        if (request.clearImage()) {
            map.setImageId(null);
        } else if (request.imageId() != null) {
            map.setImageId(requireOwnImage(request.imageId(), userId));
        }
        if (request.boardX() != null) {
            map.setBoardX(request.boardX());
        }
        if (request.boardY() != null) {
            map.setBoardY(request.boardY());
        }
        if (request.boardWidth() != null) {
            map.setBoardWidth(request.boardWidth());
        }
        map.setUpdatedAt(LocalDateTime.now(clock));
        mapMapper.update(map);
        return toDto(map, userId);
    }

    public void delete(long id, long userId) {
        Map map = mapMapper.findById(id)
                .orElseThrow(() -> new NotFoundException("地图不存在"));
        requireWorld(map.getWorldId(), userId);
        mapMapper.deleteById(id);
    }

    private Long requireOwnImage(Long imageId, long userId) {
        if (imageId == null) {
            return null;
        }
        return uploadMapper.findByIdAndUserId(imageId, userId)
                .map(upload -> upload.getId())
                .orElseThrow(() -> new NotFoundException("图片不存在"));
    }

    private void requireWorld(long worldId, long userId) {
        if (!worldMapper.existsByIdAndUserId(worldId, userId)) {
            throw new NotFoundException("世界不存在");
        }
    }

    private MapDto toDto(Map map, long userId) {
        Double aspect = null;
        if (map.getImageId() != null) {
            aspect = uploadMapper.findByIdAndUserId(map.getImageId(), userId)
                    .filter(u -> u.getWidth() != null && u.getHeight() != null && u.getWidth() > 0)
                    .map(u -> (double) u.getHeight() / u.getWidth())
                    .orElse(null);
        }
        return new MapDto(map.getId(), map.getName(), map.getDescription(), map.getImageId(), aspect,
                map.getBoardX(), map.getBoardY(), map.getBoardWidth(),
                map.getCreatedAt().toInstant(ZoneOffset.UTC), map.getUpdatedAt().toInstant(ZoneOffset.UTC));
    }

    public static Double aspectOf(Map map) {
        if (map.getImageWidth() != null && map.getImageHeight() != null && map.getImageWidth() > 0) {
            return (double) map.getImageHeight() / map.getImageWidth();
        }
        return null;
    }
}
