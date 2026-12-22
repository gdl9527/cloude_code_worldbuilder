package com.worldbuilder.character;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.worldbuilder.character.CharacterDtos.CharacterDetailDto;
import com.worldbuilder.character.CharacterDtos.CreateCharacterRequest;
import com.worldbuilder.character.CharacterDtos.UpdateCharacterRequest;
import com.worldbuilder.common.NotFoundException;
import com.worldbuilder.placement.PlacementDtos.PlacementDto;
import com.worldbuilder.placement.PlacementMapper;
import com.worldbuilder.upload.UploadMapper;
import com.worldbuilder.world.WorldMapper;

@Service
@Transactional
public class CharacterService {

    private final CharacterMapper characterMapper;
    private final WorldMapper worldMapper;
    private final UploadMapper uploadMapper;
    private final PlacementMapper placementMapper;
    private final Clock clock;

    public CharacterService(CharacterMapper characterMapper, WorldMapper worldMapper,
                            UploadMapper uploadMapper, PlacementMapper placementMapper, Clock clock) {
        this.characterMapper = characterMapper;
        this.worldMapper = worldMapper;
        this.uploadMapper = uploadMapper;
        this.placementMapper = placementMapper;
        this.clock = clock;
    }

    public CharacterDetailDto create(long worldId, long userId, CreateCharacterRequest request) {
        requireWorld(worldId, userId);
        Character character = new Character();
        character.setWorldId(worldId);
        character.setName(request.name().trim());
        character.setSummary(request.summary());
        character.setDetailsMd(request.detailsMd());
        character.setAvatarId(requireOwnImage(request.avatarId(), userId));
        LocalDateTime now = LocalDateTime.now(clock);
        character.setCreatedAt(now);
        character.setUpdatedAt(now);
        characterMapper.insert(character);
        return toDetailDto(character);
    }

    public CharacterDetailDto get(long id, long userId) {
        Character character = characterMapper.findById(id)
                .orElseThrow(() -> new NotFoundException("人物不存在"));
        requireWorld(character.getWorldId(), userId);
        return toDetailDto(character);
    }

    public CharacterDetailDto update(long id, long userId, UpdateCharacterRequest request) {
        Character character = characterMapper.findById(id)
                .orElseThrow(() -> new NotFoundException("人物不存在"));
        requireWorld(character.getWorldId(), userId);
        if (request.name() != null) {
            character.setName(request.name().trim());
        }
        if (request.summary() != null) {
            character.setSummary(request.summary());
        }
        if (request.detailsMd() != null) {
            character.setDetailsMd(request.detailsMd());
        }
        if (request.clearAvatar()) {
            character.setAvatarId(null);
        } else if (request.avatarId() != null) {
            character.setAvatarId(requireOwnImage(request.avatarId(), userId));
        }
        character.setUpdatedAt(LocalDateTime.now(clock));
        characterMapper.update(character);
        return toDetailDto(character);
    }

    public void delete(long id, long userId) {
        Character character = characterMapper.findById(id)
                .orElseThrow(() -> new NotFoundException("人物不存在"));
        requireWorld(character.getWorldId(), userId);
        characterMapper.deleteById(id);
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

    private CharacterDetailDto toDetailDto(Character character) {
        PlacementDto placement = placementMapper.findByCharacterId(character.getId())
                .map(p -> new PlacementDto(p.getCharacterId(), p.getMapId(), p.getX(), p.getY()))
                .orElse(null);
        return new CharacterDetailDto(character.getId(), character.getName(), character.getAvatarId(),
                character.getSummary(), character.getDetailsMd(), placement,
                character.getCreatedAt().toInstant(ZoneOffset.UTC),
                character.getUpdatedAt().toInstant(ZoneOffset.UTC));
    }
}
