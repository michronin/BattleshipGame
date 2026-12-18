package com.michael.battleshipgame.multiplayer;

import androidx.annotation.NonNull;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Stores account profiles, friend relationships, and user-owned history. */
public class FirebaseAccountRepository {
    public static final class GameStats {
        public final int gamesPlayed;
        public final int gamesWon;
        public final int gamesLost;

        GameStats(int gamesPlayed, int gamesWon, int gamesLost) {
            this.gamesPlayed = gamesPlayed;
            this.gamesWon = gamesWon;
            this.gamesLost = gamesLost;
        }
    }

    public interface Callback<T> {
        void onSuccess(T value);
        void onError(Exception error);
    }

    public interface ListCallback<T> {
        void onSuccess(List<T> value);
        void onError(Exception error);
    }

    private final DatabaseReference root =
            FirebaseDatabase.getInstance().getReference();
    private final Map<String, ValueEventListener> friendRequestListeners = new HashMap<>();
    private final Map<String, ValueEventListener> challengeListeners = new HashMap<>();
    private final Map<String, ValueEventListener> friendListeners = new HashMap<>();

    public void saveProfile(String uid, String username, Callback<Void> callback) {
        if (!FirebasePlayerIdentity.isCurrentPlayer(uid)
                || username == null
                || !username.matches("[A-Za-z0-9_]{3,20}")) {
            callback.onError(new IllegalArgumentException(
                    "Username must be 3-20 letters, numbers, or underscores"));
            return;
        }
        root.child("usernames").child(username.toLowerCase()).get()
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        callback.onError(task.getException());
                        return;
                    }
                    String owner = task.getResult().getValue(String.class);
                    if (owner != null && !uid.equals(owner)) {
                        callback.onError(new IllegalStateException(
                                "That username is already in use"));
                        return;
                    }
                    root.child("usernames").child(username.toLowerCase()).setValue(uid)
                            .addOnCompleteListener(nameTask -> {
                                if (!nameTask.isSuccessful()) {
                                    callback.onError(nameTask.getException());
                                    return;
                                }
                                root.child("users").child(uid).child("username")
                                        .setValue(username)
                                        .addOnCompleteListener(profileTask -> {
                                            if (profileTask.isSuccessful()) {
                                                callback.onSuccess(null);
                                            } else {
                                                callback.onError(profileTask.getException());
                                            }
                                        });
                            });
                });
    }

    public void findUser(String username, Callback<String> callback) {
        root.child("usernames").child(username.trim().toLowerCase()).get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        callback.onSuccess(task.getResult().getValue(String.class));
                    } else {
                        callback.onError(task.getException());
                    }
                });
    }

    public void sendFriendRequest(String uid, String targetUid, Callback<Void> callback) {
        if (!FirebasePlayerIdentity.isCurrentPlayer(uid) || targetUid == null
                || uid.equals(targetUid)) {
            callback.onError(new IllegalArgumentException("Invalid friend request"));
            return;
        }
        root.child("friendRequests").child(targetUid).child(uid).setValue(true)
                .addOnCompleteListener(task -> complete(task, callback));
    }

    public void respondToFriendRequest(String uid, String requesterUid,
                                       boolean accept, Callback<Void> callback) {
        if (!FirebasePlayerIdentity.isCurrentPlayer(uid)) {
            callback.onError(new IllegalStateException("Not signed in"));
            return;
        }

        if (!accept) {
            root.child("friendRequests").child(uid).child(requesterUid).removeValue()
                    .addOnCompleteListener(task -> complete(task, callback));
            return;
        }
        java.util.Map<String, Object> updates = new java.util.HashMap<>();
        updates.put("friends/" + uid + "/" + requesterUid, true);
        updates.put("friends/" + requesterUid + "/" + uid, true);
        updates.put("friendRequests/" + uid + "/" + requesterUid, null);
        root.updateChildren(updates).addOnCompleteListener(task -> complete(task, callback));
    }

    public void loadFriendRequests(String uid, ListCallback<String> callback) {
        root.child("friendRequests").child(uid).get().addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                callback.onError(task.getException());
                return;
            }
            List<String> requesters = new ArrayList<>();
            for (DataSnapshot child : task.getResult().getChildren()) {
                if (child.getKey() != null) {
                    requesters.add(child.getKey());
                }
            }
            callback.onSuccess(requesters);
        });
    }

    public void observeFriendRequests(String uid, ListCallback<String> callback) {
        DatabaseReference ref = root.child("friendRequests").child(uid);
        ValueEventListener listener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<String> requesters = new ArrayList<>();
                for (DataSnapshot child : snapshot.getChildren()) {
                    if (child.getKey() != null) {
                        requesters.add(child.getKey());
                    }
                }
                callback.onSuccess(requesters);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                callback.onError(error.toException());
            }
        };
        ValueEventListener previous = friendRequestListeners.put(uid, listener);
        if (previous != null) {
            ref.removeEventListener(previous);
        }
        ref.addValueEventListener(listener);
    }

    public void stopObservingFriendRequests(String uid) {
        ValueEventListener listener = friendRequestListeners.remove(uid);
        if (listener != null) {
            root.child("friendRequests").child(uid).removeEventListener(listener);
        }
    }

    public void loadFriends(String uid, ListCallback<String> callback) {
        root.child("friends").child(uid).get().addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                callback.onError(task.getException());
                return;
            }
            List<String> friends = new ArrayList<>();
            for (DataSnapshot child : task.getResult().getChildren()) {
                if (Boolean.TRUE.equals(child.getValue(Boolean.class))
                        && child.getKey() != null) {
                    friends.add(child.getKey());
                }
            }
            callback.onSuccess(friends);
        });
    }

    public void observeFriends(String uid, ListCallback<String> callback) {
        DatabaseReference ref = root.child("friends").child(uid);
        ValueEventListener listener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<String> friends = new ArrayList<>();
                for (DataSnapshot child : snapshot.getChildren()) {
                    if (Boolean.TRUE.equals(child.getValue(Boolean.class))
                            && child.getKey() != null) {
                        friends.add(child.getKey());
                    }
                }
                callback.onSuccess(friends);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                callback.onError(error.toException());
            }
        };
        ValueEventListener previous = friendListeners.put(uid, listener);
        if (previous != null) {
            ref.removeEventListener(previous);
        }
        ref.addValueEventListener(listener);
    }

    public void stopObservingFriends(String uid) {
        ValueEventListener listener = friendListeners.remove(uid);
        if (listener != null) {
            root.child("friends").child(uid).removeEventListener(listener);
        }
    }

    public void removeFriend(String uid, String friendUid, Callback<Void> callback) {
        if (!FirebasePlayerIdentity.isCurrentPlayer(uid)
                || friendUid == null || uid.equals(friendUid)) {
            callback.onError(new IllegalArgumentException("Invalid friend"));
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("friends/" + uid + "/" + friendUid, null);
        updates.put("friends/" + friendUid + "/" + uid, null);
        root.updateChildren(updates).addOnCompleteListener(task -> complete(task, callback));
    }

    public void loadHistory(String uid, ListCallback<MatchHistory> callback) {
        root.child("users").child(uid).child("history").get()
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        callback.onError(task.getException());
                        return;
                    }

                    List<MatchHistory> history = new ArrayList<>();
                    for (DataSnapshot child : task.getResult().getChildren()) {
                        MatchHistory item = child.getValue(MatchHistory.class);
                        if (item != null) {
                            history.add(item);
                        }
                    }
                    callback.onSuccess(history);
                });
    }

    public void loadFriendStats(String uid, Callback<GameStats> callback) {
                root.child("friendStats").child(uid).get().addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        callback.onError(task.getException());
                        return;
                    }

                    DataSnapshot snapshot = task.getResult();
                    Integer gamesPlayed = snapshot.child("gamesPlayed").getValue(Integer.class);
                    Integer gamesWon = snapshot.child("gamesWon").getValue(Integer.class);
                    Integer gamesLost = snapshot.child("gamesLost").getValue(Integer.class);
                    callback.onSuccess(new GameStats(
                            gamesPlayed == null ? 0 : gamesPlayed,
                            gamesWon == null ? 0 : gamesWon,
                            gamesLost == null ? 0 : gamesLost));
                });
    }

    public void refreshFriendStats(String uid, Callback<Void> callback) {
                loadHistory(uid, new ListCallback<MatchHistory>() {
                    @Override
                    public void onSuccess(List<MatchHistory> history) {
                        int gamesWon = 0;
                        for (MatchHistory match : history) {
                            if (match.won) {
                                gamesWon++;
                            }
                        }
                        Map<String, Object> stats = new HashMap<>();
                        stats.put("gamesPlayed", history.size());
                        stats.put("gamesWon", gamesWon);
                        stats.put("gamesLost", history.size() - gamesWon);
                        root.child("friendStats").child(uid).setValue(stats)
                                .addOnCompleteListener(task -> complete(task, callback));
                    }

                    @Override
                    public void onError(Exception error) {
                        callback.onError(error);
                    }
                });
    }

    public void loadUsername(String uid, Callback<String> callback) {
        root.child("users").child(uid).child("username").get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        callback.onSuccess(task.getResult().getValue(String.class));
                    } else {
                        callback.onError(task.getException());
                    }
                });
    }

    public void addHistory(String uid, MatchHistory history, Callback<Void> callback) {
        if (!FirebasePlayerIdentity.isCurrentPlayer(uid)) {
            callback.onError(new IllegalStateException("Not signed in"));
            return;
        }

        root.child("users").child(uid).child("history").child(history.matchId)
                .setValue(history).addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        callback.onError(task.getException());
                        return;
                    }
                    refreshFriendStats(uid, callback);
                });
    }

    public void createChallenge(String hostUid, String targetUid,
                                Callback<FriendChallenge> callback) {
        if (!FirebasePlayerIdentity.isCurrentPlayer(hostUid)
                || targetUid == null || hostUid.equals(targetUid)) {
            callback.onError(new IllegalArgumentException("Invalid challenge"));
            return;
        }
        root.child("friends").child(hostUid).child(targetUid).get()
                .addOnCompleteListener(friendTask -> {
                    if (!friendTask.isSuccessful()) {
                        callback.onError(friendTask.getException());
                        return;
                    }
                    if (!Boolean.TRUE.equals(friendTask.getResult().getValue(Boolean.class))) {
                        callback.onError(new IllegalStateException(
                                "You can only challenge an accepted friend"));
                        return;
                    }
                    createChallengeLobby(hostUid, targetUid, callback);
                });
    }

    private void createChallengeLobby(String hostUid, String targetUid,
                                      Callback<FriendChallenge> callback) {
        new FirebaseRealtimeGameRepository().createLobby(hostUid,
                new FirebaseGameRepository.Callback<Lobby>() {
                    @Override
                    public void onSuccess(Lobby lobby) {
                        FriendChallenge challenge = new FriendChallenge(
                                hostUid, lobby.id, System.currentTimeMillis());
                        root.child("challenges").child(targetUid).child(hostUid)
                                .setValue(challenge)
                                .addOnCompleteListener(task -> {
                                    if (task.isSuccessful()) {
                                        callback.onSuccess(challenge);
                                    } else {
                                        callback.onError(task.getException());
                                    }
                                });
                    }

                    @Override
                    public void onError(Exception error) {
                        callback.onError(error);
                    }
                });
    }

    public void observeChallenges(String uid, ListCallback<FriendChallenge> callback) {
        DatabaseReference ref = root.child("challenges").child(uid);
        ValueEventListener listener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<FriendChallenge> challenges = new ArrayList<>();
                for (DataSnapshot child : snapshot.getChildren()) {
                    FriendChallenge challenge = child.getValue(FriendChallenge.class);
                    if (challenge != null && !"REJECTED".equals(challenge.status)) {
                        challenges.add(challenge);
                    }
                }
                callback.onSuccess(challenges);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                callback.onError(error.toException());
            }
        };
        ValueEventListener previous = challengeListeners.put(uid, listener);
        if (previous != null) {
            ref.removeEventListener(previous);
        }
        ref.addValueEventListener(listener);
    }

    public void stopObservingChallenges(String uid) {
        ValueEventListener listener = challengeListeners.remove(uid);
        if (listener != null) {
            root.child("challenges").child(uid).removeEventListener(listener);
        }
    }

    public void removeChallenge(String uid, String hostUid, Callback<Void> callback) {
        root.child("challenges").child(uid).child(hostUid).removeValue()
                .addOnCompleteListener(task -> complete(task, callback));
    }

    public void cancelChallenge(String hostUid, String targetUid, String lobbyId,
                                Callback<Void> callback) {
        if (!FirebasePlayerIdentity.isCurrentPlayer(hostUid)
                || targetUid == null || targetUid.equals(hostUid)) {
            callback.onError(new IllegalArgumentException("Invalid challenge"));
            return;
        }
        FirebaseRealtimeGameRepository gameRepository =
                new FirebaseRealtimeGameRepository();
        gameRepository.cancelWaitingLobby(
                lobbyId, hostUid, new FirebaseGameRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void value) {
                        removeChallenge(targetUid, hostUid,
                                new FirebaseAccountRepository.Callback<Void>() {
                                    @Override
                                    public void onSuccess(Void removed) {
                                        deleteEndedChallengeLobby(gameRepository, lobbyId,
                                                hostUid, hostUid, callback);
                                    }

                                    @Override
                                    public void onError(Exception error) {
                                        callback.onError(error);
                                    }
                                });
                    }

                    @Override
                    public void onError(Exception error) {
                        callback.onError(error);
                    }
                });
    }

    public void rejectChallenge(String targetUid, String hostUid, String lobbyId,
                                Callback<Void> callback) {
        if (!FirebasePlayerIdentity.isCurrentPlayer(targetUid)
                || hostUid == null || hostUid.equals(targetUid)
                || lobbyId == null) {
            callback.onError(new IllegalArgumentException("Invalid challenge"));
            return;
        }
        DatabaseReference challengeRef = root.child("challenges")
                .child(targetUid).child(hostUid);
        challengeRef.get().addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                callback.onError(task.getException());
                return;
            }
            FriendChallenge challenge = task.getResult().getValue(FriendChallenge.class);
            if (challenge == null || !lobbyId.equals(challenge.lobbyId)) {
                callback.onError(new IllegalStateException("Challenge no longer exists"));
                return;
            }
            challengeRef.child("status").setValue("REJECTED")
                    .addOnCompleteListener(statusTask -> {
                        if (!statusTask.isSuccessful()) {
                            callback.onError(statusTask.getException());
                            return;
                        }
                        new FirebaseRealtimeGameRepository().rejectChallengeLobby(
                                lobbyId, hostUid, targetUid,
                                new FirebaseGameRepository.Callback<Void>() {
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
        });
    }

    private void deleteEndedChallengeLobby(
            FirebaseRealtimeGameRepository gameRepository,
            String lobbyId, String hostUid, String actorUid, Callback<Void> callback) {
        gameRepository.deleteEndedChallengeLobby(
                lobbyId, hostUid, actorUid, new FirebaseGameRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void value) {
                        callback.onSuccess(null);
                    }

                    @Override
                    public void onError(Exception error) {
                        callback.onError(error);
                    }
                });
    }

    private static void complete(com.google.android.gms.tasks.Task<Void> task,
                                 Callback<Void> callback) {
        if (task.isSuccessful()) {
            callback.onSuccess(null);
        } else {
            callback.onError(task.getException());
        }
    }
}
