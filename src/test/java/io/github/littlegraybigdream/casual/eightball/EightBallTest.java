package io.github.littlegraybigdream.casual.eightball;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import rtg.game.RuleViolation;
import static io.github.littlegraybigdream.casual.eightball.EightBallRules.Group;
import static io.github.littlegraybigdream.casual.eightball.EightBallRules.Outcome;
import static org.assertj.core.api.Assertions.*;

class EightBallTest {
    @ParameterizedTest
    @CsvSource({
        "true,  OPEN,    false, 1, 8,       RERACK,      OPEN",
        "true,  OPEN,    false, 1, 8/0,     RERACK_FOUL, OPEN",
        "true,  OPEN,    false, 1, 10,      CONTINUE,    OPEN",
        "false, OPEN,    false, 2, 11/1,    CONTINUE,    STRIPES",
        "false, OPEN,    false, 8, 2,       FOUL,        OPEN",
        "false, SOLIDS,  false, 3, 11,      PASS,        SOLIDS",
        "false, STRIPES, false, 7, 11,      FOUL,        STRIPES",
        "false, SOLIDS,  false, 1, 1/8,     LOSS,        SOLIDS",
        "false, SOLIDS,  true,  8, 8,       WIN,         SOLIDS",
        "false, STRIPES, true,  8, 0/8,     LOSS,        STRIPES",
        "false, OPEN,    false, 2, 8,       LOSS,        OPEN"
    })
    void rulesUseTheTargetAtTheStartOfTheShot(boolean opening, Group group, boolean onEight,
            int first, String pocketed, Outcome outcome, Group assigned) {
        var shot = new PoolTable.Shot();
        shot.firstContact = first;
        for (var ball : pocketed.split("/")) shot.pocketed.add(Integer.parseInt(ball));
        var decision = EightBallRules.decide(opening, group, onEight, shot);
        assertThat(decision.outcome()).isEqualTo(outcome);
        assertThat(decision.group()).isEqualTo(assigned);
    }

    @Test void railRequirementCountsDistinctObjectBallsOnBreak() {
        var shot = new PoolTable.Shot();
        shot.firstContact = 1;
        assertThat(EightBallRules.decide(false, Group.OPEN, false, shot).foul()).isEqualTo("NO_RAIL");
        shot.railAfterContact = true;
        shot.objectRails.set(1, 4);
        assertThat(EightBallRules.decide(true, Group.OPEN, false, shot).foul()).isEqualTo("ILLEGAL_BREAK");
        shot.objectRails.set(4);
        assertThat(EightBallRules.decide(true, Group.OPEN, false, shot).outcome()).isEqualTo(Outcome.PASS);
    }

    @Test void aPhysicalBreakContactsTheRackAndEventuallyStops() {
        var table = new PoolTable();
        var before = table.view();
        var shot = new PoolTable.Shot();
        table.strike(0, 1);
        int frames = 0;
        while (!table.advance(shot) && ++frames < 120) { /* advance until rest */ }
        assertThat(frames).isBetween(1, 119);
        assertThat(shot.firstContact).isEqualTo(1);
        assertThat(table.view().get(1)).isNotEqualTo(before.get(1));
        var stopped = table.view();
        assertThat(table.advance(shot)).isTrue();
        assertThat(table.view()).isEqualTo(stopped);
    }

    @Test void cueScratchIsDetectedAndPlacementRequiresFreeCloth() {
        var table = new PoolTable();
        var shot = new PoolTable.Shot();
        table.strike(225, 0.75);
        for (int i = 0; i < 120 && !table.advance(shot); i++) { /* advance until rest */ }
        assertThat(shot.pocketed).containsExactly(0);
        assertThat(table.placeCue(11, 11)).isFalse();
        assertThat(table.placeCue(750, 250)).isFalse();
        assertThat(table.placeCue(200, 250)).isTrue();
        assertThat(table.view().getFirst().pocketed()).isFalse();
    }

    @Test void doublesCyclesPlayersAndRejectsStaleShotsAndTimeoutsDuringPlacement() {
        var game = new EightBallGame();
        game.start(List.of(0, 1, 2, 3));
        var action = JsonNodeFactory.instance.objectNode().put("type", "shoot").put("angleDeg", 0)
                .put("power", 0.01).put("turnId", 1);
        assertThatThrownBy(() -> game.input(1, action)).isInstanceOf(RuleViolation.class)
                .hasMessage("NOT_YOUR_TURN");
        game.input(0, action);
        assertThatThrownBy(() -> game.input(0, action)).hasMessage("WRONG_STAGE");
        game.tick();
        assertThat(game.view(0).activeSeat()).isEqualTo(1);
        assertThat(game.view(0).lastResult().foul()).isEqualTo("NO_CONTACT");
        assertThatThrownBy(() -> game.input(1, action)).hasMessage("STALE_TURN");
        for (int i = 0; i < EightBallGame.TURN_MS / PoolTable.FRAME_MS; i++) game.tick();
        assertThat(game.view(0).activeSeat()).isEqualTo(2);
        assertThat(game.view(0).lastResult().foul()).isEqualTo("SHOT_CLOCK");
        assertThat(game.view(0).stage()).isEqualTo(EightBallGame.Stage.BALL_IN_HAND);
    }

    @Test void doublesBreakPotRotatesToPartnerAndEarlyEightFinishesTheMatch() {
        var game = new EightBallGame();
        game.start(List.of(0, 1, 2, 3));
        var shot = JsonNodeFactory.instance.objectNode().put("type", "shoot").put("angleDeg", 356.02)
                .put("power", 1).put("turnId", 1);
        game.input(0, shot);
        rollUntilStopped(game);
        assertThat(game.view(0).lastResult().pocketed()).contains(3);
        assertThat(game.view(0).activeSeat()).isEqualTo(2);
        assertThat(game.view(0).groups()).containsExactly(Group.OPEN, Group.OPEN);
        for (int i = 0; i < EightBallGame.TURN_MS / PoolTable.FRAME_MS; i++) game.tick();
        assertThat(game.view(0).activeSeat()).isEqualTo(1);
        // Line the cue ball up behind the eight, aiming at the bottom middle pocket.
        var eight = game.view(0).balls().get(8);
        double dx = PoolTable.WIDTH / 2.0 - eight.x(), dy = PoolTable.HEIGHT - eight.y();
        double distance = Math.hypot(dx, dy);
        game.input(1, JsonNodeFactory.instance.objectNode().put("type", "placeCue").put("turnId", 3)
                .put("x", eight.x() - 33 * dx / distance).put("y", eight.y() - 33 * dy / distance));
        game.input(1, shot.put("turnId", 3).put("angleDeg", Math.toDegrees(Math.atan2(dy, dx))).put("power", 0.75));
        rollUntilStopped(game);
        assertThat(game.finished()).isTrue();
        assertThat(game.view(0).winnerTeam()).isZero();
        assertThat(game.view(0).lastResult().pocketed()).contains(8);
        assertThat(game.view(0).lastResult().outcome()).isEqualTo(Outcome.LOSS);
    }

    private static void rollUntilStopped(EightBallGame game) {
        for (int i = 0; i < 150 && game.view(0).stage() == EightBallGame.Stage.ROLLING; i++) game.tick();
        assertThat(game.view(0).stage()).isNotEqualTo(EightBallGame.Stage.ROLLING);
    }
}
