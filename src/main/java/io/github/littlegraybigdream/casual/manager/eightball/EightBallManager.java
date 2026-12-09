package io.github.littlegraybigdream.casual.manager.eightball;

import io.github.littlegraybigdream.casual.config.eightball.EightBallSettings;
import io.github.littlegraybigdream.casual.entity.eightball.EightBallError;
import io.github.littlegraybigdream.casual.entity.eightball.EightBallView;
import io.github.littlegraybigdream.casual.entity.eightball.EightBallView.Foul;
import io.github.littlegraybigdream.casual.entity.eightball.EightBallView.Group;
import io.github.littlegraybigdream.casual.entity.eightball.EightBallView.Outcome;
import io.github.littlegraybigdream.casual.entity.eightball.EightBallView.ShotResult;
import io.github.littlegraybigdream.casual.entity.eightball.EightBallView.Stage;
import java.util.List;

public final class EightBallManager {
    private static final int PROTOCOL_VERSION = 1;
    private static final double FULL_CIRCLE_DEGREES = 360, MIN_POWER = 0.01, MAX_POWER = 1;
    private final EightBallSettings settings;
    private final Group[] groups = {Group.OPEN, Group.OPEN};
    private final int[] nextSeat = {0, 1};
    private PoolTable table;
    private int seatCount, activeSeat;
    private long frame, turnId = 1;
    private int remainingMs;
    private Stage stage = Stage.AIMING;
    private boolean opening = true, onEightAtStrike;
    private double aimDeg;
    private PoolTable.Shot shot;
    private ShotResult lastResult;
    private Integer winnerTeam;

    public EightBallManager(EightBallSettings settings) {
        this.settings = settings;
        table = new PoolTable(settings);
        remainingMs = settings.turnMillis();
    }

    public void start(int seats) {
        seatCount = seats;
    }

    public void checkTurn(int seat, Long requestedTurn) {
        if (seat != activeSeat) throw EightBallError.NOT_YOUR_TURN.violation();
        if (requestedTurn == null || requestedTurn != turnId) throw EightBallError.STALE_TURN.violation();
    }

    public void checkStage(Stage expected) {
        if (stage != expected) throw EightBallError.WRONG_STAGE.violation();
    }

    public void placeCue(double x, double y) {
        if (!table.placeCue(x, y)) throw EightBallError.INVALID_PLACEMENT.violation();
        stage = Stage.AIMING;
    }

    public void aim(double degrees) {
        if (!(degrees >= 0 && degrees < FULL_CIRCLE_DEGREES)) throw EightBallError.BAD_ACTION.violation();
        aimDeg = degrees;
    }

    public void shoot(double direction, double power) {
        if (!(power >= MIN_POWER && power <= MAX_POWER)) throw EightBallError.BAD_ACTION.violation();
        aim(direction);
        onEightAtStrike = table.groupCleared(groups[activeSeat % groups.length]);
        shot = new PoolTable.Shot();
        table.strike(direction, power);
        stage = Stage.ROLLING;
        remainingMs = 0;
    }

    public void tick() {
        frame++;
        if (stage == Stage.ROLLING) {
            if (table.advance(shot)) settle();
        } else if (!finished()) {
            remainingMs -= settings.frameMillis();
            if (remainingMs <= 0) {
                lastResult = new ShotResult(turnId, activeSeat, Outcome.FOUL, Foul.SHOT_CLOCK, null, List.of());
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
                table = new PoolTable(settings);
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
        remainingMs = settings.turnMillis();
        aimDeg = 0;
        stage = nextStage;
    }

    public EightBallView view() {
        return new EightBallView(PROTOCOL_VERSION, frame, turnId, stage, activeSeat, remainingMs, opening, aimDeg,
                List.of(groups[0], groups[1]), winnerTeam, table.view(), lastResult);
    }

    public boolean finished() {
        return stage == Stage.FINISHED;
    }
}
