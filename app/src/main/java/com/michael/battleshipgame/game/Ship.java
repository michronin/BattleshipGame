package com.michael.battleshipgame.game;

import java.util.ArrayList;
import java.util.List;

/** A named ship and the cells it occupies on a {@link Board}. */
public class Ship {
    private final String name;

    private final int size;
    private final List<Cell> cells;

    /** Creates an unplaced ship definition instance. */
    public Ship(String name, int size) {
        this.name = name;
        this.size = size;
        this.cells = new ArrayList<>();
    }

    /** Returns the display and serialization name. */
    public String getName() {
        return name;
    }

    /** Returns the number of cells this ship should occupy. */
    public int getSize() {
        return size;
    }

    /** Returns the cells assigned during board placement. */
    public List<Cell> getCells() {
        return cells;
    }

    /** Adds a cell once and establishes this ship as its owner. */
    public void addCell(Cell cell) {
        if (cell == null || cells.contains(cell)) {
            return;
        }

        cells.add(cell);
        cell.setShip(this);
    }

    /** Returns true when every occupied cell has been shot. */
    public boolean isDestroyed() {
        for (Cell cell : cells) {
            if (!cell.isShot()) {
                return false;
            }
        }

        return true;
    }
}