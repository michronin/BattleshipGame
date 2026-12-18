package com.michael.battleshipgame;

import com.michael.battleshipgame.game.BattleshipGame;
import com.michael.battleshipgame.game.Board;
import com.michael.battleshipgame.game.GamePhase;
import com.michael.battleshipgame.game.PlacementController;

import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * @see <a href="http://d.android.com/tools/testing">Testing documentation</a>
 */
/** Smoke tests for the public game API and placement invariants. */
public class ExampleUnitTest {
    /** Confirms the host JVM test harness is wired correctly. */
    @Test
    public void addition_isCorrect() {
        assertEquals(4, 2 + 2);
    }

    /** A new game rejects shots until placement has completed. */
    @Test
    public void newGameStartsInPlacementPhase() {
        BattleshipGame game = new BattleshipGame();
        assertEquals(GamePhase.PLACEMENT, game.getPhase());
        assertEquals(BattleshipGame.ShotResult.INVALID, game.playerShoot(0, 0));
        assertFalse(game.startBattle());
    }

    /** Placement advances through ships and rejects overlap/adjacency. */
    @Test
    public void placementControllerRejectsOverlapAndRequiresFleet() {
        PlacementController placement = new PlacementController(
                new com.michael.battleshipgame.game.Board());
        assertTrue(placement.placeSelected(0, 0));
        assertFalse(placement.placeSelected(0, 0));
        assertFalse(placement.isComplete());

        placement.selectShip(1);
        placement.setHorizontal(false);
        assertTrue(placement.placeSelected(2, 5));
        assertFalse(placement.placeSelected(3, 5));
    }

    /** Board validation rejects negative and overflowing coordinates. */
    @Test
    public void placementRejectsNegativeAndOutOfBoundsCoordinates() {
        Board board = new Board();
        assertFalse(board.canPlaceShip(3, -1, 0, true));
        assertFalse(board.canPlaceShip(3, 0, 8, true));
        assertFalse(board.canPlaceShip(3, 8, 0, false));
    }
}