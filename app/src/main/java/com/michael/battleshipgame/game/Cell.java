package com.michael.battleshipgame.game;

/** Mutable board coordinate holding optional ship ownership and shot state. */
public class Cell {

    private final int row;
    private final int column;

    private Ship ship;
    private boolean shot;

    /** Creates a coordinate with no ship and no shot recorded. */
    public Cell(int row, int column) {
        this.row = row;
        this.column = column;
        this.ship = null;
        this.shot = false;
    }

    /** Returns this cell's zero-based row. */
    public int getRow() {
        return row;
    }

    /** Returns this cell's zero-based column. */
    public int getColumn() {
        return column;
    }

    /** Returns the ship occupying this cell, or {@code null}. */
    public Ship getShip() {
        return ship;
    }

    /** Sets the owning ship while a board placement is being built. */
    public void setShip(Ship ship) {
        this.ship = ship;
    }

    /** Returns whether a ship occupies this cell. */
    public boolean hasShip() {
        return ship != null;
    }

    /** Returns whether this cell has already been targeted. */
    public boolean isShot() {
        return shot;
    }

    /** Records a shot; callers validate bounds and duplicate shots. */
    public void shoot() {
        shot = true;
    }
}