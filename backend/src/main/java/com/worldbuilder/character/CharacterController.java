package com.worldbuilder.character;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.worldbuilder.auth.UserPrincipal;
import com.worldbuilder.character.CharacterDtos.CharacterDetailDto;
import com.worldbuilder.character.CharacterDtos.CreateCharacterRequest;
import com.worldbuilder.character.CharacterDtos.UpdateCharacterRequest;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class CharacterController {

    private final CharacterService characterService;

    public CharacterController(CharacterService characterService) {
        this.characterService = characterService;
    }

    @PostMapping("/worlds/{worldId}/characters")
    @ResponseStatus(HttpStatus.CREATED)
    public CharacterDetailDto create(@AuthenticationPrincipal UserPrincipal principal,
                                     @PathVariable long worldId,
                                     @Valid @RequestBody CreateCharacterRequest request) {
        return characterService.create(worldId, principal.getId(), request);
    }

    @GetMapping("/characters/{id}")
    public CharacterDetailDto get(@AuthenticationPrincipal UserPrincipal principal,
                                  @PathVariable long id) {
        return characterService.get(id, principal.getId());
    }

    @PatchMapping("/characters/{id}")
    public CharacterDetailDto update(@AuthenticationPrincipal UserPrincipal principal,
                                     @PathVariable long id,
                                     @Valid @RequestBody UpdateCharacterRequest request) {
        return characterService.update(id, principal.getId(), request);
    }

    @DeleteMapping("/characters/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal UserPrincipal principal,
                       @PathVariable long id) {
        characterService.delete(id, principal.getId());
    }
}
