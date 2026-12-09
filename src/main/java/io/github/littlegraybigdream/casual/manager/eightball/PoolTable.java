package io.github.littlegraybigdream.casual.manager.eightball;

import io.github.littlegraybigdream.casual.config.eightball.EightBallSettings;
import io.github.littlegraybigdream.casual.entity.eightball.EightBallView.BallView;
import io.github.littlegraybigdream.casual.entity.eightball.EightBallView.Group;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import static io.github.littlegraybigdream.casual.entity.eightball.EightBallView.Group.CUE_BALL;
import static io.github.littlegraybigdream.casual.entity.eightball.EightBallView.Group.LAST_OBJECT_BALL;

/** Top-down table. All distances use the same units as the wire protocol. */
final class PoolTable {
    private final EightBallSettings.Table geometry;
    private final double stepSeconds;

    static final class Shot {
        int firstContact = -1;
        boolean railAfterContact;
        final BitSet objectRails = new BitSet(LAST_OBJECT_BALL + 1);
        final List<Integer> pocketed = new ArrayList<>();
    }

    private static final class Ball {
        final int id;
        double x, y, vx, vy;
        boolean pocketed;

        Ball(int id, double x, double y) {
            this.id = id;
            this.x = x;
            this.y = y;
        }

        BallView view() {
            return new BallView(id, x, y, pocketed);
        }
    }

    private final Ball[] balls = new Ball[LAST_OBJECT_BALL + 1];

    PoolTable(EightBallSettings settings) {
        geometry = settings.table();
        stepSeconds = settings.frameMillis() / (double) Duration.ofSeconds(1).toMillis() / geometry.stepsPerFrame();
        double quarterWidth = geometry.width() / 4.0;
        double centerY = geometry.height() / 2.0;
        double spacing = geometry.radius() + geometry.rackGap();
        balls[CUE_BALL] = new Ball(CUE_BALL, quarterWidth, centerY);
        int index = 0;
        for (int row = 0; index < geometry.rack().size(); row++) {
            for (int col = 0; col <= row; col++) {
                int id = geometry.rack().get(index++);
                balls[id] = new Ball(id, 3 * quarterWidth + row * spacing * Math.sqrt(3),
                        centerY + (2 * col - row) * spacing);
            }
        }
    }

    List<BallView> view() {
        return Arrays.stream(balls).map(Ball::view).toList();
    }

    boolean groupCleared(Group group) {
        return group != Group.OPEN && Arrays.stream(balls)
                .noneMatch(ball -> !ball.pocketed && group.owns(ball.id));
    }

    private boolean inPocket(double x, double y) {
        // The nearest of the three pocket columns, on the nearer long rail.
        double halfWidth = geometry.width() / 2.0;
        double dx = x - Math.round(x / halfWidth) * halfWidth;
        double dy = Math.min(y, geometry.height() - y);
        return dx * dx + dy * dy <= geometry.pocketRadius() * geometry.pocketRadius();
    }

    boolean placeCue(double x, double y) {
        int radius = geometry.radius();
        if (x < radius || x > geometry.width() - radius || y < radius || y > geometry.height() - radius || inPocket(x, y)) {
            return false;
        }
        for (Ball ball : balls) {
            if (ball.id != CUE_BALL && !ball.pocketed && Math.hypot(ball.x - x, ball.y - y) < 2 * radius) return false;
        }
        balls[CUE_BALL] = new Ball(CUE_BALL, x, y);
        return true;
    }

    void strike(double degrees, double power) {
        double angle = Math.toRadians(degrees);
        balls[CUE_BALL].vx = geometry.maxSpeed() * power * Math.cos(angle);
        balls[CUE_BALL].vy = geometry.maxSpeed() * power * Math.sin(angle);
    }

    /** Advances one network frame, returning true once every ball has stopped. */
    boolean advance(Shot shot) {
        for (int step = 0; step < geometry.stepsPerFrame(); step++) {
            for (Ball ball : balls) {
                if (ball.pocketed) continue;
                ball.x += ball.vx * stepSeconds;
                ball.y += ball.vy * stepSeconds;
                if (inPocket(ball.x, ball.y)) {
                    ball.pocketed = true;
                    ball.vx = ball.vy = 0;
                    shot.pocketed.add(ball.id);
                }
            }
            for (int i = 0; i < balls.length; i++) {
                if (balls[i].pocketed) continue;
                for (int j = i + 1; j < balls.length; j++) {
                    if (!balls[j].pocketed) collide(balls[i], balls[j], shot);
                }
            }
            boolean moving = false;
            for (Ball ball : balls) {
                if (ball.pocketed) continue;
                cushion(ball, shot);
                double speed = Math.hypot(ball.vx, ball.vy);
                if (speed == 0) continue;
                double remaining = Math.max(0, speed - geometry.deceleration() * stepSeconds);
                ball.vx *= remaining / speed;
                ball.vy *= remaining / speed;
                moving |= remaining > 0;
            }
            if (!moving) return true;
        }
        return false;
    }

    private void cushion(Ball b, Shot shot) {
        boolean hitX = b.x <= geometry.radius() && b.vx < 0 || b.x >= geometry.width() - geometry.radius() && b.vx > 0;
        boolean hitY = b.y <= geometry.radius() && b.vy < 0 || b.y >= geometry.height() - geometry.radius() && b.vy > 0;
        b.x = Math.clamp(b.x, geometry.radius(), geometry.width() - geometry.radius());
        b.y = Math.clamp(b.y, geometry.radius(), geometry.height() - geometry.radius());
        if (hitX) b.vx *= -geometry.cushionRestitution();
        if (hitY) b.vy *= -geometry.cushionRestitution();
        if ((hitX || hitY) && shot.firstContact >= 0) {
            shot.railAfterContact = true;
            if (b.id != CUE_BALL) shot.objectRails.set(b.id);
        }
    }

    private void collide(Ball a, Ball b, Shot shot) {
        double dx = b.x - a.x, dy = b.y - a.y;
        double squared = dx * dx + dy * dy;
        if (squared >= 4 * geometry.radius() * geometry.radius()) return;
        double distance = Math.sqrt(squared);
        double nx = distance == 0 ? 1 : dx / distance;
        double ny = distance == 0 ? 0 : dy / distance;
        double overlap = (2 * geometry.radius() - distance) / 2;
        a.x -= nx * overlap;
        a.y -= ny * overlap;
        b.x += nx * overlap;
        b.y += ny * overlap;
        double closingSpeed = (a.vx - b.vx) * nx + (a.vy - b.vy) * ny;
        if (closingSpeed <= 0) return;
        if (a.id == CUE_BALL && shot.firstContact < 0) shot.firstContact = b.id;
        double impulse = (1 + geometry.collisionRestitution()) / 2 * closingSpeed;
        a.vx -= impulse * nx;
        a.vy -= impulse * ny;
        b.vx += impulse * nx;
        b.vy += impulse * ny;
    }
}
