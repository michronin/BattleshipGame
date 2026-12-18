package com.michael.battleshipgame.multiplayer;

import com.google.firebase.database.DataSnapshot;

import java.util.ArrayList;
import java.util.List;

/** Maps the public fleet portion of a Firebase player snapshot. */
public final class FirebaseFleetReader {
    private FirebaseFleetReader() {
    }

    /** Reads only the other player's public fleet records from a snapshot. */
    public static List<String> readOpponentFleet(DataSnapshot players,
                                                  String localPlayerId) {
        for (DataSnapshot player : players.getChildren()) {
            if (localPlayerId != null && localPlayerId.equals(player.getKey())) {
                continue;
            }
            DataSnapshot fleetSnapshot = player.child("public").child("fleet");
            if (!fleetSnapshot.exists()) {
                continue;
            }
            List<String> fleet = new ArrayList<>();
            for (DataSnapshot ship : fleetSnapshot.getChildren()) {
                String encoded = ship.getValue(String.class);
                if (encoded != null) {
                    fleet.add(encoded);
                }
            }
            if (!fleet.isEmpty()) {
                return fleet;
            }
        }
        return new ArrayList<>();
    }
}
