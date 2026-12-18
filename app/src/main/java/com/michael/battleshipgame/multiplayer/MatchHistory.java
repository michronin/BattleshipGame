package com.michael.battleshipgame.multiplayer;

/** Firebase DTO for one completed multiplayer match. */
public class MatchHistory {
    public String matchId;
    public String opponentId;
    public boolean won;
    public String source;
    public long completedAt;

    public MatchHistory() {
    }

    public MatchHistory(String matchId, String opponentId, boolean won,
                        String source, long completedAt) {
        this.matchId = matchId;
        this.opponentId = opponentId;
        this.won = won;
        this.source = source;
        this.completedAt = completedAt;
    }
}
