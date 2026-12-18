package com.michael.battleshipgame.multiplayer;

import com.michael.battleshipgame.game.BattleshipGame;

import java.util.HashSet;
import java.util.Set;

/** Handles transport-level event identity and safe result conversion. */
public final class MultiplayerEventProcessor {
    private final Set<String> processedEventIds = new HashSet<>();

    /** Filters local events and deduplicates Firebase value-listener replay. */
    public boolean shouldProcess(MultiplayerEvent event, String localPlayerId) {
        return event != null
                && event.eventId != null
                && (localPlayerId == null || !localPlayerId.equals(event.playerId))
                && processedEventIds.add(event.eventId);
    }

    /** Converts a wire result safely, returning null for unknown values. */
    public BattleshipGame.ShotResult parseResult(String encodedResult) {
        if (encodedResult == null) {
            return null;
        }
        try {
            return BattleshipGame.ShotResult.valueOf(encodedResult);
        } catch (IllegalArgumentException error) {
            return null;
        }
    }

    /** Clears event IDs when a new match starts. */
    public void clear() {
        processedEventIds.clear();
    }
}
