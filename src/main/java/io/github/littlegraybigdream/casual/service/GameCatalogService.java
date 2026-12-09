package io.github.littlegraybigdream.casual.service;

import io.github.littlegraybigdream.casual.repository.GameTypeRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import rtg.game.GameFamily;

@Service
public class GameCatalogService {
    public record Entry(String gameId, GameFamily family, int minSeats, int maxSeats) {}

    private final GameTypeRepository repository;

    public GameCatalogService(GameTypeRepository repository) {
        this.repository = repository;
    }

    public List<Entry> listGames() {
        return repository.findAll().stream()
                .map(type -> new Entry(type.id(), type.family(), type.minimumSeats(), type.seats()))
                .toList();
    }
}
