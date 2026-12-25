package com.michael.battleshipgame.multiplayer;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.tabs.TabLayout;
import com.michael.battleshipgame.AccountActivity;
import com.michael.battleshipgame.PendingActionRow;
import com.michael.battleshipgame.R;
import com.michael.battleshipgame.game.GameActivity;
import java.util.HashMap;
import java.util.Map;

/** Lobby entry point for authenticated Firebase multiplayer sessions. */
public class LobbyActivity extends AppCompatActivity {
  private FirebaseGameRepository repository;
  private FirebaseAuthManager authManager;
  private final FirebaseAccountRepository accounts = new FirebaseAccountRepository();
  private EditText lobbyIdInput;
  private TextView status;
  private TextView lobbyCodeText;
  private View waitingPanel;
  private Button createButton;
  private Button joinButton;
  private Button copyCodeButton;
  private View friendsCard;
  private View friendsLoginPrompt;
  private View friendsContent;
  private View joinBattleCard;
  private View createBattleCard;
  private TabLayout multiplayerTabs;
  private LinearLayout friendsContainer;
  private LinearLayout requestsContainer;
  private LinearLayout challengesContainer;
  private String playerId;
  private String activeLobbyId;
  private String friendsLoadedUid;
  private boolean authenticationComplete;
  private boolean authenticationInProgress;
  private boolean refreshAuthOnResume;
  private boolean gameScreenOpened;

  /** Initializes Firebase callbacks and the create/join lobby controls. */
  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    WindowCompat.setDecorFitsSystemWindows(getWindow(), true);
    getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    repository = new FirebaseRealtimeGameRepository();
    authManager = new FirebaseAuthManager();
    setContentView(R.layout.activity_lobby);
    View backButton = findViewById(R.id.backButton);
    status = findViewById(R.id.statusText);
    lobbyIdInput = findViewById(R.id.lobbyIdInput);
    ScrollView lobbyScrollView = findViewById(R.id.lobbyScrollView);
    lobbyCodeText = findViewById(R.id.lobbyCodeText);
    waitingPanel = findViewById(R.id.waitingPanel);
    createButton = findViewById(R.id.createButton);
    joinButton = findViewById(R.id.joinButton);
    copyCodeButton = findViewById(R.id.copyCodeButton);
    friendsCard = findViewById(R.id.friendsCard);
    friendsLoginPrompt = findViewById(R.id.friendsLoginPrompt);
    friendsContent = findViewById(R.id.friendsContent);
    joinBattleCard = findViewById(R.id.joinBattleCard);
    createBattleCard = findViewById(R.id.createBattleCard);
    multiplayerTabs = findViewById(R.id.multiplayerTabs);
    friendsContainer = findViewById(R.id.friendsContainer);
    requestsContainer = findViewById(R.id.requestsContainer);
    challengesContainer = findViewById(R.id.challengesContainer);
    createButton.setEnabled(false);
    joinButton.setEnabled(false);
    copyCodeButton.setOnClickListener(v -> copyLobbyCode());
    createButton.setOnClickListener(v -> createLobby());
    joinButton.setOnClickListener(v -> joinLobby());
    findViewById(R.id.friendsLoginButton).setOnClickListener(v -> openAccountAuth(false));
    findViewById(R.id.friendsSignUpButton).setOnClickListener(v -> openAccountAuth(true));
    findViewById(R.id.addFriendButton).setOnClickListener(v -> showAddFriendDialog());
    lobbyIdInput.setOnFocusChangeListener(
        (v, hasFocus) -> {
          if (hasFocus) {
            lobbyScrollView.post(() -> lobbyScrollView.smoothScrollTo(0, lobbyIdInput.getBottom()));
          }
        });
    backButton.setOnClickListener(v -> leaveLobby());
    setupLobbyTabs();
    authenticate();
  }

  private void setupLobbyTabs() {
    multiplayerTabs.removeAllTabs();
    multiplayerTabs.addTab(multiplayerTabs.newTab().setText(R.string.lobby_tab));
    multiplayerTabs.addTab(multiplayerTabs.newTab().setText(R.string.friends));
    multiplayerTabs.clearOnTabSelectedListeners();
    multiplayerTabs.addOnTabSelectedListener(
        new TabLayout.OnTabSelectedListener() {
          @Override
          public void onTabSelected(TabLayout.Tab tab) {
            boolean friends = tab.getPosition() == 1;
            joinBattleCard.setVisibility(friends ? View.GONE : View.VISIBLE);
            createBattleCard.setVisibility(friends ? View.GONE : View.VISIBLE);
            friendsCard.setVisibility(friends ? View.VISIBLE : View.GONE);
          }

          @Override
          public void onTabUnselected(TabLayout.Tab tab) {}

          @Override
          public void onTabReselected(TabLayout.Tab tab) {}
        });
    multiplayerTabs.selectTab(multiplayerTabs.getTabAt(0));
  }

  private void openAccountAuth(boolean signUp) {
    refreshAuthOnResume = true;
    android.content.Intent intent = new android.content.Intent(this, AccountActivity.class);
    intent.putExtra(AccountActivity.EXTRA_START_AUTH_FORM, signUp);
    startActivity(intent);
  }

  private void authenticate() {
    // Authentication completes asynchronously; buttons remain disabled
    // until a UID exists for repository authorization checks.
    authenticationInProgress = true;
    authManager.authenticate(
        new FirebaseAuthManager.Callback() {
          @Override
          public void onAuthenticated(String authenticatedPlayerId) {
            authenticationInProgress = false;
            authenticationComplete = true;
            playerId = authenticatedPlayerId;
            setLobbyActionsEnabled(true);
            status.setText(R.string.connected_lobby_prompt);
            updateFriendsAccess();
          }

          @Override
          public void onError(Exception error) {
            authenticationInProgress = false;
            showRepositoryError(error);
          }
        });
  }

  private void updateFriendsAccess() {
    com.google.firebase.auth.FirebaseUser user = authManager.getDurableUser();
    boolean signedIn = user != null;
    friendsLoginPrompt.setVisibility(signedIn ? View.GONE : View.VISIBLE);
    friendsContent.setVisibility(signedIn ? View.VISIBLE : View.GONE);
    if (!signedIn || user.getUid().equals(friendsLoadedUid)) {
      return;
    }
    friendsLoadedUid = user.getUid();
    accountRepository()
        .refreshFriendStats(
            playerId,
            new FirebaseAccountRepository.Callback<Void>() {
              @Override
              public void onSuccess(Void value) {}

              @Override
              public void onError(Exception error) {
                showRepositoryError(error);
              }
            });
    observeFriends();
    observeFriendRequests();
    loadChallenges();
  }

  @Override
  protected void onResume() {
    super.onResume();
    if (refreshAuthOnResume && authenticationComplete && !authenticationInProgress) {
      refreshAuthOnResume = false;
      authenticate();
    }
  }

  private FirebaseAccountRepository accountRepository() {
    return accounts;
  }

  private void showAddFriendDialog() {
    View dialogView = getLayoutInflater().inflate(R.layout.dialog_add_friend, null);
    EditText usernameInput = dialogView.findViewById(R.id.friendNameInput);
    androidx.appcompat.app.AlertDialog dialog =
        new MaterialAlertDialogBuilder(this)
            .setTitle(R.string.add_friend_title)
            .setView(dialogView)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.send_friend_request, null)
            .create();
    dialog.setOnShowListener(
        ignored ->
            dialog
                .getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(
                    v -> {
                      String username = usernameInput.getText().toString().trim();
                      if (username.isEmpty()) {
                        usernameInput.setError(getString(R.string.username_required));
                        return;
                      }
                      sendFriendRequest(username, dialog);
                    }));
    dialog.show();
  }

  private void sendFriendRequest(String username, androidx.appcompat.app.AlertDialog dialog) {
    if (username.isEmpty()) {
      return;
    }
    accountRepository()
        .findUser(
            username,
            new FirebaseAccountRepository.Callback<String>() {
              @Override
              public void onSuccess(String targetUid) {
                if (targetUid == null) {
                  status.setText(R.string.user_not_found);
                } else {
                  accountRepository()
                      .sendFriendRequest(
                          playerId,
                          targetUid,
                          new FirebaseAccountRepository.Callback<Void>() {
                            @Override
                            public void onSuccess(Void value) {
                              status.setText(R.string.action_saved);
                              dialog.dismiss();
                            }

                            @Override
                            public void onError(Exception error) {
                              showRepositoryError(error);
                            }
                          });
                }
              }

              @Override
              public void onError(Exception error) {
                showRepositoryError(error);
              }
            });
  }

  private void challengeFriend(String friendUid) {
    accountRepository()
        .createChallenge(
            playerId,
            friendUid,
            new FirebaseAccountRepository.Callback<FriendChallenge>() {
              @Override
              public void onSuccess(FriendChallenge challenge) {
                status.setText(R.string.challenge_sent);
                openGame(challenge.lobbyId, playerId, true, friendUid);
              }

              @Override
              public void onError(Exception error) {
                showRepositoryError(error);
              }
            });
  }

  private FirebaseAccountRepository.Callback<Void> operationCallback() {
    return new FirebaseAccountRepository.Callback<Void>() {
      @Override
      public void onSuccess(Void value) {
        status.setText(R.string.action_saved);
      }

      @Override
      public void onError(Exception error) {
        showRepositoryError(error);
      }
    };
  }

  private void observeFriends() {
    accountRepository()
        .observeFriends(
            playerId,
            new FirebaseAccountRepository.ListCallback<String>() {
              @Override
              public void onSuccess(java.util.List<String> values) {
                friendsContainer.removeAllViews();
                Map<String, View> friendRows = new HashMap<>();
                for (String friendUid : values) {
                  View row =
                      getLayoutInflater().inflate(R.layout.friend_row, friendsContainer, false);
                  TextView friendName = row.findViewById(R.id.friendUsername);
                  row.findViewById(R.id.challengeFriendButton)
                      .setOnClickListener(v -> challengeFriend(friendUid));
                  row.findViewById(R.id.removeFriendButton)
                      .setOnClickListener(v -> confirmRemoveFriend(friendUid));
                  friendsContainer.addView(row);
                  friendRows.put(friendUid, row);
                  loadRequesterUsername(friendUid, friendName);
                }
                if (values.isEmpty()) {
                  addEmpty(friendsContainer, R.string.no_friends);
                  return;
                }
                accountRepository()
                    .loadHistory(
                        playerId,
                        new FirebaseAccountRepository.ListCallback<MatchHistory>() {
                          @Override
                          public void onSuccess(java.util.List<MatchHistory> history) {
                            for (Map.Entry<String, View> friendRow : friendRows.entrySet()) {
                              int gamesPlayed = 0;
                              int gamesWon = 0;
                              for (MatchHistory match : history) {
                                if (friendRow.getKey().equals(match.opponentId)) {
                                  gamesPlayed++;
                                  if (match.won) gamesWon++;
                                }
                              }
                              setFriendStats(
                                  friendRow.getValue(),
                                  gamesPlayed,
                                  gamesWon,
                                  gamesPlayed - gamesWon);
                            }
                          }

                          @Override
                          public void onError(Exception error) {
                            for (View row : friendRows.values()) {
                              setFriendStats(row, null, null, null);
                            }
                            showRepositoryError(error);
                          }
                        });
              }

              @Override
              public void onError(Exception error) {
                showRepositoryError(error);
              }
            });
  }

  private void setFriendStats(View row, Integer gamesPlayed, Integer gamesWon, Integer gamesLost) {
    ((TextView) row.findViewById(R.id.friendGamesCount))
        .setText(gamesPlayed == null ? "—" : String.valueOf(gamesPlayed));
    ((TextView) row.findViewById(R.id.friendWinsCount))
        .setText(gamesWon == null ? "—" : String.valueOf(gamesWon));
    ((TextView) row.findViewById(R.id.friendLossesCount))
        .setText(gamesLost == null ? "—" : String.valueOf(gamesLost));
  }

  private void confirmRemoveFriend(String friendUid) {
    new MaterialAlertDialogBuilder(this)
        .setTitle(R.string.remove_friend)
        .setMessage(R.string.confirm_remove_friend)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(
            R.string.remove_friend,
            (dialog, which) ->
                accountRepository()
                    .removeFriend(
                        playerId,
                        friendUid,
                        new FirebaseAccountRepository.Callback<Void>() {
                          @Override
                          public void onSuccess(Void value) {
                            status.setText(R.string.action_saved);
                          }

                          @Override
                          public void onError(Exception error) {
                            showRepositoryError(error);
                          }
                        }))
        .show();
  }

  private void observeFriendRequests() {
    accountRepository()
        .observeFriendRequests(
            playerId,
            new FirebaseAccountRepository.ListCallback<String>() {
              @Override
              public void onSuccess(java.util.List<String> values) {
                requestsContainer.removeAllViews();
                for (String requester : values) {
                  TextView requesterName =
                      PendingActionRow.add(
                          LobbyActivity.this,
                          requestsContainer,
                          getString(R.string.username_not_set),
                          v ->
                              accountRepository()
                                  .respondToFriendRequest(
                                      playerId, requester, true, operationCallback()),
                          v ->
                              accountRepository()
                                  .respondToFriendRequest(
                                      playerId, requester, false, operationCallback()));
                  loadRequesterUsername(requester, requesterName);
                }
                if (values.isEmpty()) addEmpty(requestsContainer, R.string.no_pending_requests);
              }

              @Override
              public void onError(Exception error) {
                showRepositoryError(error);
              }
            });
  }

  private void loadChallenges() {
    challengesContainer.removeAllViews();
    accountRepository()
        .observeChallenges(
            playerId,
            new FirebaseAccountRepository.ListCallback<FriendChallenge>() {
              @Override
              public void onSuccess(java.util.List<FriendChallenge> values) {
                challengesContainer.removeAllViews();
                for (FriendChallenge challenge : values) {
                  TextView hostName =
                      PendingActionRow.add(
                          LobbyActivity.this,
                          challengesContainer,
                          getString(R.string.username_not_set),
                          v ->
                              repository.joinLobby(
                                  challenge.lobbyId,
                                  playerId,
                                  new FirebaseGameRepository.Callback<Lobby>() {
                                    @Override
                                    public void onSuccess(Lobby lobby) {
                                      accountRepository()
                                          .removeChallenge(
                                              playerId, challenge.hostUid, operationCallback());
                                      openGame(lobby.id, playerId);
                                    }

                                    @Override
                                    public void onError(Exception error) {
                                      showRepositoryError(error);
                                    }
                                  }),
                          v ->
                              accountRepository()
                                  .rejectChallenge(
                                      playerId,
                                      challenge.hostUid,
                                      challenge.lobbyId,
                                      new FirebaseAccountRepository.Callback<Void>() {
                                        @Override
                                        public void onSuccess(Void value) {
                                          status.setText(R.string.action_saved);
                                        }

                                        @Override
                                        public void onError(Exception error) {
                                          showRepositoryError(error);
                                        }
                                      }));
                  loadRequesterUsername(challenge.hostUid, hostName);
                }
                if (values.isEmpty()) addEmpty(challengesContainer, R.string.no_pending_challenges);
              }

              @Override
              public void onError(Exception error) {
                showRepositoryError(error);
              }
            });
  }

  private void loadRequesterUsername(String uid, TextView usernameView) {
    accountRepository()
        .loadUsername(
            uid,
            new FirebaseAccountRepository.Callback<String>() {
              @Override
              public void onSuccess(String username) {
                usernameView.setText(
                    username == null ? getString(R.string.username_not_set) : username);
              }

              @Override
              public void onError(Exception error) {
                showRepositoryError(error);
              }
            });
  }

  private void addEmpty(LinearLayout parent, int message) {
    TextView text = new TextView(LobbyActivity.this);
    text.setText(message);
    text.setPadding(0, 8, 0, 8);
    parent.addView(text);
  }

  private void createLobby() {
    if (playerId == null) {
      showRepositoryError(new IllegalStateException("Not connected to Firebase"));
      return;
    }
    setLobbyActionsEnabled(false);
    status.setText(R.string.creating_lobby);
    repository.createLobby(
        playerId,
        new FirebaseGameRepository.Callback<Lobby>() {
          @Override
          public void onSuccess(Lobby lobby) {
            activeLobbyId = lobby.id;
            lobbyCodeText.setText(lobby.id);
            waitingPanel.setVisibility(View.VISIBLE);
            status.setText(R.string.waiting_for_opponent);
            joinButton.setEnabled(true);
            repository.observeLobby(
                lobby.id,
                new FirebaseGameRepository.LobbyListener() {
                  @Override
                  public void onLobbyChanged(Lobby updatedLobby) {
                    if ("READY".equals(updatedLobby.status)) {
                      openGame(updatedLobby.id, playerId);
                    }
                  }

                  @Override
                  public void onError(Exception error) {
                    showRepositoryError(error);
                  }
                });
          }

          @Override
          public void onError(Exception error) {
            showRepositoryError(error);
          }
        });
  }

  private void joinLobby() {
    if (playerId == null) {
      showRepositoryError(new IllegalStateException("Not connected to Firebase"));
      return;
    }
    String id = lobbyIdInput.getText().toString().trim();
    if (id.length() != 4) {
      lobbyIdInput.setError(getString(R.string.invalid_lobby_code));
      return;
    }
    setLobbyActionsEnabled(false);
    status.setText(R.string.joining_lobby);
    repository.joinLobby(
        id,
        playerId,
        new FirebaseGameRepository.Callback<Lobby>() {
          @Override
          public void onSuccess(Lobby lobby) {
            openGame(lobby.id, playerId);
          }

          @Override
          public void onError(Exception error) {
            showRepositoryError(error);
          }
        });
  }

  private void showRepositoryError(Exception error) {
    String message =
        error == null ? getString(R.string.firebase_connection_failed) : error.getMessage();
    status.setText(message == null ? getString(R.string.unable_to_connect) : message);
    if (playerId != null && !gameScreenOpened && activeLobbyId == null) {
      setLobbyActionsEnabled(true);
    }
    Toast.makeText(this, status.getText(), Toast.LENGTH_SHORT).show();
  }

  private void setLobbyActionsEnabled(boolean enabled) {
    createButton.setEnabled(enabled);
    joinButton.setEnabled(enabled);
  }

  private void copyLobbyCode() {
    String code = lobbyCodeText.getText().toString();
    ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
    clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.lobby_code), code));
    Toast.makeText(this, R.string.code_copied, Toast.LENGTH_SHORT).show();
  }

  private void leaveLobby() {
    if (activeLobbyId != null && !gameScreenOpened) {
      repository.stopObservingLobby(activeLobbyId);
    }
    finish();
  }

  private void openGame(String lobbyId, String authenticatedPlayerId) {
    openGame(lobbyId, authenticatedPlayerId, false);
  }

  private void openGame(String lobbyId, String authenticatedPlayerId, boolean waitForOpponent) {
    openGame(lobbyId, authenticatedPlayerId, waitForOpponent, null);
  }

  private void openGame(
      String lobbyId,
      String authenticatedPlayerId,
      boolean waitForOpponent,
      String challengeTargetId) {
    if (gameScreenOpened || isFinishing()) {
      return;
    }
    // Stop the lobby listener before handing ownership to GameActivity so
    // a final Firebase replay cannot open a second game screen.
    gameScreenOpened = true;
    activeLobbyId = lobbyId;
    repository.stopObservingLobby(lobbyId);
    android.content.Intent intent =
        new android.content.Intent(LobbyActivity.this, GameActivity.class);
    intent.putExtra(GameActivity.EXTRA_LOBBY_ID, lobbyId);
    intent.putExtra(GameActivity.EXTRA_PLAYER_ID, authenticatedPlayerId);
    intent.putExtra(GameActivity.EXTRA_WAIT_FOR_OPPONENT, waitForOpponent);
    if (challengeTargetId != null) {
      intent.putExtra(GameActivity.EXTRA_CHALLENGE_TARGET_ID, challengeTargetId);
    }
    startActivity(intent);
    finish();
  }

  @Override
  protected void onDestroy() {
    if (activeLobbyId != null && !gameScreenOpened) {
      repository.stopObservingLobby(activeLobbyId);
    }
    if (playerId != null) {
      accounts.stopObservingChallenges(playerId);
      accounts.stopObservingFriendRequests(playerId);
      accounts.stopObservingFriends(playerId);
    }
    super.onDestroy();
  }

  @Override
  /** Leaves the lobby and removes its listener before navigating back. */
  public void onBackPressed() {
    leaveLobby();
  }
}
