package com.michael.battleshipgame.game;

import androidx.lifecycle.ViewModel;

/** Keeps a local game and its placement state across configuration changes. */
public class GameViewModel extends ViewModel {
    private final GameController controller = new GameController();

    /** Returns the retained game instance for the current activity scope. */
    public BattleshipGame getGame() {
        return controller.getGame();
    }

    /** Returns the retained placement controller. */
    public PlacementController getPlacementController() {
        return controller.getPlacementController();
    }

    /** Starts a new placement session without replacing the ViewModel. */
    public void reset() {
        controller.reset();
    }
}
