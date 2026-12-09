package io.github.littlegraybigdream.casual.entity.eightball;

public enum EightBallMode {
    SINGLES("eight-ball-1v1", 2),
    DOUBLES("eight-ball-2v2", 4);

    private final String gameId;
    private final int seats;

    EightBallMode(String gameId, int seats) {
        this.gameId = gameId;
        this.seats = seats;
    }

    public String gameId() { return gameId; }
    public int seats() { return seats; }
}
