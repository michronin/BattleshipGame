package com.michael.battleshipgame.game;

import java.util.ArrayList;
import java.util.List;

/**
 * Ten-by-ten board containing cells, placements, and shot state.
 *
 * <p>Ships must have an empty one-cell perimeter; checking neighboring cells
 * here keeps local placement, previews, and decoded multiplayer fleets
 * consistent.</p>
 */
public class Board {

    public static final int SIZE = 10;

    private final Cell[][] cells;
    private final List<Ship> ships;

    /** Creates an empty board with fresh cells. */
    public Board() {
        cells = new Cell[SIZE][SIZE];
        ships = new ArrayList<>();
        initializeCells();
    }

    private void initializeCells() {
        for (int row = 0; row < SIZE; row++) {
            for (int column = 0; column < SIZE; column++) {
                cells[row][column] = new Cell(row, column);
            }
        }
    }

    /** Returns a cell or {@code null} when the coordinate is outside the board. */
    public Cell getCell(int row, int column) {
        if (!isInsideBoard(row, column)) {
            return null;
        }

        return cells[row][column];
    }

    /** Returns the ships currently placed on this board. */
    public List<Ship> getShips() {
        return ships;
    }

    /** Tests whether a row/column pair is a valid board coordinate. */
    public boolean isInsideBoard(int row, int column) {
        return row >= 0 &&
                row < SIZE &&
                column >= 0 &&
                column < SIZE;
    }

    public boolean canPlaceShip(
            int size,
            int startRow,
            int startColumn,
            boolean horizontal) {

        if (size <= 0 || startRow < 0 || startColumn < 0) {
            return false;
        }

        if (horizontal) {
            if (startColumn + size > SIZE) {
                return false;
            }
        } else {
            if (startRow + size > SIZE) {
                return false;
            }
        }

        // Ships cannot touch, including diagonally, so inspect the perimeter
        // around every cell before mutating the board.
        for (int i = 0; i < size; i++) {

            int row =
                    startRow +
                            (horizontal ? 0 : i);

            int column =
                    startColumn +
                            (horizontal ? i : 0);

            for (int rowOffset = -1;
                 rowOffset <= 1;
                 rowOffset++) {

                for (int columnOffset = -1;
                     columnOffset <= 1;
                     columnOffset++) {

                    int checkRow =
                            row + rowOffset;

                    int checkColumn =
                            column + columnOffset;

                    if (!isInsideBoard(
                            checkRow,
                            checkColumn)) {

                        continue;
                    }

                    if (cells[checkRow][checkColumn]
                            .hasShip()) {

                        return false;
                    }
                }
            }
        }

        return true;
    }

    /** Adds a ship after validating bounds and the no-touching rule. */
    public boolean addShip(
            Ship ship,
            int startRow,
            int startColumn,
            boolean horizontal) {

        if (ship == null) {
            return false;
        }

        int size = ship.getSize();

        if (!canPlaceShip(
                size,
                startRow,
                startColumn,
                horizontal)) {

            return false;
        }

        for (int i = 0; i < size; i++) {

            int row =
                    startRow +
                            (horizontal ? 0 : i);

            int column =
                    startColumn +
                            (horizontal ? i : 0);

            ship.addCell(
                    cells[row][column]
            );
        }

        ships.add(ship);

        return true;
    }

    /** Removes a placed ship and clears its back-references from cells. */
    public boolean removeShip(Ship ship) {

        if (ship == null) {
            return false;
        }

        if (!ships.contains(ship)) {
            return false;
        }

        for (Cell cell : ship.getCells()) {

            if (cell != null &&
                    cell.getShip() == ship) {

                cell.setShip(null);
            }
        }

        ships.remove(ship);

        return true;
    }

    /** Marks an unshot in-bounds cell as shot. */
    public boolean shoot(int row, int column) {

        Cell cell = getCell(row, column);

        if (cell == null) {
            return false;
        }

        if (cell.isShot()) {
            return false;
        }

        cell.shoot();

        return true;
    }

    /** Returns whether a valid coordinate has already been targeted. */
    public boolean hasBeenShot(
            int row,
            int column) {

        Cell cell =
                getCell(row, column);

        return cell != null &&
                cell.isShot();
    }

    /** Returns whether a valid coordinate contains a ship. */
    public boolean hasShip(
            int row,
            int column) {

        Cell cell =
                getCell(row, column);

        return cell != null &&
                cell.hasShip();
    }

    /** Returns the ship occupying a coordinate, if any. */
    public Ship getShip(
            int row,
            int column) {

        Cell cell =
                getCell(row, column);

        if (cell == null) {
            return null;
        }

        return cell.getShip();
    }

    /** Returns true when every placed ship has all cells shot. */
    public boolean allShipsDestroyed() {

        if (ships.isEmpty()) {
            return false;
        }

        for (Ship ship : ships) {

            if (!ship.isDestroyed()) {
                return false;
            }
        }

        return true;
    }

    /** Checks the exact fleet size required by the active game mode. */
    public boolean allShipsPlaced(
            int expectedNumberOfShips) {

        return ships.size() ==
                expectedNumberOfShips;
    }

    /** Clears ships and recreates fresh, unshot cells. */
    public void reset() {

        ships.clear();

        initializeCells();
    }
}