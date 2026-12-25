package com.michael.battleshipgame.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Owns fleet selection and placement state. Views only report gestures to this class and render the
 * resulting board, so placement rules do not live in an Activity.
 */
public class PlacementController {
  private final Board board;
  private final List<ShipDefinition> definitions;
  private final Ship[] placedShips;
  private int selectedIndex;
  private boolean horizontal;

  /** Creates placement state using the standard fleet. */
  public PlacementController(Board board) {
    this(board, ShipDefinition.standardFleet());
  }

  /** Creates placement state using a caller-supplied fleet definition list. */
  public PlacementController(Board board, List<ShipDefinition> definitions) {
    if (board == null || definitions == null || definitions.isEmpty()) {
      throw new IllegalArgumentException("A board and fleet are required");
    }
    this.board = board;
    this.definitions = Collections.unmodifiableList(new ArrayList<>(definitions));
    this.placedShips = new Ship[definitions.size()];
    this.selectedIndex = 0;
    this.horizontal = true;
  }

  /** Returns the board mutated by placement operations. */
  public Board getBoard() {
    return board;
  }

  /** Returns the immutable fleet definitions shown by the UI. */
  public List<ShipDefinition> getDefinitions() {
    return definitions;
  }

  /** Returns the selected definition, or -1 once all ships are placed. */
  public int getSelectedIndex() {
    return selectedIndex;
  }

  /** Returns the orientation used for the next placement. */
  public boolean isHorizontal() {
    return horizontal;
  }

  /** Selects an unplaced fleet entry for preview and placement. */
  public void selectShip(int index) {
    if (index >= 0 && index < definitions.size() && placedShips[index] == null) {
      selectedIndex = index;
    }
  }

  /** Selects an unplaced ship of the requested size, if one remains. */
  public boolean selectUnplacedShip(int size) {
    if (selectedIndex >= 0
        && selectedIndex < definitions.size()
        && definitions.get(selectedIndex).getSize() == size
        && placedShips[selectedIndex] == null) {
      return true;
    }
    for (int i = 0; i < definitions.size(); i++) {
      if (definitions.get(i).getSize() == size && placedShips[i] == null) {
        selectedIndex = i;
        return true;
      }
    }
    return false;
  }

  /** Returns the number of unplaced fleet entries matching a ship size. */
  public int getRemainingCount(int size) {
    int remaining = 0;
    for (int i = 0; i < definitions.size(); i++) {
      if (definitions.get(i).getSize() == size && placedShips[i] == null) {
        remaining++;
      }
    }
    return remaining;
  }

  /** Sets the orientation for subsequent placement attempts. */
  public void setHorizontal(boolean horizontal) {
    this.horizontal = horizontal;
  }

  /** Returns the placed ship for a definition index, if present. */
  public Ship getPlacedShip(int index) {
    return index >= 0 && index < placedShips.length ? placedShips[index] : null;
  }

  /** Returns whether the definition at an index has been placed. */
  public boolean isPlaced(int index) {
    return getPlacedShip(index) != null;
  }

  /** Validates the selected ship without changing board state. */
  public boolean canPlaceSelected(int row, int column) {
    if (selectedIndex < 0 || selectedIndex >= definitions.size() || isPlaced(selectedIndex)) {
      return false;
    }
    return PlacementRules.canPlace(
        board, definitions.get(selectedIndex).getSize(), row, column, horizontal);
  }

  /** Places the selected ship and advances to the next unplaced entry. */
  public boolean placeSelected(int row, int column) {
    if (!canPlaceSelected(row, column)) {
      return false;
    }
    ShipDefinition definition = definitions.get(selectedIndex);
    Ship ship = new Ship(definition.getName(), definition.getSize());
    if (!board.addShip(ship, row, column, horizontal)) {
      return false;
    }
    placedShips[selectedIndex] = ship;
    selectNextUnplaced();
    return true;
  }

  /** Removes a ship and reselects its definition for editing. */
  public boolean removeShip(Ship ship) {
    if (ship == null || !board.removeShip(ship)) {
      return false;
    }
    for (int i = 0; i < placedShips.length; i++) {
      if (placedShips[i] == ship) {
        placedShips[i] = null;
        selectedIndex = i;
        return true;
      }
    }
    return false;
  }

  /** Returns whether the expected number of fleet entries is placed. */
  public boolean isComplete() {
    return PlacementRules.isComplete(board, definitions.size());
  }

  /** Clears placements and restores the initial selection/orientation. */
  public void reset() {
    board.reset();
    for (int i = 0; i < placedShips.length; i++) {
      placedShips[i] = null;
    }
    selectedIndex = 0;
    horizontal = true;
  }

  private void selectNextUnplaced() {
    for (int i = 0; i < placedShips.length; i++) {
      if (placedShips[i] == null) {
        selectedIndex = i;
        return;
      }
    }
    selectedIndex = -1;
  }
}
