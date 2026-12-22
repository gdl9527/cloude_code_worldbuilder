package com.worldbuilder.world;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.worldbuilder.auth.UserPrincipal;
import com.worldbuilder.world.BoardDtos.BoardDto;

@RestController
@RequestMapping("/api")
public class BoardController {

    private final BoardService boardService;

    public BoardController(BoardService boardService) {
        this.boardService = boardService;
    }

    @GetMapping("/worlds/{worldId}/board")
    public BoardDto board(@AuthenticationPrincipal UserPrincipal principal,
                          @PathVariable long worldId) {
        return boardService.board(worldId, principal.getId());
    }
}
