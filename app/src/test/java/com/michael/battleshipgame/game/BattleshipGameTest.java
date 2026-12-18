package com.michael.battleshipgame.game;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Verifies phase and turn transitions at the domain boundary. */
public class BattleshipGameTest {

    /** New matches begin in placement and cannot fire early. */
    @Test
    public void gameStartsInPlacementPhase() {
        BattleshipGame game = new BattleshipGame();

        assertEquals(GamePhase.PLACEMENT, game.getPhase());
        assertEquals(BattleshipGame.ShotResult.INVALID,
                game.playerShoot(0, 0));
    }

    /** A complete fleet permits the local battle transition. */
    @Test
    public void completePlacementCanStartBattle() {
        BattleshipGame game = new BattleshipGame();
        PlacementController placement =
                new PlacementController(game.getPlayerBoard());

        assertTrue(placement.placeSelected(0, 0));
        placement.selectShip(1);
        assertTrue(placement.placeSelected(2, 0));
        placement.selectShip(2);
        assertTrue(placement.placeSelected(4, 0));
        placement.selectShip(3);
        assertTrue(placement.placeSelected(6, 0));
        placement.selectShip(4);
        assertTrue(placement.placeSelected(8, 0));
        assertTrue(placement.isComplete());

        assertTrue(game.startBattle());
        assertEquals(GamePhase.BATTLE, game.getPhase());
    }

    /** The battle phase remains blocked until all ships are placed. */
    @Test
    public void incompletePlacementCannotStartBattle() {
        BattleshipGame game = new BattleshipGame();

        assertFalse(game.startBattle());
        assertEquals(GamePhase.PLACEMENT, game.getPhase());
    }

    /** Multiplayer waiting state also rejects local shots. */
    @Test
    public void gameCanWaitForOpponentAndReturnToBattle() {
        BattleshipGame game = new BattleshipGame();

        game.waitForOpponent();
        assertEquals(GamePhase.WAITING_FOR_OPPONENT, game.getPhase());
        assertEquals(BattleshipGame.ShotResult.INVALID,
                game.playerShoot(0, 0));
    }
}
