package io.github.littlegraybigdream.casual.eightball;

final class EightBallRules {
    enum Group {
        OPEN, SOLIDS, STRIPES;

        boolean owns(int ball) {
            return this == SOLIDS && ball >= 1 && ball <= 7 || this == STRIPES && ball >= 9 && ball <= 15;
        }

        Group opposite() {
            return this == SOLIDS ? STRIPES : SOLIDS;
        }
    }

    enum Outcome { CONTINUE, PASS, FOUL, RERACK, RERACK_FOUL, WIN, LOSS }
    record Decision(Outcome outcome, String foul, Group group) {}

    static Decision decide(boolean opening, Group group, boolean onEight, PoolTable.Shot shot) {
        String foul = foul(opening, group, onEight, shot);
        if (shot.pocketed.contains(8)) {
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

    private static String foul(boolean opening, Group group, boolean onEight, PoolTable.Shot shot) {
        if (shot.pocketed.contains(0)) return "SCRATCH";
        if (shot.firstContact < 0) return "NO_CONTACT";
        if (!opening) {
            boolean legal = onEight ? shot.firstContact == 8
                    : group == Group.OPEN ? shot.firstContact != 8 : group.owns(shot.firstContact);
            if (!legal) return "WRONG_FIRST_BALL";
        }
        if (shot.pocketed.isEmpty()) {
            if (opening && shot.objectRails.cardinality() < 4) return "ILLEGAL_BREAK";
            if (!shot.railAfterContact) return "NO_RAIL";
        }
        return null;
    }
}
