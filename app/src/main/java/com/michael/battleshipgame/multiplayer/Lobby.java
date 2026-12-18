package com.michael.battleshipgame.multiplayer;

/**
 * Public lobby metadata. It intentionally contains no board or ship data.
 *
 * <p>The no-argument constructor and mutable fields are required by Firebase
 * deserialization.</p>
 */
public class Lobby {
    public String id;
    public String hostId;
    public String status;
    public String startingPlayerId;
    public long createdAt;

    /** Required by Firebase's object mapper. */
    public Lobby() {
    }

    /** Creates the initial waiting lobby record. */
    public Lobby(String id, String hostId, String status, long createdAt) {
        this.id = id;
        this.hostId = hostId;
        this.status = status;
        this.createdAt = createdAt;
    }
}
