package com.michael.battleshipgame.game;

/**
 * Application-facing owner of a game and its placement state.
 *
 * <p>The Android activity can coordinate screens without constructing or
 * resetting the two domain objects independently.</p>
 */
public class GameController {
    private final BattleshipGame game;
    private final PlacementController placementController;

    /** Creates a game and placement controller sharing one player board. */
    public GameController() {
        game = new BattleshipGame();
        placementController = new PlacementController(game.getPlayerBoard());
    }

    /** Returns the domain game owned by this controller. */
    public BattleshipGame getGame() {
        return game;
    }

    /** Returns the placement state bound to the game's player board. */
    public PlacementController getPlacementController() {
        return placementController;
    }

    /** Resets both domain state objects as one operation. */
    public void reset() {
        game.resetGame();
        placementController.reset();
    }
}
