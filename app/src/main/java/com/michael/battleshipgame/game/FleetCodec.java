package com.michael.battleshipgame.game;

import java.util.ArrayList;
import java.util.List;

/**
 * Converts private ship placement data to the compact representation used by
 * the multiplayer boundary.
 */
public final class FleetCodec {
    private FleetCodec() {
    }

    /** Serializes placed ships as name, size, origin, and orientation fields. */
    public static List<String> encode(Board board) {
        List<String> fleet = new ArrayList<>();
        if (board == null) {
            return fleet;
        }

        for (Ship ship : board.getShips()) {
            if (ship.getCells().isEmpty()) {
                continue;
            }
            Cell first = ship.getCells().get(0);
            boolean horizontal = ship.getCells().size() < 2
                    || ship.getCells().get(1).getRow() == first.getRow();
            fleet.add(ship.getName() + ":" + ship.getSize() + ":"
                    + first.getRow() + ":" + first.getColumn() + ":" + horizontal);
        }
        return fleet;
    }

    /**
         * Replaces a board with a validated fleet, rolling back completely if
         * any record is malformed, overlapping, or incomplete.
         */
    public static boolean decodeInto(Board board, List<String> encodedFleet,
                                     int expectedShipCount) {
        if (board == null || encodedFleet == null || encodedFleet.isEmpty()) {
            return false;
        }

        board.reset();
        for (String encoded : encodedFleet) {
            String[] parts = encoded == null ? new String[0] : encoded.split(":");
            if (parts.length != 5) {
                board.reset();
                return false;
            }
            try {
                Ship ship = new Ship(parts[0], Integer.parseInt(parts[1]));
                int row = Integer.parseInt(parts[2]);
                int column = Integer.parseInt(parts[3]);
                boolean horizontal = Boolean.parseBoolean(parts[4]);
                if (!board.addShip(ship, row, column, horizontal)) {
                    board.reset();
                    return false;
                }
            } catch (NumberFormatException error) {
                board.reset();
                return false;
            }
        }
        return board.allShipsPlaced(expectedShipCount);
    }
}
