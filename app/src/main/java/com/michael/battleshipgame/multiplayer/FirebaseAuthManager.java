package com.michael.battleshipgame.multiplayer;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/**
 * Provides an authenticated Firebase identity for the current app session.
 * Anonymous authentication keeps the prototype frictionless while ensuring
 * database rules can require auth != null.
 */
public class FirebaseAuthManager {
    public interface Callback {
        /** Receives the authenticated Firebase UID. */
        void onAuthenticated(String playerId);
        /** Receives an authentication failure. */
        void onError(Exception error);
    }

    public interface AuthCallback {
        void onSuccess(FirebaseUser user);
        void onError(Exception error);
    }

    private final FirebaseAuth auth;

    /** Creates a manager backed by the default FirebaseAuth instance. */
    public FirebaseAuthManager() {
        auth = FirebaseAuth.getInstance();
    }

    /** Authenticates anonymously unless Firebase already has a signed-in user. */
    public void authenticate(Callback callback) {
        FirebaseUser existingUser = auth.getCurrentUser();
        if (existingUser != null) {
            callback.onAuthenticated(existingUser.getUid());
            return;
        }

        // Firebase callbacks are asynchronous; keep all UI updates in the
        // caller's callback so this manager has no Activity lifecycle coupling.
        auth.signInAnonymously()
                .addOnSuccessListener(result -> {
                    FirebaseUser user = result.getUser();
                    if (user == null) {
                        callback.onError(new IllegalStateException(
                                "Firebase did not return a player identity"));
                        return;
                    }
                    callback.onAuthenticated(user.getUid());
                })
                .addOnFailureListener(callback::onError);
    }

    /** Creates a durable email/password account. */
    public void register(String email, String password, AuthCallback callback) {
        auth.createUserWithEmailAndPassword(email.trim(), password)
                .addOnSuccessListener(result -> {
                    FirebaseUser user = result.getUser();
                    if (user == null) {
                        callback.onError(new IllegalStateException(
                                "Firebase did not return the new account"));
                    } else {
                        callback.onSuccess(user);
                    }
                })
                .addOnFailureListener(callback::onError);
    }

    /** Signs in to an existing durable account. */
    public void signIn(String email, String password, AuthCallback callback) {
        auth.signInWithEmailAndPassword(email.trim(), password)
                .addOnSuccessListener(result -> {
                    FirebaseUser user = result.getUser();
                    if (user == null) {
                        callback.onError(new IllegalStateException(
                                "Firebase did not return the account"));
                    } else {
                        callback.onSuccess(user);
                    }
                })
                .addOnFailureListener(callback::onError);
    }

    /** Ends the current Firebase session. */
    public void signOut() {
        auth.signOut();
    }

    /** Changes the password for the currently signed-in durable account. */
    public void changePassword(String password, AuthCallback callback) {
        FirebaseUser user = getDurableUser();
        if (user == null) {
            callback.onError(new IllegalStateException("No account is signed in"));
            return;
        }
        user.updatePassword(password)
                .addOnSuccessListener(value -> callback.onSuccess(user))
                .addOnFailureListener(callback::onError);
    }

    /** Returns the current durable account, or null for signed-out/anonymous sessions. */
    public FirebaseUser getDurableUser() {
        FirebaseUser user = auth.getCurrentUser();
        return user != null && !user.isAnonymous() ? user : null;
    }
}
