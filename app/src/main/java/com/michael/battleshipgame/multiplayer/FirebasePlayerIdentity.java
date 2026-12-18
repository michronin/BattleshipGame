package com.michael.battleshipgame.multiplayer;

import com.google.firebase.auth.FirebaseAuth;

/** Keeps Firebase identity checks out of repository operation code. */
public final class FirebasePlayerIdentity {
    private FirebasePlayerIdentity() {
    }

    /** Prevents writes from impersonating a different authenticated UID. */
    public static boolean isCurrentPlayer(String playerId) {
        return playerId != null
                && FirebaseAuth.getInstance().getCurrentUser() != null
                && playerId.equals(FirebaseAuth.getInstance().getCurrentUser().getUid());
    }
}
