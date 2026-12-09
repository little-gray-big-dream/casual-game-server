package io.github.littlegraybigdream.casual.manager.eightball;

import io.github.littlegraybigdream.casual.entity.eightball.EightBallView.Group;
import io.github.littlegraybigdream.casual.entity.eightball.EightBallView.Foul;
import static io.github.littlegraybigdream.casual.entity.eightball.EightBallView.Group.CUE_BALL;
import static io.github.littlegraybigdream.casual.entity.eightball.EightBallView.Group.EIGHT_BALL;
import io.github.littlegraybigdream.casual.entity.eightball.EightBallView.Outcome;

final class EightBallRules {
    private static final int MIN_BREAK_RAIL_BALLS = 4;

    record Decision(Outcome outcome, Foul foul, Group group) {}

    static Decision decide(boolean opening, Group group, boolean onEight, PoolTable.Shot shot) {
        Foul foul = foul(opening, group, onEight, shot);
        if (shot.pocketed.contains(EIGHT_BALL)) {
            if (opening) return new Decision(foul == null ? Outcome.RERACK : Outcome.RERACK_FOUL, foul, group);
            return new Decision(onEight && foul == null ? Outcome.WIN : Outcome.LOSS, foul, group);
        }
        if (foul != null) return new Decision(Outcome.FOUL, foul, group);
        if (opening) return new Decision(shot.pocketed.isEmpty() ? Outcome.PASS : Outcome.CONTINUE, null, group);
        if (group == Group.OPEN && !shot.pocketed.isEmpty()) {
            group = Group.SOLIDS.owns(shot.pocketed.getFirst()) ? Group.SOLIDS : Group.STRIPES;
        }
        boolean scored = shot.pocketed.stream().anyMatch(group::owns);
        return new Decision(scored ? Outcome.CONTINUE : Outcome.PASS, null, group);
    }

    private static Foul foul(boolean opening, Group group, boolean onEight, PoolTable.Shot shot) {
        if (shot.pocketed.contains(CUE_BALL)) return Foul.SCRATCH;
        if (shot.firstContact < 0) return Foul.NO_CONTACT;
        if (!opening) {
            boolean legal = onEight ? shot.firstContact == EIGHT_BALL
                    : group == Group.OPEN ? shot.firstContact != EIGHT_BALL : group.owns(shot.firstContact);
            if (!legal) return Foul.WRONG_FIRST_BALL;
        }
        if (shot.pocketed.isEmpty()) {
            if (opening && shot.objectRails.cardinality() < MIN_BREAK_RAIL_BALLS) return Foul.ILLEGAL_BREAK;
            if (!shot.railAfterContact) return Foul.NO_RAIL;
        }
        return null;
    }
}
