package com.maple.game.casual.manager;

import com.maple.game.casual.dao.GameTypeDao;
import java.util.List;
import org.springframework.stereotype.Service;
import com.maple.rtg.game.GameFamily;

@Service
public class GameCatalogManager {
    public record Entry(String gameId, GameFamily family, int minSeats, int maxSeats) {}

    private final GameTypeDao gameTypes;

    public GameCatalogManager(GameTypeDao gameTypes) {
        this.gameTypes = gameTypes;
    }

    public List<Entry> listGames() {
        return gameTypes.findAll().stream()
                .map(type -> new Entry(type.id(), type.family(), type.minimumSeats(), type.seats()))
                .toList();
    }
}
