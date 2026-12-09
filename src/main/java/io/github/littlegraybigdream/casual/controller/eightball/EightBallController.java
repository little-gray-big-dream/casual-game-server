package io.github.littlegraybigdream.casual.controller.eightball;

import com.fasterxml.jackson.databind.node.ObjectNode;
import io.github.littlegraybigdream.casual.config.eightball.EightBallSettings;
import io.github.littlegraybigdream.casual.entity.eightball.EightBallError;
import io.github.littlegraybigdream.casual.entity.eightball.EightBallView;
import io.github.littlegraybigdream.casual.entity.eightball.EightBallView.Stage;
import io.github.littlegraybigdream.casual.manager.eightball.EightBallManager;
import java.util.List;
import rtg.game.Game;

/** A room creates one controller and one manager for its entire match. */
public final class EightBallController implements Game.Timed {
    private enum Action {
        PLACE_CUE("placeCue", Stage.BALL_IN_HAND), AIM("aim", Stage.AIMING), SHOOT("shoot", Stage.AIMING);

        private final String wireName;
        private final Stage stage;

        Action(String wireName, Stage stage) {
            this.wireName = wireName;
            this.stage = stage;
        }

        static Action parse(String value) {
            for (Action action : values()) {
                if (action.wireName.equals(value)) return action;
            }
            throw EightBallError.BAD_ACTION.violation();
        }
    }

    private final EightBallManager match;

    public EightBallController(EightBallSettings settings) {
        match = new EightBallManager(settings);
    }

    @Override public void start(List<Integer> seats) {
        match.start(seats.size());
    }

    @Override public void input(int seat, ObjectNode request) {
        var turnId = request.path("turnId");
        match.checkTurn(seat, turnId.isIntegralNumber() && turnId.canConvertToLong() ? turnId.longValue() : null);
        var action = Action.parse(request.path("type").asText(""));
        match.checkStage(action.stage);
        switch (action) {
            case PLACE_CUE -> match.placeCue(number(request, "x"), number(request, "y"));
            case AIM -> match.aim(number(request, "angleDeg"));
            case SHOOT -> match.shoot(number(request, "angleDeg"), number(request, "power"));
        }
    }

    private static double number(ObjectNode request, String key) {
        var value = request.path(key);
        if (!value.isNumber() || !Double.isFinite(value.asDouble())) throw EightBallError.BAD_ACTION.violation();
        return value.asDouble();
    }

    @Override public void tick() { match.tick(); }
    @Override public EightBallView view(int seat) { return match.view(); }
    @Override public boolean finished() { return match.finished(); }
}
