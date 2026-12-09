package io.github.littlegraybigdream.casual.entity.eightball;

import java.util.List;

public record EightBallView(int version, long frame, long turnId, Stage stage, int activeSeat, int remainingMs,
                            boolean opening, double aimDeg, List<Group> groups, Integer winnerTeam,
                            List<BallView> balls, ShotResult lastResult) {
    public enum Stage { AIMING, BALL_IN_HAND, ROLLING, FINISHED }
    public enum Outcome { CONTINUE, PASS, FOUL, RERACK, RERACK_FOUL, WIN, LOSS }
    public enum Foul { NO_CONTACT, SCRATCH, WRONG_FIRST_BALL, ILLEGAL_BREAK, NO_RAIL, SHOT_CLOCK }
    public enum Group {
        OPEN, SOLIDS, STRIPES;

        public static final int CUE_BALL = 0;
        public static final int EIGHT_BALL = 8;
        public static final int LAST_OBJECT_BALL = 15;

        public boolean owns(int ball) {
            return this == SOLIDS && CUE_BALL < ball && ball < EIGHT_BALL
                    || this == STRIPES && EIGHT_BALL < ball && ball <= LAST_OBJECT_BALL;
        }

        public Group opposite() {
            return this == SOLIDS ? STRIPES : SOLIDS;
        }
    }
    public record BallView(int id, double x, double y, boolean pocketed) {}
    public record ShotResult(long turnId, int seat, Outcome outcome, Foul foul, Integer firstContact,
                             List<Integer> pocketed) {}
}
