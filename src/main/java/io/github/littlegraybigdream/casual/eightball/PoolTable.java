package io.github.littlegraybigdream.casual.eightball;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;

/** Top-down table. All distances use the same units as the wire protocol. */
final class PoolTable {
    static final int WIDTH = 1000, HEIGHT = 500, RADIUS = 11, POCKET_RADIUS = 23;
    static final int FRAME_MS = 100;
    private static final int STEPS_PER_FRAME = 24;
    private static final double DT = FRAME_MS / (1000.0 * STEPS_PER_FRAME);
    private static final double MAX_SPEED = 1400, DECELERATION = 180;
    private static final int[] RACK = {1, 10, 3, 6, 8, 14, 11, 2, 13, 4, 7, 12, 5, 15, 9};

    record BallView(int id, double x, double y, boolean pocketed) {}

    static final class Shot {
        int firstContact = -1;
        boolean railAfterContact;
        final BitSet objectRails = new BitSet(16);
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

    private final Ball[] balls = new Ball[16];

    PoolTable() {
        balls[0] = new Ball(0, 250, HEIGHT / 2.0);
        int index = 0;
        for (int row = 0; row < 5; row++) {
            for (int col = 0; col <= row; col++) {
                int id = RACK[index++];
                balls[id] = new Ball(id, 750 + row * (RADIUS + 0.02) * Math.sqrt(3),
                        HEIGHT / 2.0 + (2 * col - row) * (RADIUS + 0.02));
            }
        }
    }

    List<BallView> view() {
        return Arrays.stream(balls).map(Ball::view).toList();
    }

    boolean groupCleared(EightBallRules.Group group) {
        return group != EightBallRules.Group.OPEN && Arrays.stream(balls)
                .noneMatch(ball -> !ball.pocketed && group.owns(ball.id));
    }

    private static boolean inPocket(double x, double y) {
        // The nearest of the three pocket columns, on the nearer long rail.
        double dx = x - Math.round(x / (WIDTH / 2.0)) * (WIDTH / 2.0);
        double dy = Math.min(y, HEIGHT - y);
        return dx * dx + dy * dy <= POCKET_RADIUS * POCKET_RADIUS;
    }

    boolean placeCue(double x, double y) {
        if (x < RADIUS || x > WIDTH - RADIUS || y < RADIUS || y > HEIGHT - RADIUS || inPocket(x, y)) {
            return false;
        }
        for (Ball ball : balls) {
            if (ball.id != 0 && !ball.pocketed && Math.hypot(ball.x - x, ball.y - y) < 2 * RADIUS) return false;
        }
        balls[0] = new Ball(0, x, y);
        return true;
    }

    void strike(double degrees, double power) {
        double angle = Math.toRadians(degrees);
        balls[0].vx = MAX_SPEED * power * Math.cos(angle);
        balls[0].vy = MAX_SPEED * power * Math.sin(angle);
    }

    /** Advances one network frame, returning true once every ball has stopped. */
    boolean advance(Shot shot) {
        for (int step = 0; step < STEPS_PER_FRAME; step++) {
            for (Ball ball : balls) {
                if (ball.pocketed) continue;
                ball.x += ball.vx * DT;
                ball.y += ball.vy * DT;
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
                double remaining = Math.max(0, speed - DECELERATION * DT);
                ball.vx *= remaining / speed;
                ball.vy *= remaining / speed;
                moving |= remaining > 0;
            }
            if (!moving) return true;
        }
        return false;
    }

    private static void cushion(Ball b, Shot shot) {
        boolean hitX = b.x <= RADIUS && b.vx < 0 || b.x >= WIDTH - RADIUS && b.vx > 0;
        boolean hitY = b.y <= RADIUS && b.vy < 0 || b.y >= HEIGHT - RADIUS && b.vy > 0;
        b.x = Math.clamp(b.x, RADIUS, WIDTH - RADIUS);
        b.y = Math.clamp(b.y, RADIUS, HEIGHT - RADIUS);
        if (hitX) b.vx *= -0.84;
        if (hitY) b.vy *= -0.84;
        if ((hitX || hitY) && shot.firstContact >= 0) {
            shot.railAfterContact = true;
            if (b.id != 0) shot.objectRails.set(b.id);
        }
    }

    private static void collide(Ball a, Ball b, Shot shot) {
        double dx = b.x - a.x, dy = b.y - a.y;
        double squared = dx * dx + dy * dy;
        if (squared >= 4 * RADIUS * RADIUS) return;
        double distance = Math.sqrt(squared);
        double nx = distance == 0 ? 1 : dx / distance;
        double ny = distance == 0 ? 0 : dy / distance;
        double overlap = (2 * RADIUS - distance) / 2;
        a.x -= nx * overlap;
        a.y -= ny * overlap;
        b.x += nx * overlap;
        b.y += ny * overlap;
        double closingSpeed = (a.vx - b.vx) * nx + (a.vy - b.vy) * ny;
        if (closingSpeed <= 0) return;
        if (a.id == 0 && shot.firstContact < 0) shot.firstContact = b.id;
        double impulse = 0.98 * closingSpeed;
        a.vx -= impulse * nx;
        a.vy -= impulse * ny;
        b.vx += impulse * nx;
        b.vy += impulse * ny;
    }
}
