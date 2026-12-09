package io.github.littlegraybigdream.casual.config.eightball;

import io.github.littlegraybigdream.casual.entity.eightball.EightBallView.Group;
import java.util.HashSet;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("games.eight-ball")
public record EightBallSettings(int turnMillis, int frameMillis, Table table) {
    public EightBallSettings {
        if (frameMillis <= 0 || turnMillis < frameMillis || table == null) {
            throw new IllegalArgumentException("games.eight-ball requires a table and a positive frame and turn duration");
        }
    }

    public record Table(int width, int height, int radius, int pocketRadius, double rackGap,
                        int stepsPerFrame, double maxSpeed, double deceleration, double cushionRestitution,
                        double collisionRestitution, List<Integer> rack) {
        public Table {
            if (radius <= 0 || pocketRadius <= radius || height <= 2 * pocketRadius || width <= 4 * pocketRadius
                    || !(rackGap >= 0) || !Double.isFinite(rackGap) || stepsPerFrame <= 0
                    || !(maxSpeed > 0) || !Double.isFinite(maxSpeed) || !(deceleration > 0) || !Double.isFinite(deceleration)
                    || !(cushionRestitution > 0 && cushionRestitution <= 1)
                    || !(collisionRestitution > 0 && collisionRestitution <= 1)) {
                throw new IllegalArgumentException("Invalid games.eight-ball.table geometry or physics");
            }
            if (rack == null || rack.size() != Group.LAST_OBJECT_BALL || new HashSet<>(rack).size() != rack.size()
                    || rack.stream().anyMatch(id -> id == null || id <= Group.CUE_BALL || id > Group.LAST_OBJECT_BALL)) {
                throw new IllegalArgumentException("games.eight-ball.table.rack must contain every object ball exactly once");
            }
            rack = List.copyOf(rack);
        }
    }
}
