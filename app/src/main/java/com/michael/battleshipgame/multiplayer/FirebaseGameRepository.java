package com.michael.battleshipgame.multiplayer;

import java.util.List;

/**
 * Storage boundary for online games. The game domain does not depend on
 * Firebase, which also makes local single-player play and unit tests offline.
 */
public interface FirebaseGameRepository {
    interface Callback<T> {
        /** Receives the successful asynchronous result. */
        void onSuccess(T value);
        /** Receives the asynchronous operation failure. */
        void onError(Exception error);
    }

    interface EventListener {
        /** Receives one deserialized lobby event. */
        void onEvent(MultiplayerEvent event);
        /** Receives a cancelled Firebase event listener. */
        void onError(Exception error);
    }

    interface LobbyListener {
        /** Receives the current lobby snapshot after a change. */
        void onLobbyChanged(Lobby lobby);
        /** Receives a cancelled Firebase lobby listener. */
        void onError(Exception error);
    }

    interface FleetListener {
        /** Receives the opponent's encoded fleet once available. */
        void onFleetReceived(List<String> fleet);
        /** Receives a cancelled Firebase fleet listener. */
        void onError(Exception error);
    }

    /** Allocates a lobby code and creates its waiting record. */
    void createLobby(String hostId, Callback<Lobby> callback);

    /** Adds a second authenticated player to an existing waiting lobby. */
    void joinLobby(String lobbyId, String playerId, Callback<Lobby> callback);

    /** Marks a waiting lobby cancelled after validating its host identity. */
    void cancelWaitingLobby(String lobbyId, String hostId, Callback<Void> callback);

    /** Cancels a challenge lobby after validating an invited player's identity. */
    void rejectChallengeLobby(String lobbyId, String hostId, String invitedPlayerId,
                              Callback<Void> callback);

    /** Removes a cancelled or rejected challenge lobby. */
    void deleteEndedChallengeLobby(String lobbyId, String hostId, String actorId,
                                   Callback<Void> callback);

    /** Starts a listener for lobby status and starting-player changes. */
    void observeLobby(String lobbyId, LobbyListener listener);

    /** Removes the listener installed by {@link #observeLobby}. */
    void stopObservingLobby(String lobbyId);

    /** Watches the opponent's public fleet until it becomes available. */
    void observeOpponentFleet(String lobbyId, String playerId,
                               FleetListener listener);

    /** Publishes readiness and the fleet representation safe for the opponent. */
    void publishReady(String lobbyId, String playerId, int remainingShips,
                      List<String> fleet,
                      Callback<Void> callback);

    /** Clears this player's readiness after changing placement. */
    void clearReady(String lobbyId, String playerId, Callback<Void> callback);

    /** Atomically returns a completed lobby to its waiting state. */
    void resetMatch(String lobbyId, Callback<Void> callback);

    /** Appends a shot or lifecycle event to the lobby event stream. */
    void publishShot(String lobbyId, MultiplayerEvent shot,
                     Callback<Void> callback);

    /** Starts replay-safe observation of all lobby events. */
    void observeEvents(String lobbyId, EventListener listener);

    /** Removes the event listener for a lobby. */
    void stopObserving(String lobbyId);

    /** Records a completed match for an account player when history applies. */
    void recordMatch(String lobbyId, String playerId, boolean won,
                     Callback<Void> callback);
}
