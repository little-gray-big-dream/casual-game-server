package io.github.littlegraybigdream.casual.entity.eightball;

import rtg.game.RuleViolation;

public enum EightBallError {
    NOT_YOUR_TURN, STALE_TURN, INVALID_PLACEMENT, BAD_ACTION, WRONG_STAGE;

    public RuleViolation violation() {
        return new RuleViolation(name());
    }
}
