package com.michael.battleshipgame.game;

/**
 * The lifecycle of a game. Keeping this explicit prevents UI code from
 * inferring the current mode from individual button visibility flags.
 */
public enum GamePhase {
    PLACEMENT,
    WAITING_FOR_OPPONENT,
    BATTLE,
    GAME_OVER
}
