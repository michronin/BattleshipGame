package com.michael.battleshipgame.multiplayer;

import java.util.HashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;

/**
 * The portion of board state safe to publish to an opponent.
 *
 * <p>Ship positions never appear in this object; only public fleet
 * encodings and coordinates that have already been shot are synchronized.
 * The repository never publishes the private local {@code Board} object.</p>
 */
public class PublicBoardState {
    public boolean ready;
    public int remainingShips;
    public Map<String, String> shots = new HashMap<>();
    public List<String> fleet = new ArrayList<>();

    /** Required by Firebase's object mapper. */
    public PublicBoardState() {
    }

    /** Creates a readiness snapshot with the remaining ship count. */
    public PublicBoardState(boolean ready, int remainingShips) {
        this.ready = ready;
        this.remainingShips = remainingShips;
    }
}
