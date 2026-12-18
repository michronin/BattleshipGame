package com.michael.battleshipgame.multiplayer;

/** Pending private challenge addressed to one account. */
public class FriendChallenge {
    public String hostUid;
    public String lobbyId;
    public String status;
    public long createdAt;

    public FriendChallenge() {
    }

    public FriendChallenge(String hostUid, String lobbyId, long createdAt) {
        this.hostUid = hostUid;
        this.lobbyId = lobbyId;
        this.status = "PENDING";
        this.createdAt = createdAt;
    }
}
