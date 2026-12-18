package com.michael.battleshipgame.game;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Tests placement-controller state without Android UI dependencies. */
public class PlacementControllerTest {

    /** Invalid coordinates must not mutate board or selection state. */
    @Test
    public void invalidPlacementDoesNotChangeBoard() {
        PlacementController controller =
                new PlacementController(new Board());

        assertFalse(controller.placeSelected(9, 9));
        assertTrue(controller.getBoard().getShips().isEmpty());
        assertFalse(controller.isPlaced(0));
    }

    /** Removing a ship makes its definition selectable again. */
    @Test
    public void removingShipMakesItAvailableAgain() {
        PlacementController controller =
                new PlacementController(new Board());

        assertTrue(controller.placeSelected(0, 0));
        Ship ship = controller.getPlacedShip(0);
        assertTrue(controller.removeShip(ship));
        assertFalse(controller.isPlaced(0));
        assertTrue(controller.getBoard().getShips().isEmpty());
    }
}
