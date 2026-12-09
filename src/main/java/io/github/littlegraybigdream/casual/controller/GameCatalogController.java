package io.github.littlegraybigdream.casual.controller;

import io.github.littlegraybigdream.casual.manager.GameCatalogManager;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GameCatalogController {
    private final GameCatalogManager catalog;

    public GameCatalogController(GameCatalogManager catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/api/games")
    public List<GameCatalogManager.Entry> games() {
        return catalog.listGames();
    }
}
