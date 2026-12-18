package com.michael.battleshipgame.game;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Covers fleet serialization round trips and rollback behavior. */
public class FleetCodecTest {
    /** Encoded origins and orientations reconstruct an equivalent fleet. */
    @Test
    public void encodedFleetCanBeLoadedAgain() {
        Board source = new Board();
        assertTrue(source.addShip(new Ship("Carrier", 5), 0, 0, true));
        assertTrue(source.addShip(new Ship("Battleship", 4), 2, 0, true));

        Board target = new Board();
        List<String> encoded = FleetCodec.encode(source);

        assertFalse(encoded.isEmpty());
        assertTrue(FleetCodec.decodeInto(target, encoded, 2));
        assertEquals(2, target.getShips().size());
        assertTrue(target.hasShip(0, 0));
        assertTrue(target.hasShip(2, 3));
    }

    /** A malformed record leaves the destination board empty. */
    @Test
    public void malformedFleetDoesNotRemainOnBoard() {
        Board board = new Board();

        assertFalse(FleetCodec.decodeInto(
                board,
                java.util.Collections.singletonList("bad"),
                1));
        assertTrue(board.getShips().isEmpty());
    }
}
