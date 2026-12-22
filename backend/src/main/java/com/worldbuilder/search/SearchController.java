package com.worldbuilder.search;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.worldbuilder.auth.UserPrincipal;
import com.worldbuilder.search.SearchDtos.SearchResultDto;

@RestController
@RequestMapping("/api")
public class SearchController {

    private final SearchService searchService;

    public SearchController(SearchService searchService) {
        this.searchService = searchService;
    }

    @GetMapping("/worlds/{worldId}/search")
    public SearchResultDto search(@AuthenticationPrincipal UserPrincipal principal,
                                  @PathVariable long worldId,
                                  @RequestParam String q) {
        return searchService.search(worldId, principal.getId(), q);
    }
}
