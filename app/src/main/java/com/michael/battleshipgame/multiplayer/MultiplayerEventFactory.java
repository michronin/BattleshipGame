package com.michael.battleshipgame.multiplayer;

import com.michael.battleshipgame.game.BattleshipGame;

import java.util.UUID;

/** Creates consistently shaped events for the Firebase transport boundary. */
public final class MultiplayerEventFactory {
    private MultiplayerEventFactory() {
    }

    /** Creates the readiness marker published after local placement. */
    public static MultiplayerEvent ready(String playerId) {
        return new MultiplayerEvent(
                UUID.randomUUID().toString(),
                playerId,
                MultiplayerEvent.Type.PLAYER_READY,
                -1,
                -1);
    }

    /** Creates the rematch marker used after a completed match. */
    public static MultiplayerEvent rematchReady(String playerId) {
        return new MultiplayerEvent(
                UUID.randomUUID().toString(),
                playerId,
                MultiplayerEvent.Type.REMATCH_READY,
                -1,
                -1);
    }

    /** Creates the lifecycle event emitted when a player leaves. */
    public static MultiplayerEvent playerLeft(String playerId) {
        return new MultiplayerEvent(
                UUID.randomUUID().toString(),
                playerId,
                MultiplayerEvent.Type.PLAYER_LEFT,
                -1,
                -1);
    }

    /** Creates a shot event carrying the zero-based board coordinate. */
    public static MultiplayerEvent shot(String playerId, int row, int column) {
        return new MultiplayerEvent(
                UUID.randomUUID().toString(),
                playerId,
                MultiplayerEvent.Type.SHOT,
                row,
                column);
    }

    /** Creates a result event and serializes its enum name for Firebase. */
    public static MultiplayerEvent shotResult(String playerId, int row, int column,
                                              BattleshipGame.ShotResult result) {
        MultiplayerEvent event = new MultiplayerEvent(
                UUID.randomUUID().toString(),
                playerId,
                MultiplayerEvent.Type.SHOT_RESULT,
                row,
                column);
        event.result = result.name();
        return event;
    }
}
