package com.michael.battleshipgame.game;

/** Pure placement rules shared by the UI controller and tests. */
public final class PlacementRules {
    private PlacementRules() {
    }

    /** Delegates placement validation to the board without mutation. */
    public static boolean canPlace(Board board, int size, int row, int column,
                                   boolean horizontal) {
        return board != null && board.canPlaceShip(size, row, column, horizontal);
    }

    /** Tests whether a board contains the required number of ships. */
    public static boolean isComplete(Board board, int expectedShips) {
        return board != null && board.allShipsPlaced(expectedShips);
    }
}
