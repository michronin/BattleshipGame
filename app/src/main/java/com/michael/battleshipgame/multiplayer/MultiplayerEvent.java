package com.michael.battleshipgame.multiplayer;

/**
 * A server-synchronized action in a multiplayer match.
 *
 * <p>Fields remain public because Firebase's object mapper constructs this
 * transport DTO directly; domain validation happens after deserialization.</p>
 */
public class MultiplayerEvent {
    /** Wire-level actions exchanged through the lobby event stream. */
    public enum Type {
        PLAYER_READY,
        SHOT,
        SHOT_RESULT,
        MATCH_FINISHED,
        REMATCH_READY,
        PLAYER_LEFT
    }

    public String eventId;
    public String playerId;
    public int row;
    public int column;
    public String result;
    public Type type;
    public long timestamp;

    /** Required by Firebase's no-argument object mapper. */
    public MultiplayerEvent() {
    }

    /** Creates a new event with a unique timestamped transport identity. */
    public MultiplayerEvent(String eventId, String playerId, Type type,
                            int row, int column) {
        this.eventId = eventId;
        this.playerId = playerId;
        this.type = type;
        this.row = row;
        this.column = column;
        this.timestamp = System.currentTimeMillis();
    }
}
