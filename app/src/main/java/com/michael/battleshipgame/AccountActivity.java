package com.michael.battleshipgame;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.google.android.material.tabs.TabLayout;
import com.google.android.material.color.MaterialColors;
import com.google.firebase.auth.FirebaseUser;
import com.michael.battleshipgame.game.GameActivity;
import com.michael.battleshipgame.multiplayer.FirebaseAccountRepository;
import com.michael.battleshipgame.multiplayer.FirebaseAuthManager;
import com.michael.battleshipgame.multiplayer.FirebaseGameRepository;
import com.michael.battleshipgame.multiplayer.FirebaseRealtimeGameRepository;
import com.michael.battleshipgame.multiplayer.FriendChallenge;
import com.michael.battleshipgame.multiplayer.MatchHistory;

import java.text.DateFormat;
import java.util.Date;

/** Material-styled account, friends, and match-history screen. */
public class AccountActivity extends AppCompatActivity {
    public static final String EXTRA_FRIENDS_ONLY =
            "com.michael.battleshipgame.extra.FRIENDS_ONLY";
    private FirebaseAuthManager auth;
    private FirebaseAccountRepository accounts;
    private TextView status;
    private LinearLayout authChoice;
    private com.google.android.material.card.MaterialCardView authForm;
    private LinearLayout accountContent;
    private LinearLayout profilePanel;
    private LinearLayout historyPanel;
    private LinearLayout friendsPanel;
    private boolean registering;
    private String observedChallengeUid;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), true);
        getWindow().setSoftInputMode(
                android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        auth = new FirebaseAuthManager();
        accounts = new FirebaseAccountRepository();
        setContentView(R.layout.activity_account);

        status = findViewById(R.id.statusText);
        authChoice = findViewById(R.id.authChoice);
        authForm = findViewById(R.id.authFormCard);
        accountContent = findViewById(R.id.accountContent);
        profilePanel = findViewById(R.id.profilePanel);
        historyPanel = findViewById(R.id.historyPanel);
        friendsPanel = findViewById(R.id.friendsPanel);

        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        findViewById(R.id.loginButton).setOnClickListener(v -> showAuthForm(false));
        findViewById(R.id.signUpButton).setOnClickListener(v -> showAuthForm(true));
        findViewById(R.id.backToAuthChoiceButton).setOnClickListener(v -> showAuthChoice());
        showCurrentSession();
    }

    private void showCurrentSession() {
        FirebaseUser user = auth.getDurableUser();
        if (user == null) {
            showAuthChoice();
        } else {
            showAccount(user);
        }
    }

    private void showAuthChoice() {
        authChoice.setVisibility(View.VISIBLE);
        authForm.setVisibility(View.GONE);
        accountContent.setVisibility(View.GONE);
        status.setText("");
    }

    private void showAuthForm(boolean signUp) {
        registering = signUp;
        authChoice.setVisibility(View.GONE);
        authForm.setVisibility(View.VISIBLE);
        accountContent.setVisibility(View.GONE);
        ((TextView) findViewById(R.id.authFormTitle)).setText(
                signUp ? R.string.sign_up : R.string.login);
        ((Button) findViewById(R.id.submitAuthButton)).setText(
                signUp ? R.string.create_account : R.string.login);
        findViewById(R.id.signUpUsernameLayout).setVisibility(
                signUp ? View.VISIBLE : View.GONE);
        status.setText("");
        findViewById(R.id.submitAuthButton).setOnClickListener(v -> authenticate());
    }

    private void authenticate() {
        String email = ((android.widget.EditText) findViewById(R.id.emailInput))
                .getText().toString();
        String password = ((android.widget.EditText) findViewById(R.id.passwordInput))
                .getText().toString();
        status.setText(R.string.account_connecting);
        FirebaseAuthManager.AuthCallback callback = new FirebaseAuthManager.AuthCallback() {
            @Override
            public void onSuccess(FirebaseUser user) {
                if (!registering) {
                    showAccount(user);
                    return;
                }
                String username = ((android.widget.EditText) findViewById(
                        R.id.signUpUsernameInput)).getText().toString().trim();
                accounts.saveProfile(user.getUid(), username,
                        new FirebaseAccountRepository.Callback<Void>() {
                            @Override
                            public void onSuccess(Void value) {
                                showAccount(user);
                            }

                            @Override
                            public void onError(Exception error) {
                                status.setText(error.getMessage() == null
                                        ? getString(R.string.username_save_failed)
                                        : error.getMessage());
                            }
                        });
            }

            @Override
            public void onError(Exception error) {
                status.setText(error.getMessage() == null
                        ? getString(R.string.authentication_failed) : error.getMessage());
            }
        };
        if (registering) {
            auth.register(email, password, callback);
        } else {
            auth.signIn(email, password, callback);
        }
    }

    private void showAccount(FirebaseUser user) {
        authChoice.setVisibility(View.GONE);
        authForm.setVisibility(View.GONE);
        accountContent.setVisibility(View.VISIBLE);
        status.setText("");
        ((TextView) findViewById(R.id.accountEmailText)).setText(user.getEmail());

        TabLayout tabs = findViewById(R.id.accountTabs);
        if (tabs.getTabCount() == 0) {
            tabs.addTab(tabs.newTab().setText(R.string.account));
            tabs.addTab(tabs.newTab().setText(R.string.history));
            tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
                @Override public void onTabSelected(TabLayout.Tab tab) {
                    boolean history = tab.getPosition() == 1;
                    profilePanel.setVisibility(history ? View.GONE : View.VISIBLE);
                    historyPanel.setVisibility(history ? View.VISIBLE : View.GONE);
                }

                @Override public void onTabUnselected(TabLayout.Tab tab) {
                }

                @Override public void onTabReselected(TabLayout.Tab tab) {
                }
            });
        }
        findViewById(R.id.signOutButton).setOnClickListener(v -> {
            auth.signOut();
            showAuthChoice();
        });
        findViewById(R.id.changePasswordButton).setOnClickListener(v -> {
            String password = ((android.widget.EditText) findViewById(
                    R.id.newPasswordInput)).getText().toString();
            auth.changePassword(password, new FirebaseAuthManager.AuthCallback() {
                @Override public void onSuccess(FirebaseUser updatedUser) {
                    status.setText(R.string.password_updated);
                    ((android.widget.EditText) findViewById(
                            R.id.newPasswordInput)).setText("");
                }

                @Override public void onError(Exception error) {
                    showError(error);
                }
            });
        });
        accounts.loadUsername(user.getUid(), new FirebaseAccountRepository.Callback<String>() {
            @Override public void onSuccess(String username) {
                ((TextView) findViewById(R.id.accountUsernameText)).setText(
                        username == null
                                ? getString(R.string.username_not_set)
                                : getString(R.string.username_label, username));
            }

            @Override public void onError(Exception error) {
                ((TextView) findViewById(R.id.accountUsernameText)).setText(
                        R.string.username_not_set);
            }
        });
        loadHistory(user.getUid());
    }

    private void setupFriends(FirebaseUser user) {
        android.widget.EditText friendInput = findViewById(R.id.friendNameInput);
        findViewById(R.id.addFriendButton).setOnClickListener(v ->
                accounts.findUser(friendInput.getText().toString(), new FirebaseAccountRepository.Callback<String>() {
                    @Override public void onSuccess(String target) {
                        if (target == null) status.setText(R.string.user_not_found);
                        else accounts.sendFriendRequest(user.getUid(), target, resultCallback());
                    }
                    @Override public void onError(Exception error) { showError(error); }
                }));
        findViewById(R.id.challengeFriendButton).setOnClickListener(v ->
                accounts.findUser(friendInput.getText().toString(), new FirebaseAccountRepository.Callback<String>() {
                    @Override public void onSuccess(String target) {
                        if (target == null) {
                            status.setText(R.string.user_not_found);
                        } else {
                            accounts.createChallenge(user.getUid(), target,
                                    new FirebaseAccountRepository.Callback<FriendChallenge>() {
                                        @Override public void onSuccess(FriendChallenge challenge) {
                                            status.setText(R.string.challenge_sent);
                                            openGame(challenge.lobbyId, user.getUid(), true,
                                                    target);
                                        }
                                        @Override public void onError(Exception error) { showError(error); }
                                    });
                        }
                    }
                    @Override public void onError(Exception error) { showError(error); }
                }));
        loadRequests(user);
        loadChallenges(user);
    }

    private void loadRequests(FirebaseUser user) {
        LinearLayout container = findViewById(R.id.requestsContainer);
        container.removeAllViews();
        accounts.loadFriendRequests(user.getUid(),
                new FirebaseAccountRepository.ListCallback<String>() {
                    @Override public void onSuccess(java.util.List<String> values) {
                        for (String requester : values) {
                            TextView requesterName = PendingActionRow.add(
                                    AccountActivity.this, container,
                                    getString(R.string.username_not_set),
                                    v -> accounts.respondToFriendRequest(user.getUid(), requester,
                                            true, new FirebaseAccountRepository.Callback<Void>() {
                                                @Override public void onSuccess(Void value) {
                                                    status.setText(R.string.action_saved);
                                                    loadRequests(user);
                                                }
                                                @Override public void onError(Exception error) {
                                                    showError(error);
                                                }
                                            }),
                                    v -> accounts.respondToFriendRequest(user.getUid(), requester,
                                            false, new FirebaseAccountRepository.Callback<Void>() {
                                                @Override public void onSuccess(Void value) {
                                                    status.setText(R.string.action_saved);
                                                    loadRequests(user);
                                                }
                                                @Override public void onError(Exception error) {
                                                    showError(error);
                                                }
                                            }));
                            loadRequesterUsername(requester, requesterName);
                        }
                        if (values.isEmpty()) addEmpty(container, R.string.no_pending_requests);
                    }
                    @Override public void onError(Exception error) { showError(error); }
                });
    }

    private void loadChallenges(FirebaseUser user) {
        LinearLayout container = findViewById(R.id.challengesContainer);
        container.removeAllViews();
        observedChallengeUid = user.getUid();
        accounts.observeChallenges(user.getUid(),
                new FirebaseAccountRepository.ListCallback<FriendChallenge>() {
                    @Override public void onSuccess(java.util.List<FriendChallenge> values) {
                        container.removeAllViews();
                        for (FriendChallenge challenge : values) {
                            TextView hostName = PendingActionRow.add(
                                    AccountActivity.this, container,
                                    getString(R.string.username_not_set),
                                    v -> new FirebaseRealtimeGameRepository()
                                            .joinLobby(challenge.lobbyId, user.getUid(),
                                                    new FirebaseGameRepository.Callback<com.michael.battleshipgame.multiplayer.Lobby>() {
                                                        @Override public void onSuccess(com.michael.battleshipgame.multiplayer.Lobby lobby) {
                                                            accounts.removeChallenge(user.getUid(),
                                                                    challenge.hostUid,
                                                                    resultCallback());
                                                            openGame(lobby.id, user.getUid(), false);
                                                        }
                                                        @Override public void onError(Exception error) {
                                                            showError(error);
                                                        }
                                                    }),
                                    v -> accounts.rejectChallenge(user.getUid(),
                                            challenge.hostUid, challenge.lobbyId,
                                            new FirebaseAccountRepository.Callback<Void>() {
                                                @Override public void onSuccess(Void value) {
                                                    status.setText(R.string.action_saved);
                                                }
                                                @Override public void onError(Exception error) {
                                                    showError(error);
                                                }
                                            }));
                            loadRequesterUsername(challenge.hostUid, hostName);
                        }
                        if (values.isEmpty()) addEmpty(container, R.string.no_pending_challenges);
                    }
                    @Override public void onError(Exception error) { showError(error); }
                });
    }

    private void loadHistory(String uid) {
        TextView emptyText = findViewById(R.id.historyEmptyText);
        LinearLayout entries = findViewById(R.id.historyEntries);
        TextView playedCount = findViewById(R.id.historyPlayedCount);
        TextView winsCount = findViewById(R.id.historyWinsCount);
        TextView lossesCount = findViewById(R.id.historyLossesCount);
        emptyText.setText(R.string.history_loading);
        emptyText.setVisibility(View.VISIBLE);
        entries.removeAllViews();
        accounts.loadHistory(uid, new FirebaseAccountRepository.ListCallback<MatchHistory>() {
            @Override public void onSuccess(java.util.List<MatchHistory> values) {
                values.sort((first, second) ->
                        Long.compare(second.completedAt, first.completedAt));
                int wins = 0;
                for (MatchHistory item : values) {
                    if (item.won) wins++;
                }
                playedCount.setText(String.valueOf(values.size()));
                winsCount.setText(String.valueOf(wins));
                lossesCount.setText(String.valueOf(values.size() - wins));
                if (values.isEmpty()) {
                    emptyText.setText(R.string.no_match_history);
                    return;
                }
                for (MatchHistory item : values) {
                    View row = getLayoutInflater().inflate(
                            R.layout.history_match_row, entries, false);
                    TextView badgeLetter = row.findViewById(R.id.historyResultLetter);
                    TextView opponent = row.findViewById(R.id.historyOpponentText);
                    TextView details = row.findViewById(R.id.historyDetailsText);
                    TextView result = row.findViewById(R.id.historyResultText);
                    com.google.android.material.card.MaterialCardView badge =
                            row.findViewById(R.id.historyResultBadge);
                    int backgroundAttr = item.won
                            ? com.google.android.material.R.attr.colorPrimaryContainer
                            : com.google.android.material.R.attr.colorErrorContainer;
                    int foregroundAttr = item.won
                            ? com.google.android.material.R.attr.colorOnPrimaryContainer
                            : com.google.android.material.R.attr.colorOnErrorContainer;
                    int foreground = MaterialColors.getColor(badge, foregroundAttr);
                    badge.setCardBackgroundColor(
                            MaterialColors.getColor(badge, backgroundAttr));
                    badgeLetter.setText(item.won ? R.string.history_win_initial
                            : R.string.history_loss_initial);
                    badgeLetter.setTextColor(foreground);
                    if (item.opponentId == null || item.opponentId.trim().isEmpty()) {
                        opponent.setText(getString(R.string.history_opponent,
                                getString(R.string.anonymous_opponent)));
                    } else {
                        opponent.setText(getString(R.string.history_opponent,
                                getString(R.string.history_unknown_opponent)));
                        loadHistoryOpponent(item.opponentId, opponent);
                    }
                    String source = "friend".equals(item.source)
                            ? getString(R.string.history_friend_match)
                            : getString(R.string.history_lobby_match);
                    String date = DateFormat.getDateInstance()
                            .format(new Date(item.completedAt));
                    details.setText(getString(R.string.history_match_details, date, source));
                    result.setText(item.won ? R.string.history_win : R.string.history_loss);
                    result.setTextColor(foreground);
                    entries.addView(row);
                }
                emptyText.setVisibility(View.GONE);
            }
            @Override public void onError(Exception error) {
                emptyText.setText(R.string.history_failed);
            }
        });
    }

    private void loadHistoryOpponent(String uid, TextView opponentView) {
        accounts.loadUsername(uid, new FirebaseAccountRepository.Callback<String>() {
            @Override public void onSuccess(String username) {
                String displayName = username == null || username.trim().isEmpty()
                        ? getString(R.string.history_unknown_opponent)
                        : username.trim();
                opponentView.setText(getString(R.string.history_opponent, displayName));
            }

            @Override public void onError(Exception error) {
                showError(error);
            }
        });
    }

    private void loadRequesterUsername(String uid, TextView usernameView) {
        accounts.loadUsername(uid, new FirebaseAccountRepository.Callback<String>() {
            @Override public void onSuccess(String username) {
                usernameView.setText(username == null
                        ? getString(R.string.username_not_set) : username);
            }
            @Override public void onError(Exception error) { showError(error); }
        });
    }

    private void addEmpty(LinearLayout parent, int text) {
        TextView value = new TextView(this);
        value.setText(text);
        value.setPadding(0, 8, 0, 8);
        parent.addView(value);
    }

    private FirebaseAccountRepository.Callback<Void> resultCallback() {
        return new FirebaseAccountRepository.Callback<Void>() {
            @Override public void onSuccess(Void value) { status.setText(R.string.action_saved); }
            @Override public void onError(Exception error) { showError(error); }
        };
    }

    private void showError(Exception error) {
        status.setText(error.getMessage() == null ? getString(R.string.action_failed) : error.getMessage());
    }

    private void openGame(String lobbyId, String playerId, boolean waitForOpponent) {
        openGame(lobbyId, playerId, waitForOpponent, null);
    }

    private void openGame(String lobbyId, String playerId, boolean waitForOpponent,
                          String challengeTargetId) {
        android.content.Intent intent = new android.content.Intent(this, GameActivity.class);
        intent.putExtra(GameActivity.EXTRA_LOBBY_ID, lobbyId);
        intent.putExtra(GameActivity.EXTRA_PLAYER_ID, playerId);
        intent.putExtra(GameActivity.EXTRA_WAIT_FOR_OPPONENT, waitForOpponent);
        if (challengeTargetId != null) {
            intent.putExtra(GameActivity.EXTRA_CHALLENGE_TARGET_ID, challengeTargetId);
        }
        startActivity(intent);
    }

    @Override
    protected void onDestroy() {
        if (observedChallengeUid != null) {
            accounts.stopObservingChallenges(observedChallengeUid);
        }
        super.onDestroy();
    }
}
