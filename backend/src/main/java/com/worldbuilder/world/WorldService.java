package com.worldbuilder.world;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.worldbuilder.common.NotFoundException;
import com.worldbuilder.map.Map;
import com.worldbuilder.map.MapMapper;
import com.worldbuilder.world.WorldDtos.CreateWorldRequest;
import com.worldbuilder.world.WorldDtos.UpdateWorldRequest;
import com.worldbuilder.world.WorldDtos.WorldDto;

@Service
@Transactional
public class WorldService {

    private final WorldMapper worldMapper;
    private final MapMapper mapMapper;
    private final Clock clock;

    public WorldService(WorldMapper worldMapper, MapMapper mapMapper, Clock clock) {
        this.worldMapper = worldMapper;
        this.mapMapper = mapMapper;
        this.clock = clock;
    }

    public List<WorldDto> list(long userId) {
        return worldMapper.findAllByUserIdOrderByCreatedAtDescIdDesc(userId).stream()
                .map(WorldService::toDto)
                .toList();
    }

    public WorldDto create(long userId, CreateWorldRequest request) {
        World world = new World(userId, request.name().trim(), request.description());
        LocalDateTime now = LocalDateTime.now(clock);
        world.setCreatedAt(now);
        world.setUpdatedAt(now);
        worldMapper.insert(world);

        // Every new world starts with a random rough terrain map covering most terrain types.
        Map defaultMap = new Map();
        defaultMap.setWorldId(world.getId());
        defaultMap.setName("默认地图");
        defaultMap.setMapStyle("terrain");
        defaultMap.setDescription("随机生成的初始地貌");
        defaultMap.setTerrainSeed(ThreadLocalRandom.current().nextLong());
        defaultMap.setTerrainTags("");
        defaultMap.setBoardX(0d);
        defaultMap.setBoardY(0d);
        defaultMap.setBoardWidth(800d);
        defaultMap.setCreatedAt(now);
        defaultMap.setUpdatedAt(now);
        mapMapper.insert(defaultMap);

        return toDto(world);
    }

    public WorldDto get(long id, long userId) {
        return toDto(requireOwned(id, userId));
    }

    public WorldDto update(long id, long userId, UpdateWorldRequest request) {
        World world = requireOwned(id, userId);
        if (request.name() != null) {
            world.setName(request.name().trim());
        }
        if (request.description() != null) {
            world.setDescription(request.description());
        }
        world.setUpdatedAt(LocalDateTime.now(clock));
        worldMapper.update(world);
        return toDto(world);
    }

    public void delete(long id, long userId) {
        int deleted = worldMapper.deleteByIdAndUserId(id, userId);
        if (deleted == 0) {
            throw new NotFoundException("世界不存在");
        }
    }

    private World requireOwned(long id, long userId) {
        return worldMapper.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new NotFoundException("世界不存在"));
    }

    private static WorldDto toDto(World world) {
        return new WorldDto(
                world.getId(),
                world.getName(),
                world.getDescription(),
                world.getCreatedAt().toInstant(ZoneOffset.UTC),
                world.getUpdatedAt().toInstant(ZoneOffset.UTC));
    }
}
