package com.michael.battleshipgame.multiplayer;

import androidx.annotation.NonNull;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.MutableData;
import com.google.firebase.database.Transaction;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import com.google.firebase.auth.FirebaseAuth;

/**
 * Realtime Database implementation. Only public match state and shot events
 * are written under a lobby; private fleet positions remain on the device.
 */
/**
 * Firebase Realtime Database implementation of the multiplayer boundary.
 *
 * <p>Value listeners replay the current snapshot whenever data changes, so
 * callers must remove them when their Activity is destroyed.</p>
 */
public class FirebaseRealtimeGameRepository implements FirebaseGameRepository {
    private final DatabaseReference lobbies;
    private final Map<String, ValueEventListener> listeners = new HashMap<>();
    private final Map<String, ValueEventListener> lobbyListeners = new HashMap<>();
    private final SecureRandom random = new SecureRandom();

    private static final int MAX_CODE_ATTEMPTS = 20;

    /** Uses the shared lobbies root so all players resolve the same codes. */
    public FirebaseRealtimeGameRepository() {
        lobbies = FirebaseDatabase.getInstance().getReference("lobbies");
    }

    @Override
    /** Allocates a unique four-digit waiting lobby. */
    public void createLobby(String hostId, Callback<Lobby> callback) {
        if (!FirebasePlayerIdentity.isCurrentPlayer(hostId)) {
            callback.onError(new IllegalStateException(
                    "An authenticated player is required"));
            return;
        }

        reserveCode(hostId, callback, 0);
    }

    @Override
    /** Validates and joins a waiting lobby as its second player. */
    public void joinLobby(String lobbyId, String playerId, Callback<Lobby> callback) {
        if (!FirebasePlayerIdentity.isCurrentPlayer(playerId)) {
            callback.onError(new IllegalStateException(
                    "An authenticated player is required"));
            return;
        }
        if (lobbyId == null || !lobbyId.matches("\\d{4}")) {
            callback.onError(new IllegalArgumentException(
                    "Lobby code must be exactly 4 digits"));
            return;
        }

        DatabaseReference ref = lobbies.child(lobbyId);
        ref.get().addOnCompleteListener(task -> {
            if (!task.isSuccessful() || task.getResult() == null
                    || !task.getResult().exists()) {
                callback.onError(task.getException() != null
                        ? task.getException()
                        : new IllegalStateException("Lobby not found"));
                return;
            }
            Lobby lobby = task.getResult().getValue(Lobby.class);
            if (lobby == null) {
                callback.onError(new IllegalStateException("Invalid lobby"));
                return;
            }
            if (!"WAITING".equals(lobby.status)) {
                callback.onError(new IllegalStateException(
                        "This lobby is no longer accepting players"));
                return;
            }
            if (playerId.equals(lobby.hostId)) {
                callback.onError(new IllegalArgumentException(
                        "The lobby host cannot join their own lobby"));
                return;
            }

            Map<String, Object> updates = new HashMap<>();
            updates.put("players/" + playerId + "/joined", true);
            updates.put("players/" + playerId + "/account",
                    FirebaseAuth.getInstance().getCurrentUser() != null
                            && !FirebaseAuth.getInstance().getCurrentUser().isAnonymous());
            updates.put("status", "READY");
            ref.updateChildren(updates).addOnCompleteListener(joinTask -> {
                if (joinTask.isSuccessful()) {
                    callback.onSuccess(lobby);
                } else {
                    callback.onError(joinTask.getException());
                }
            });
        });
    }

    @Override
    public void cancelWaitingLobby(String lobbyId, String hostId,
                                   Callback<Void> callback) {
        if (!FirebasePlayerIdentity.isCurrentPlayer(hostId)
                || lobbyId == null || !lobbyId.matches("\\d{4}")) {
            callback.onError(new IllegalArgumentException("Invalid challenge"));
            return;
        }

        markWaitingLobbyCancelled(lobbyId, hostId, callback);
    }

    @Override
    public void rejectChallengeLobby(String lobbyId, String hostId, String invitedPlayerId,
                                     Callback<Void> callback) {
        if (!FirebasePlayerIdentity.isCurrentPlayer(invitedPlayerId)
                || hostId == null || hostId.equals(invitedPlayerId)
                || lobbyId == null || !lobbyId.matches("\\d{4}")) {
            callback.onError(new IllegalArgumentException("Invalid challenge"));
            return;
        }
        lobbies.child(lobbyId).child("status").setValue("REJECTED")
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        callback.onSuccess(null);
                    } else {
                        callback.onError(task.getException());
                    }
                });
    }

    private void markWaitingLobbyCancelled(String lobbyId, String hostId,
                                           Callback<Void> callback) {
        DatabaseReference ref = lobbies.child(lobbyId);
        ref.runTransaction(new Transaction.Handler() {
            @Override
            public Transaction.Result doTransaction(MutableData currentData) {
                String currentHostId = currentData.child("hostId").getValue(String.class);
                String status = currentData.child("status").getValue(String.class);
                if (!hostId.equals(currentHostId)) {
                    return Transaction.abort();
                }
                if ("CANCELLED".equals(status)) {
                    return Transaction.success(currentData);
                }
                if (!"WAITING".equals(status)) {
                    return Transaction.abort();
                }
                currentData.child("status").setValue("CANCELLED");
                return Transaction.success(currentData);
            }

            @Override
            public void onComplete(DatabaseError error, boolean committed,
                                   DataSnapshot snapshot) {
                if (error != null) {
                    callback.onError(error.toException());
                } else if (!committed) {
                    callback.onError(new IllegalStateException(
                            "The friend has already joined this challenge"));
                } else {
                    callback.onSuccess(null);
                }
            }
        });
    }

    @Override
    public void deleteEndedChallengeLobby(String lobbyId, String hostId, String actorId,
                                          Callback<Void> callback) {
        if (!FirebasePlayerIdentity.isCurrentPlayer(actorId)
                || hostId == null || lobbyId == null || !lobbyId.matches("\\d{4}")) {
            callback.onError(new IllegalArgumentException("Invalid challenge"));
            return;
        }
        DatabaseReference ref = lobbies.child(lobbyId);
        ref.runTransaction(new Transaction.Handler() {
            @Override
            public Transaction.Result doTransaction(MutableData currentData) {
                String currentHostId = currentData.child("hostId").getValue(String.class);
                String status = currentData.child("status").getValue(String.class);
                if (!hostId.equals(currentHostId)
                        || !("CANCELLED".equals(status) || "REJECTED".equals(status))) {
                    return Transaction.abort();
                }
                currentData.setValue(null);
                return Transaction.success(currentData);
            }

            @Override
            public void onComplete(DatabaseError error, boolean committed,
                                   DataSnapshot snapshot) {
                if (error != null) {
                    callback.onError(error.toException());
                } else if (!committed) {
                    callback.onError(new IllegalStateException(
                            "The challenge lobby could not be removed"));
                } else {
                    callback.onSuccess(null);
                }
            }
        });
    }

    @Override
    /** Attaches a replaying listener for lobby metadata changes. */
    public void observeLobby(String lobbyId, LobbyListener listener) {
        DatabaseReference ref = lobbies.child(lobbyId);
        ValueEventListener valueListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                Lobby lobby = snapshot.getValue(Lobby.class);
                if (lobby == null) {
                    listener.onError(new IllegalStateException("Lobby no longer exists"));
                    return;
                }
                listener.onLobbyChanged(lobby);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                listener.onError(error.toException());
            }
        };
        ValueEventListener previous = lobbyListeners.put(lobbyId, valueListener);
        if (previous != null) {
            ref.removeEventListener(previous);
        }
        ref.addValueEventListener(valueListener);
    }

    @Override
    /** Detaches the lobby metadata listener, if one is active. */
    public void stopObservingLobby(String lobbyId) {
        ValueEventListener listener = lobbyListeners.remove(lobbyId);
        if (listener != null) {
            lobbies.child(lobbyId).removeEventListener(listener);
        }
    }

    @Override
    /** Observes the opponent's public fleet until it is published. */
    public void observeOpponentFleet(String lobbyId, String playerId,
                                      FleetListener listener) {
        DatabaseReference ref = lobbies.child(lobbyId).child("players");
        ValueEventListener valueListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<String> fleet = FirebaseFleetReader.readOpponentFleet(
                        snapshot, playerId);
                if (!fleet.isEmpty()) {
                    listener.onFleetReceived(fleet);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                listener.onError(error.toException());
            }
        };
        // This listener is intentionally long-lived for the screen; the
        // Activity removes the event listener in onDestroy.
        ref.addValueEventListener(valueListener);
    }

    @Override
    /** Publishes public readiness and checks whether both players are ready. */
    public void publishReady(String lobbyId, String playerId, int remainingShips,
                             List<String> fleet,
                             Callback<Void> callback) {
        if (!FirebasePlayerIdentity.isCurrentPlayer(playerId)) {
            callback.onError(new IllegalStateException(
                    "An authenticated player is required"));
            return;
        }
        // Deliberately use PublicBoardState: only the encoded public fleet is
        // uploaded, never the private Board or shot history.
        PublicBoardState state = new PublicBoardState(true, remainingShips);
        state.fleet = fleet;
        DatabaseReference lobbyRef = lobbies.child(lobbyId);
        lobbyRef.child("players").child(playerId)
                .child("public").setValue(state)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        complete(task, callback);
                        return;
                    }

                    lobbyRef.get().addOnCompleteListener(readTask -> {
                        if (!readTask.isSuccessful() || readTask.getResult() == null) {
                            callback.onError(readTask.getException() != null
                                    ? readTask.getException()
                                    : new IllegalStateException(
                                    "Could not check player readiness"));
                            return;
                        }

                        int readyPlayers = 0;
                        DataSnapshot players = readTask.getResult().child("players");
                        for (DataSnapshot player : players.getChildren()) {
                            if (player.child("public").child("ready")
                                    .getValue(Boolean.class) == Boolean.TRUE) {
                                readyPlayers++;
                            }
                        }

                        if (readyPlayers >= 2) {
                            chooseStartingPlayer(lobbyRef, callback);
                        } else {
                            callback.onSuccess(null);
                        }
                    });
                });
    }

    @Override
    /** Marks one player's public state as not ready. */
    public void clearReady(String lobbyId, String playerId, Callback<Void> callback) {
        if (!FirebasePlayerIdentity.isCurrentPlayer(playerId)) {
            callback.onError(new IllegalStateException(
                    "An authenticated player is required"));
            return;
        }

        PublicBoardState state = new PublicBoardState(false, 0);
        lobbies.child(lobbyId).child("players").child(playerId)
                .child("public").setValue(state)
                .addOnCompleteListener(task -> complete(task, callback));
    }

    @Override
    /** Atomically clears both players' public readiness for a rematch. */
    public void resetMatch(String lobbyId, Callback<Void> callback) {
        lobbies.child(lobbyId).runTransaction(new Transaction.Handler() {
            @Override
            public Transaction.Result doTransaction(MutableData currentData) {
                for (MutableData player : currentData.child("players").getChildren()) {
                    player.child("public").setValue(new PublicBoardState(false, 0));
                }
                currentData.child("status").setValue("WAITING");
                currentData.child("startingPlayerId").setValue(null);
                return Transaction.success(currentData);
            }

            @Override
            public void onComplete(DatabaseError error, boolean committed,
                                   DataSnapshot snapshot) {
                if (error != null) {
                    callback.onError(error.toException());
                } else if (committed) {
                    callback.onSuccess(null);
                } else {
                    callback.onError(new IllegalStateException(
                            "Could not reset the match"));
                }
            }
        });
    }

    private void chooseStartingPlayer(
            DatabaseReference lobbyRef,
            Callback<Void> callback) {

        lobbyRef.runTransaction(new Transaction.Handler() {
            @Override
            public Transaction.Result doTransaction(MutableData currentData) {
                if ("PLAYING".equals(currentData.child("status").getValue(String.class))) {
                    return Transaction.success(currentData);
                }

                List<String> readyPlayers = new ArrayList<>();
                MutableData players = currentData.child("players");
                for (MutableData player : players.getChildren()) {
                    Boolean ready = player.child("public").child("ready")
                            .getValue(Boolean.class);
                    if (Boolean.TRUE.equals(ready) && player.getKey() != null) {
                        readyPlayers.add(player.getKey());
                    }
                }

                if (readyPlayers.size() < 2) {
                    return Transaction.abort();
                }

                String startingPlayer =
                        readyPlayers.get(random.nextInt(readyPlayers.size()));
                currentData.child("startingPlayerId").setValue(startingPlayer);
                currentData.child("status").setValue("PLAYING");
                return Transaction.success(currentData);
            }

            @Override
            public void onComplete(DatabaseError error, boolean committed,
                                   DataSnapshot snapshot) {
                if (error != null) {
                    callback.onError(error.toException());
                } else if (committed) {
                    callback.onSuccess(null);
                } else {
                    callback.onSuccess(null);
                }
            }
        });
    }

    @Override
    /** Appends an authenticated shot or lifecycle event. */
    public void publishShot(String lobbyId, MultiplayerEvent shot,
                            Callback<Void> callback) {
        if (shot == null || !FirebasePlayerIdentity.isCurrentPlayer(shot.playerId)) {
            callback.onError(new IllegalStateException(
                    "An authenticated player is required"));
            return;
        }
        DatabaseReference ref = lobbies.child(lobbyId).child("events");
        String key = shot.eventId == null ? ref.push().getKey() : shot.eventId;
        if (key == null) {
            callback.onError(new IllegalStateException("Unable to create event ID"));
            return;
        }
        ref.child(key).setValue(shot)
                .addOnCompleteListener(task -> complete(task, callback));
    }

    @Override
    /** Attaches a listener for all events currently stored in the lobby. */
    public void observeEvents(String lobbyId, EventListener listener) {
        DatabaseReference ref = lobbies.child(lobbyId).child("events");
        ValueEventListener valueListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                for (DataSnapshot child : snapshot.getChildren()) {
                    MultiplayerEvent event = child.getValue(MultiplayerEvent.class);
                    if (event != null) {
                        listener.onEvent(event);
                    }
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                listener.onError(error.toException());
            }
        };
        // Firebase replays existing children on every callback. The processor
        // deduplicates those replays by eventId before applying game state.
        listeners.put(lobbyId, valueListener);
        ref.addValueEventListener(valueListener);
    }

    @Override
    /** Removes the event listener owned by this repository instance. */
    public void stopObserving(String lobbyId) {
        ValueEventListener listener = listeners.remove(lobbyId);
        if (listener != null) {
            lobbies.child(lobbyId).child("events").removeEventListener(listener);
        }
    }

    private static void complete(com.google.android.gms.tasks.Task<Void> task,
                                 Callback<Void> callback) {
        if (task.isSuccessful()) {
            callback.onSuccess(null);
        } else {
            callback.onError(task.getException());
        }
    }

    @Override
    /** Writes this player's history entry only when the lobby includes an account. */
    public void recordMatch(String lobbyId, String playerId, boolean won,
                            Callback<Void> callback) {
        if (!FirebasePlayerIdentity.isCurrentPlayer(playerId)
                || FirebaseAuth.getInstance().getCurrentUser() == null
                || FirebaseAuth.getInstance().getCurrentUser().isAnonymous()) {
            callback.onSuccess(null);
            return;
        }
        DatabaseReference lobbyRef = lobbies.child(lobbyId);
        lobbyRef.get().addOnCompleteListener(task -> {
            if (!task.isSuccessful() || task.getResult() == null) {
                callback.onError(task.getException() != null
                        ? task.getException()
                        : new IllegalStateException("Could not load match"));
                return;
            }
            DataSnapshot snapshot = task.getResult();
            DataSnapshot players = snapshot.child("players");
            String opponentId = null;
            boolean hasAccount = false;
            for (DataSnapshot player : players.getChildren()) {
                Boolean account = player.child("account").getValue(Boolean.class);
                hasAccount |= Boolean.TRUE.equals(account);
                if (player.getKey() != null && !playerId.equals(player.getKey())) {
                    opponentId = player.getKey();
                }
            }
            if (!hasAccount) {
                callback.onSuccess(null);
                return;
            }
            String source = snapshot.child("challenge").exists() ? "friend" : "lobby_code";
            Long createdAt = snapshot.child("createdAt").getValue(Long.class);
            MatchHistory history = new MatchHistory(
                    lobbyId + "_" + (createdAt == null ? "0" : createdAt),
                    opponentId, won, source, System.currentTimeMillis());
            new FirebaseAccountRepository().addHistory(playerId, history,
                    new FirebaseAccountRepository.Callback<Void>() {
                        @Override
                        public void onSuccess(Void value) {
                            callback.onSuccess(null);
                        }

                        @Override
                        public void onError(Exception error) {
                            callback.onError(error);
                        }
                    });
        });
    }

    private void reserveCode(String hostId, Callback<Lobby> callback, int attempt) {
        if (attempt >= MAX_CODE_ATTEMPTS) {
            callback.onError(new IllegalStateException(
                    "Could not find an available lobby code. Try again."));
            return;
        }

        String code = String.valueOf(1000 + random.nextInt(9000));
        DatabaseReference ref = lobbies.child(code);
        Lobby lobby = new Lobby(code, hostId, "WAITING", System.currentTimeMillis());

        ref.runTransaction(new Transaction.Handler() {
            @Override
            public Transaction.Result doTransaction(MutableData currentData) {
                if (currentData.getValue() != null) {
                    return Transaction.abort();
                }
                currentData.setValue(lobby);
                return Transaction.success(currentData);
            }

            @Override
            public void onComplete(DatabaseError error, boolean committed,
                                   DataSnapshot snapshot) {
                if (error != null) {
                    callback.onError(error.toException());
                    return;
                }
                if (!committed) {
                    reserveCode(hostId, callback, attempt + 1);
                    return;
                }

                Map<String, Object> playerData = new HashMap<>();
                playerData.put("joined", true);
                playerData.put("account", FirebaseAuth.getInstance().getCurrentUser() != null
                        && !FirebaseAuth.getInstance().getCurrentUser().isAnonymous());
                ref.child("players").child(hostId).updateChildren(playerData)
                        .addOnCompleteListener(task -> {
                            if (task.isSuccessful()) {
                                callback.onSuccess(lobby);
                            } else {
                                callback.onError(task.getException());
                            }
                        });
            }
        });
    }
}
