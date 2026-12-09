package io.github.littlegraybigdream.casual.dao;

import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Repository;
import rtg.game.GameType;

@Repository
public class GameTypeDao {
    private final List<GameType> types;

    public GameTypeDao(List<GameType> registeredTypes) {
        types = registeredTypes.stream().sorted(Comparator.comparing(GameType::id)).toList();
    }

    public List<GameType> findAll() {
        return types;
    }
}
