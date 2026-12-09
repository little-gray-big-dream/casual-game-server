package io.github.littlegraybigdream.casual.eightball;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import rtg.game.GameFamily;
import rtg.game.GameType;

@Configuration(proxyBeanMethods = false)
class EightBallConfiguration {
    @Bean
    GameType eightBallSingles() {
        return gameType("eight-ball-1v1", 2);
    }

    @Bean
    GameType eightBallDoubles() {
        return gameType("eight-ball-2v2", 4);
    }

    private GameType gameType(String id, int seats) {
        return new GameType(id, seats, EightBallGame::new, seats, false, GameFamily.CUSTOM, PoolTable.FRAME_MS);
    }
}
