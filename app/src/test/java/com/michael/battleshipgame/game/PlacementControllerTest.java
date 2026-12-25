package com.michael.battleshipgame.game;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Tests placement-controller state without Android UI dependencies. */
public class PlacementControllerTest {

  /** Invalid coordinates must not mutate board or selection state. */
  @Test
  public void invalidPlacementDoesNotChangeBoard() {
    PlacementController controller = new PlacementController(new Board());
    assertFalse(controller.placeSelected(9, 9));
    assertTrue(controller.getBoard().getShips().isEmpty());
    assertFalse(controller.isPlaced(0));
  }

  /** Removing a ship makes its definition selectable again. */
  @Test
  public void removingShipMakesItAvailableAgain() {
    PlacementController controller = new PlacementController(new Board());
    assertTrue(controller.placeSelected(0, 0));
    Ship ship = controller.getPlacedShip(0);
    assertTrue(controller.removeShip(ship));
    assertFalse(controller.isPlaced(0));
    assertTrue(controller.getBoard().getShips().isEmpty());
  }

  /** Same-sized ships share a selector while retaining separate placements. */
  @Test
  public void selectingBySizeTracksRemainingShips() {
    PlacementController controller = new PlacementController(new Board());
    assertEquals(2, controller.getRemainingCount(3));
    assertEquals(1, controller.getRemainingCount(5));
    assertEquals(1, controller.getRemainingCount(4));
    assertEquals(1, controller.getRemainingCount(2));
    assertTrue(controller.selectUnplacedShip(3));
    assertTrue(controller.placeSelected(0, 0));
    assertEquals(1, controller.getRemainingCount(3));
    assertTrue(controller.selectUnplacedShip(3));
    assertTrue(controller.placeSelected(2, 0));
    assertEquals(0, controller.getRemainingCount(3));
    assertFalse(controller.selectUnplacedShip(3));
  }
}
