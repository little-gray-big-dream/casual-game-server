package io.github.littlegraybigdream.casual.eightball;

import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import rtg.game.Game;
import rtg.game.RuleViolation;
import static io.github.littlegraybigdream.casual.eightball.EightBallRules.Group;
import static io.github.littlegraybigdream.casual.eightball.EightBallRules.Outcome;

final class EightBallGame implements Game.Timed {
    static final int TURN_MS = 30_000;
    enum Stage { AIMING, BALL_IN_HAND, ROLLING, FINISHED }
    record ShotResult(long turnId, int seat, Outcome outcome, String foul, Integer firstContact,
                      List<Integer> pocketed) {}
    record View(int version, long frame, long turnId, Stage stage, int activeSeat, int remainingMs,
                boolean opening, double aimDeg, List<Group> groups, Integer winnerTeam,
                List<PoolTable.BallView> balls, ShotResult lastResult) {}

    private final Group[] groups = {Group.OPEN, Group.OPEN};
    private final int[] nextSeat = {0, 1};
    private PoolTable table = new PoolTable();
    private int seatCount, activeSeat;
    private long frame, turnId = 1;
    private int remainingMs = TURN_MS;
    private Stage stage = Stage.AIMING;
    private boolean opening = true, onEightAtStrike;
    private double aimDeg;
    private PoolTable.Shot shot;
    private ShotResult lastResult;
    private Integer winnerTeam;

    @Override public void start(List<Integer> seats) {
        seatCount = seats.size();
    }

    @Override public void input(int seat, ObjectNode action) {
        if (seat != activeSeat) throw new RuleViolation("NOT_YOUR_TURN");
        if (!action.path("turnId").isIntegralNumber() || !action.path("turnId").canConvertToLong()
                || action.path("turnId").longValue() != turnId) throw new RuleViolation("STALE_TURN");
        switch (action.path("type").asText("")) {
            case "placeCue" -> {
                require(Stage.BALL_IN_HAND);
                if (!table.placeCue(number(action, "x"), number(action, "y"))) {
                    throw new RuleViolation("INVALID_PLACEMENT");
                }
                stage = Stage.AIMING;
            }
            case "aim" -> {
                require(Stage.AIMING);
                aimDeg = angle(action);
            }
            case "shoot" -> {
                require(Stage.AIMING);
                double direction = angle(action);
                double power = number(action, "power");
                if (power < 0.01 || power > 1) throw new RuleViolation("BAD_ACTION");
                aimDeg = direction;
                onEightAtStrike = table.groupCleared(groups[activeSeat % 2]);
                shot = new PoolTable.Shot();
                table.strike(direction, power);
                stage = Stage.ROLLING;
                remainingMs = 0;
            }
            default -> throw new RuleViolation("BAD_ACTION");
        }
    }

    private void require(Stage expected) {
        if (stage != expected) throw new RuleViolation("WRONG_STAGE");
    }

    private static double number(ObjectNode action, String name) {
        var value = action.path(name);
        if (!value.isNumber() || !Double.isFinite(value.asDouble())) throw new RuleViolation("BAD_ACTION");
        return value.asDouble();
    }

    private static double angle(ObjectNode action) {
        double degrees = number(action, "angleDeg");
        if (degrees < 0 || degrees >= 360) throw new RuleViolation("BAD_ACTION");
        return degrees;
    }

    @Override public void tick() {
        frame++;
        if (stage == Stage.ROLLING) {
            if (table.advance(shot)) settle();
        } else if (!finished()) {
            remainingMs -= PoolTable.FRAME_MS;
            if (remainingMs <= 0) {
                lastResult = new ShotResult(turnId, activeSeat, Outcome.FOUL, "SHOT_CLOCK", null, List.of());
                nextTurn(1 - activeSeat % 2, Stage.BALL_IN_HAND);
            }
        }
    }

    private void settle() {
        int team = activeSeat % 2;
        var decision = EightBallRules.decide(opening, groups[team], onEightAtStrike, shot);
        lastResult = new ShotResult(turnId, activeSeat, decision.outcome(), decision.foul(),
                shot.firstContact < 0 ? null : shot.firstContact, List.copyOf(shot.pocketed));
        shot = null;
        opening = false;
        if (decision.group() != Group.OPEN) {
            groups[team] = decision.group();
            groups[1 - team] = decision.group().opposite();
        }
        switch (decision.outcome()) {
            case CONTINUE -> nextTurn(team, Stage.AIMING);
            case PASS -> nextTurn(1 - team, Stage.AIMING);
            case FOUL -> nextTurn(1 - team, Stage.BALL_IN_HAND);
            case RERACK, RERACK_FOUL -> {
                opening = true;
                table = new PoolTable();
                nextTurn(decision.outcome() == Outcome.RERACK ? team : 1 - team, Stage.AIMING);
            }
            case WIN, LOSS -> {
                winnerTeam = decision.outcome() == Outcome.WIN ? team : 1 - team;
                stage = Stage.FINISHED;
            }
        }
    }

    private void nextTurn(int team, Stage nextStage) {
        nextSeat[activeSeat % 2] = (activeSeat + 2) % seatCount;
        activeSeat = nextSeat[team];
        turnId++;
        remainingMs = TURN_MS;
        aimDeg = 0;
        stage = nextStage;
    }

    @Override public View view(int seat) {
        return new View(1, frame, turnId, stage, activeSeat, remainingMs, opening, aimDeg,
                List.of(groups[0], groups[1]), winnerTeam, table.view(), lastResult);
    }

    @Override public boolean finished() {
        return stage == Stage.FINISHED;
    }
}
