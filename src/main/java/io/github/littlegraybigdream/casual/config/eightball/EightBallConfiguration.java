package io.github.littlegraybigdream.casual.config.eightball;

import io.github.littlegraybigdream.casual.controller.eightball.EightBallController;
import io.github.littlegraybigdream.casual.entity.eightball.EightBallMode;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import rtg.game.GameFamily;
import rtg.game.GameType;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(EightBallSettings.class)
class EightBallConfiguration {
    @Bean
    GameType eightBallSingles(EightBallSettings settings) {
        return gameType(EightBallMode.SINGLES, settings);
    }

    @Bean
    GameType eightBallDoubles(EightBallSettings settings) {
        return gameType(EightBallMode.DOUBLES, settings);
    }

    private GameType gameType(EightBallMode mode, EightBallSettings settings) {
        return new GameType(mode.gameId(), mode.seats(), () -> new EightBallController(settings),
                mode.seats(), false, GameFamily.CUSTOM, settings.frameMillis());
    }
}
