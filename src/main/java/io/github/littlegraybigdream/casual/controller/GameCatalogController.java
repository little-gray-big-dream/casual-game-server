package io.github.littlegraybigdream.casual.controller;

import io.github.littlegraybigdream.casual.service.GameCatalogService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GameCatalogController {
    private final GameCatalogService catalog;

    public GameCatalogController(GameCatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/api/games")
    public List<GameCatalogService.Entry> games() {
        return catalog.listGames();
    }
}
