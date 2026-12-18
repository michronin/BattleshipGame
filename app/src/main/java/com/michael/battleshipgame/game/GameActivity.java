package com.michael.battleshipgame.game;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.FrameLayout;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.michael.battleshipgame.R;
import com.michael.battleshipgame.ui.BattleshipBoard;
import com.michael.battleshipgame.multiplayer.FirebaseGameRepository;
import com.michael.battleshipgame.multiplayer.FirebaseAccountRepository;
import com.michael.battleshipgame.multiplayer.FirebaseRealtimeGameRepository;
import com.michael.battleshipgame.multiplayer.MultiplayerEvent;
import com.michael.battleshipgame.multiplayer.MultiplayerEventFactory;
import com.michael.battleshipgame.multiplayer.MultiplayerEventProcessor;
import com.michael.battleshipgame.multiplayer.LobbyActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Random;
import java.util.List;

/**
 * Coordinates the game UI with the domain model and optional Firebase match.
 *
 * <p>All callbacks return to the main thread before touching views. The
 * activity also owns listener cleanup because Firebase value listeners retain
 * references beyond a single callback.</p>
 */
public class GameActivity extends AppCompatActivity {

    public static final String EXTRA_LOBBY_ID =
            "com.michael.battleshipgame.extra.LOBBY_ID";
    public static final String EXTRA_PLAYER_ID =
            "com.michael.battleshipgame.extra.PLAYER_ID";
    public static final String EXTRA_WAIT_FOR_OPPONENT =
            "com.michael.battleshipgame.extra.WAIT_FOR_OPPONENT";
    public static final String EXTRA_CHALLENGE_TARGET_ID =
            "com.michael.battleshipgame.extra.CHALLENGE_TARGET_ID";
    private static final String STATE_OPPONENT_CONNECTED = "opponent_connected";

    private BattleshipGame game;
    private PlacementController placementController;
    private FirebaseGameRepository multiplayerRepository;
    private FirebaseAccountRepository challengeAccounts;
    private String lobbyId;
    private String playerId;
    private String challengeTargetId;
    private boolean multiplayer;
    private boolean opponentConnected;
    private boolean cancellingChallenge;
    private boolean challengeRejectionShown;
    private int readyRequestVersion;
    private final MultiplayerEventProcessor eventProcessor =
            new MultiplayerEventProcessor();

    private BattleshipBoard playerBoardView;
    private BattleshipBoard enemyBoardView;

    private LinearLayout enemySection;
    private LinearLayout enemyBoardContainer;
    private View turnIndicator;

    private LinearLayout playerBoardContainer;

    private LinearLayout playerBoardGroup;

    private View playerSection;
    private View bottomControls;
    private View gameOverControls;
    private FrameLayout gameRoot;
    private GameOverAnimationView gameOverAnimationView;

    private TextView gameStatus;
    private TextView placementInstruction;

    private TextView[] shipSelectors;

    private ImageButton horizontalButton;
    private ImageButton verticalButton;
    private ImageButton resetShipsButton;
    private ImageButton startBattleButton;
    private ImageButton exitButton;
    private android.widget.Button homeButton;
    private android.widget.Button rematchButton;
    private GameLayoutController layoutController;
    private boolean gameOverTransitionStarted;
    private boolean localRematchReady;
    private boolean opponentRematchReady;
    private boolean leavingMatch;
    private boolean opponentLeftMatch;
    private ObjectAnimator rematchWaitingAnimator;

    private final Random random =
            new Random();

    private final Handler handler =
            new Handler(
                    Looper.getMainLooper()
            );

    /** Restores retained game state, creates boards, and starts observers. */
    @Override
    protected void onCreate(
            Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        setContentView(
                R.layout.activity_game
        );

        applySystemBarInsets();

        GameViewModel viewModel = new ViewModelProvider(this)
                .get(GameViewModel.class);
        game = viewModel.getGame();
        placementController = viewModel.getPlacementController();
        lobbyId = getIntent().getStringExtra(EXTRA_LOBBY_ID);
        playerId = getIntent().getStringExtra(EXTRA_PLAYER_ID);
        challengeTargetId = getIntent().getStringExtra(EXTRA_CHALLENGE_TARGET_ID);
        if (challengeTargetId != null) {
            challengeAccounts = new FirebaseAccountRepository();
        }
        multiplayer = lobbyId != null && playerId != null;
        opponentConnected = savedInstanceState != null
                ? savedInstanceState.getBoolean(STATE_OPPONENT_CONNECTED, true)
                : !getIntent().getBooleanExtra(EXTRA_WAIT_FOR_OPPONENT, false);
        if (multiplayer) {
            // Multiplayer starts with an empty enemy board; its public fleet
            // arrives later through the Firebase listener.
            game.prepareForMultiplayer();
            multiplayerRepository = new FirebaseRealtimeGameRepository();
        }

        initializeViews();
        layoutController = new GameLayoutController(
                playerSection,
                bottomControls,
                playerBoardGroup,
                playerBoardContainer,
                enemySection,
                enemyBoardContainer,
                findViewById(R.id.shipSelector),
                placementInstruction,
                gameOverControls);
        initializeBoards();
        initializeShipSelectors();
        initializeControls();

        if (game.getPhase() == GamePhase.BATTLE) {
            showBattleScreen();
        } else {
            resetPlacementUI();
        }
        if (multiplayer) {
            if (!opponentConnected && game.getPhase() == GamePhase.PLACEMENT) {
                setPlacementControlsEnabled(false);
                gameStatus.setText(R.string.waiting_for_opponent_to_connect);
            }
            multiplayerRepository.observeOpponentFleet(
                    lobbyId,
                    playerId,
                    new FirebaseGameRepository.FleetListener() {
                        @Override
                        public void onFleetReceived(List<String> fleet) {
                            runOnUiThread(() -> game.loadMultiplayerEnemyFleet(fleet));
                        }

                        @Override
                        public void onError(Exception error) {
                            runOnUiThread(() -> gameStatus.setText("Connection error"));
                        }
                    });
            observeMultiplayerLobby();
            observeMultiplayerEvents();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putBoolean(STATE_OPPONENT_CONNECTED, opponentConnected);
        super.onSaveInstanceState(outState);
    }

    private void applySystemBarInsets() {
        View root = findViewById(R.id.gameRoot);
        int initialLeft = root.getPaddingLeft();
        int initialTop = root.getPaddingTop();
        int initialRight = root.getPaddingRight();
        int initialBottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets systemBars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
            );

            view.setPadding(
                    initialLeft,
                    initialTop + systemBars.top,
                    initialRight,
                    initialBottom + systemBars.bottom
            );

            return insets;
        });

        ViewCompat.requestApplyInsets(root);
    }

    private void initializeViews() {

        gameStatus =
                findViewById(
                        R.id.gameStatus
                );

        placementInstruction =
                findViewById(
                        R.id.placementInstruction
                );

        enemySection =
                findViewById(
                        R.id.enemySection
                );

        enemyBoardContainer =
                findViewById(
                        R.id.enemyBoardContainer
                );

        turnIndicator = findViewById(R.id.turnIndicator);

        playerSection =
                findViewById(
                        R.id.playerSection
                );

        playerBoardGroup =
                findViewById(
                        R.id.playerBoardGroup
                );

        playerBoardContainer =
                findViewById(
                        R.id.playerBoardContainer
                );

        bottomControls =
                findViewById(
                        R.id.bottomControls
                );

        gameOverControls = findViewById(R.id.gameOverControls);
        gameRoot = findViewById(R.id.gameRoot);
        homeButton = findViewById(R.id.homeButton);
        rematchButton = findViewById(R.id.rematchButton);

        horizontalButton =
                findViewById(
                        R.id.horizontalButton
                );

        verticalButton =
                findViewById(
                        R.id.verticalButton
                );

        resetShipsButton =
                findViewById(
                        R.id.resetShipsButton
                );

        startBattleButton =
                findViewById(
                        R.id.startBattleButton
                );

        exitButton =
                findViewById(
                        R.id.exitButton
                );
    }

    private void initializeBoards() {

        playerBoardView =
                new BattleshipBoard(
                        this,
                        game.getPlayerBoard()
                );

        LinearLayout.LayoutParams
                playerParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        playerBoardContainer.addView(
                playerBoardView,
                playerParams
        );

        playerBoardView
                .setOnPlacementListener(
                        new BattleshipBoard
                                .OnPlacementListener() {

                            @Override
                            public void onPlacementMove(
                                    int row,
                                    int column) {

                                updatePlacementPreview(
                                        row,
                                        column
                                );
                            }

                            @Override
                            public void onPlacementRelease(
                                    int row,
                                    int column) {

                                placeCurrentShip(
                                        row,
                                        column
                                );
                            }
                        }
                );

        playerBoardView
                .setOnShipRemoveListener(
                        this::removePlacedShip
                );

        playerBoardView
                .setOnCellClickListener(
                        (row, column) -> {
                            // Player board is not
                            // clickable during battle.
                        }
                );
    }

    private void initializeShipSelectors() {

        shipSelectors =
                new TextView[]{
                        findViewById(
                                R.id.shipCarrierButton
                        ),
                        findViewById(
                                R.id.shipBattleshipButton
                        ),
                        findViewById(
                                R.id.shipCruiserButton
                        ),
                        findViewById(
                                R.id.shipSubmarineButton
                        ),
                        findViewById(
                                R.id.shipDestroyerButton
                        )
                };

        for (int i = 0;
             i < shipSelectors.length;
             i++) {

            final int index = i;

            shipSelectors[i]
                    .setOnClickListener(v -> {

                        if (placementController.isPlaced(index)) {
                            return;
                        }

                        placementController.selectShip(index);

                        updateShipSelectors();

                        gameStatus.setText(
                                "Place your ships"
                        );
                    });
        }
    }

    private void initializeControls() {

        horizontalButton
                .setOnClickListener(v -> {

                    placementController.setHorizontal(true);

                    updateOrientationButtons();

                    playerBoardView
                            .clearPlacementPreview();
                });

        verticalButton
                .setOnClickListener(v -> {

                    placementController.setHorizontal(false);

                    updateOrientationButtons();

                    playerBoardView
                            .clearPlacementPreview();
                });

        resetShipsButton
                .setOnClickListener(v -> {

                    resetGame();

                });

        startBattleButton
                .setOnClickListener(v -> {

                    if (!allShipsPlaced()) {
                        return;
                    }

                    startBattle();

                });

        exitButton.setOnClickListener(v -> leaveGame());

        homeButton.setOnClickListener(v -> {
            if (multiplayer) {
                multiplayerRepository.publishShot(
                        lobbyId,
                        MultiplayerEventFactory.playerLeft(playerId),
                        new FirebaseGameRepository.Callback<Void>() {
                            @Override
                            public void onSuccess(Void value) {
                            }

                            @Override
                            public void onError(Exception error) {
                            }
                        });
            }
            android.content.Intent intent = new android.content.Intent(
                    this, com.michael.battleshipgame.MainActivity.class);
            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
        });

        rematchButton.setOnClickListener(v -> requestRematch());

        updateOrientationButtons();
    }

    private void resetGame() {
        resetGame(false);
    }

    private void resetGame(boolean rematch) {

        handler.removeCallbacksAndMessages(null);
        stopRematchWaitingAnimation();
        if (gameOverAnimationView != null) {
            gameRoot.removeView(gameOverAnimationView);
            gameOverAnimationView = null;
        }
        gameOverTransitionStarted = false;
        localRematchReady = false;
        opponentRematchReady = false;
        opponentLeftMatch = false;

        readyRequestVersion++;
        if (rematch) {
            resetMultiplayerMatch();
        } else {
            clearMultiplayerReady();
        }

        game.resetGame();
        if (multiplayer) {
            game.prepareForMultiplayer();
        }

        placementController.reset();

        enemyBoardView = null;

        enemyBoardContainer.removeAllViews();

        enemySection.setVisibility(
                View.GONE
        );

        gameOverControls.setVisibility(View.GONE);

        bottomControls.setVisibility(
                View.VISIBLE
        );

        playerSection.setVisibility(
                View.VISIBLE
        );

        playerBoardGroup.setVisibility(
                View.VISIBLE
        );

        layoutController.showPlacement(playerBoardView, shipSelectors);

        playerBoardView
                .setOnPlacementListener(
                        createPlacementListener()
                );

        playerBoardView
                .setShowDeleteButtons(true);

        playerBoardView.updateAllCells(
                true
        );

        updateOrientationButtons();

        resetPlacementUI();
    }

    private BattleshipBoard.OnPlacementListener
    createPlacementListener() {

        return new BattleshipBoard
                .OnPlacementListener() {

            @Override
            public void onPlacementMove(
                    int row,
                    int column) {

                updatePlacementPreview(
                        row,
                        column
                );
            }

            @Override
            public void onPlacementRelease(
                    int row,
                    int column) {

                placeCurrentShip(
                        row,
                        column
                );
            }
        };
    }

    private void resetPlacementUI() {

        layoutController.showPlacement(playerBoardView, shipSelectors);

        gameStatus.setText(
                "Place your ships"
        );

        placementInstruction.setVisibility(
                View.VISIBLE
        );

        placementInstruction.setText(
                "Press and move to preview. Release to place."
        );

        updateShipSelectors();

        updateOrientationButtons();

        startBattleButton.setEnabled(
                false
        );

        startBattleButton.setAlpha(
                0.35f
        );

        playerBoardView
                .setShowDeleteButtons(true);

        playerBoardView.updateAllCells(
                true
        );
    }

    private void updateShipSelectors() {

        for (int i = 0;
             i < shipSelectors.length;
             i++) {

            TextView selector =
                    shipSelectors[i];

            selector.setEnabled((!multiplayer || opponentConnected)
                    && !placementController.isPlaced(i));

            if (placementController.isPlaced(i)) {

                selector.setAlpha(
                        0.30f
                );

                selector.setBackground(
                        createSelectorBackground(
                                false
                        )
                );

            } else if (i == placementController.getSelectedIndex()) {

                selector.setAlpha(
                        1.0f
                );

                selector.setBackground(
                        createSelectedSelectorBackground()
                );

            } else {

                selector.setAlpha(
                        0.75f
                );

                selector.setBackground(
                        createSelectorBackground(
                                false
                        )
                );
            }
        }
    }

    private void setPlacementControlsEnabled(boolean enabled) {
        playerBoardView.setOnPlacementListener(
                enabled ? createPlacementListener() : null);
        playerBoardView.setOnShipRemoveListener(
                enabled ? this::removePlacedShip : null);
        playerBoardView.setShowDeleteButtons(enabled);
        playerBoardView.clearPlacementPreview();
        playerBoardView.setAlpha(enabled ? 1f : 0.5f);

        updateShipSelectors();
        findViewById(R.id.shipSelector).setAlpha(enabled ? 1f : 0.5f);
        for (TextView selector : shipSelectors) {
            if (!enabled) {
                selector.setEnabled(false);
            }
        }

        horizontalButton.setEnabled(enabled);
        verticalButton.setEnabled(enabled);
        resetShipsButton.setEnabled(enabled);
        startBattleButton.setEnabled(enabled && allShipsPlaced());
        bottomControls.setAlpha(enabled ? 1f : 0.5f);
        if (enabled && allShipsPlaced()) {
            startBattleButton.setAlpha(1f);
        } else if (!enabled || !allShipsPlaced()) {
            startBattleButton.setAlpha(0.35f);
        }
    }

    private android.graphics.drawable.Drawable
    createSelectorBackground(
            boolean selected) {

        android.graphics.drawable.GradientDrawable
                background =
                new android.graphics.drawable
                        .GradientDrawable();

        background.setShape(
                android.graphics.drawable
                        .GradientDrawable.RECTANGLE
        );

        background.setCornerRadius(
                dp(8)
        );

        background.setColor(
                android.graphics.Color.TRANSPARENT
        );

        background.setStroke(
                dp(1),
                android.graphics.Color.GRAY
        );

        return background;
    }

    private android.graphics.drawable.Drawable
    createSelectedSelectorBackground() {

        android.graphics.drawable.GradientDrawable
                background =
                new android.graphics.drawable
                        .GradientDrawable();

        background.setShape(
                android.graphics.drawable
                        .GradientDrawable.RECTANGLE
        );

        background.setCornerRadius(
                dp(8)
        );

        background.setColor(
                android.graphics.Color.rgb(
                        40,
                        170,
                        80
                )
        );

        background.setStroke(
                dp(2),
                android.graphics.Color.WHITE
        );

        return background;
    }

    private void updateOrientationButtons() {

        if (placementController.isHorizontal()) {

            horizontalButton.setAlpha(
                    1.0f
            );

            verticalButton.setAlpha(
                    0.35f
            );

        } else {

            horizontalButton.setAlpha(
                    0.35f
            );

            verticalButton.setAlpha(
                    1.0f
            );
        }
    }

    private void updatePlacementPreview(
            int row,
            int column) {

        // A completed fleet has no selected index, so stale drag events must
        // not paint a preview outside the placement state.
        int selectedIndex = placementController.getSelectedIndex();
        if (selectedIndex < 0 ||
                selectedIndex >= placementController.getDefinitions().size()) {

            return;
        }

        int size = placementController.getDefinitions().get(selectedIndex).getSize();
        boolean valid = placementController.canPlaceSelected(row, column);

        playerBoardView
                .showPlacementPreview(
                        row,
                        column,
                        size,
                        placementController.isHorizontal(),
                        valid
                );
    }

    private void placeCurrentShip(
            int row,
            int column) {

        int selectedIndex = placementController.getSelectedIndex();
        if (selectedIndex < 0 ||
                selectedIndex >= placementController.getDefinitions().size()) {

            return;
        }

        boolean valid = placementController.canPlaceSelected(row, column);

        if (!valid) {

            gameStatus.setText(
                    "Invalid position"
            );

            return;
        }

        if (!placementController.placeSelected(row, column)) {
            return;
        }

        playerBoardView
                .clearPlacementPreview();

        playerBoardView
                .updateAllCells(
                        true
                );

        playerBoardView
                .setShowDeleteButtons(true);

        updateShipSelectors();

        if (allShipsPlaced()) {

            gameStatus.setText(
                    "All ships placed"
            );

            startBattleButton.setEnabled(
                    true
            );

            startBattleButton.setAlpha(
                    1.0f
            );

        } else {

            gameStatus.setText(
                    "Place your ships"
            );

            startBattleButton.setEnabled(
                    false
            );

            startBattleButton.setAlpha(
                    0.35f
            );
        }
    }

    private void removePlacedShip(
            Ship ship) {

        if (!placementController.removeShip(ship)) {
            return;
        }

        if (multiplayer) {
            readyRequestVersion++;
            game.returnToPlacement();
            clearMultiplayerReady();
        }

        gameStatus.setText(
                "Place your ships"
        );

        startBattleButton.setEnabled(
                false
        );

        startBattleButton.setAlpha(
                0.35f
        );

        updateShipSelectors();

        playerBoardView
                .clearPlacementPreview();

        playerBoardView
                .updateAllCells(
                        true
                );

        playerBoardView
                .setShowDeleteButtons(true);
    }

    private void clearMultiplayerReady() {
        if (!multiplayer) {
            return;
        }

        multiplayerRepository.clearReady(
                lobbyId,
                playerId,
                new FirebaseGameRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void value) {
                    }

                    @Override
                    public void onError(Exception error) {
                        gameStatus.setText("Could not update readiness");
                    }
                });
    }

    private void resetMultiplayerMatch() {
        if (!multiplayer) {
            return;
        }

        multiplayerRepository.resetMatch(
                lobbyId,
                new FirebaseGameRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void value) {
                    }

                    @Override
                    public void onError(Exception error) {
                        gameStatus.setText("Could not reset match");
                    }
                });
    }

    private boolean allShipsPlaced() {

        return placementController.isComplete();
    }

    private void startBattle() {

        if (!allShipsPlaced()) {
            return;
        }

        if (multiplayer) {
            // Version readiness requests so a late Firebase response cannot
            // move the UI back to waiting after the player removes a ship.
            final int requestVersion = ++readyRequestVersion;
            multiplayerRepository.publishReady(
                    lobbyId,
                    playerId,
                    game.getPlayerBoard().getShips().size(),
                    FleetCodec.encode(game.getPlayerBoard()),
                    new FirebaseGameRepository.Callback<Void>() {
                        @Override
                        public void onSuccess(Void value) {
                            if (requestVersion != readyRequestVersion
                                    || !allShipsPlaced()) {
                                clearMultiplayerReady();
                                return;
                            }
                            game.waitForOpponent();
                            gameStatus.setText("Waiting for opponent");
                            startBattleButton.setEnabled(false);
                            publishReadyEvent();
                        }

                        @Override
                        public void onError(Exception error) {
                            if (requestVersion == readyRequestVersion) {
                                gameStatus.setText("Could not ready up");
                            }
                        }
                    });
            return;
        }

        if (!game.startBattle()) {
            return;
        }

        showBattleScreen();
    }

    private void showBattleScreen() {
        playerBoardView
                .clearPlacementListener();

        playerBoardView
                .setShowDeleteButtons(false);

        createEnemyBoard();

        layoutController.showBattle(playerBoardView, shipSelectors);

        placementInstruction.setVisibility(
                View.VISIBLE
        );

        placementInstruction.setText(
                "Tap where you want to shoot"
        );

        gameStatus.setText(game.getCurrentTurn() == BattleshipGame.Turn.PLAYER
                ? "Your turn" : "Opponent's turn");
        updateTurnIndicator();

        playerBoardView.updateAllCells(
                true
        );

        enemyBoardView.updateAllCells(
                false
        );
        updateTurnIndicator();
    }

    private void createEnemyBoard() {

        enemyBoardContainer.removeAllViews();

        enemyBoardView =
                new BattleshipBoard(
                        this,
                        game.getEnemyBoard(),
                        true
                );

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        enemyBoardContainer.addView(
                enemyBoardView,
                params
        );

        enemyBoardView.addOnLayoutChangeListener(
                (view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) ->
                        turnIndicator.post(this::updateTurnIndicatorPosition)
        );
        enemyBoardContainer.addOnLayoutChangeListener(
                (view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) ->
                        turnIndicator.post(this::updateTurnIndicatorPosition)
        );
        turnIndicator.post(this::updateTurnIndicatorPosition);

        enemyBoardView
                .setOnCellClickListener(
                        (row, column) ->
                                playerShoot(
                                        row,
                                        column
                                )
                );
    }

    private void updateTurnIndicatorPosition() {
        if (enemyBoardView == null || turnIndicator == null) {
            return;
        }

        float containerScale = enemyBoardContainer.getScaleX();
        float containerVisualLeft = enemyBoardContainer.getLeft()
                + (enemyBoardContainer.getWidth()
                - enemyBoardContainer.getWidth() * containerScale) / 2f;
        float boardVisualLeft = enemyBoardView.getLeft() * containerScale;
        float boardScaleOffset = (enemyBoardView.getWidth()
                - enemyBoardView.getWidth() * enemyBoardView.getScaleX()) / 2f;

        turnIndicator.setTranslationX(
                containerVisualLeft + boardVisualLeft + boardScaleOffset
        );

        float boardVisualBottom = enemyBoardContainer.getTop()
                + enemyBoardContainer.getTranslationY()
                + (enemyBoardContainer.getHeight()
                * (1f + enemyBoardContainer.getScaleY()) / 2f);
        float indicatorGap = 4f * getResources().getDisplayMetrics().density;
        turnIndicator.setTranslationY(
                boardVisualBottom - turnIndicator.getTop() + indicatorGap
        );
    }

    private void playerShoot(
            int row,
            int column) {

        if (game.getPhase() != GamePhase.BATTLE || game.isGameOver()) {
            return;
        }

        if (game.getCurrentTurn() !=
                BattleshipGame.Turn.PLAYER) {

            return;
        }

        if (multiplayer) {
            // Render a pending result immediately; a failed publish rolls the
            // domain turn back and clears the optimistic cell state.
            BattleshipGame.ShotResult result = game.playerFireMultiplayer(row, column);
            if (result == BattleshipGame.ShotResult.INVALID) {
                return;
            }
            enemyBoardView.updateShotResult(row, column, result);
            updatePlayerShotStatus(result);
            MultiplayerEvent event = MultiplayerEventFactory.shot(playerId, row, column);
            multiplayerRepository.publishShot(lobbyId, event,
                    new FirebaseGameRepository.Callback<Void>() {
                        @Override
                        public void onSuccess(Void value) {
                        }

                        @Override
                        public void onError(Exception error) {
                            game.receiveMultiplayerResult(
                                    BattleshipGame.ShotResult.MISS);
                            enemyBoardView.clearShotResult(row, column);
                            gameStatus.setText("Connection error");
                            placementInstruction.setText("Tap where you want to shoot");
                        }
                    });
            return;
        }

        BattleshipGame.ShotResult result =
                game.playerShoot(row, column);

        if (result ==
                BattleshipGame.ShotResult.INVALID) {

            return;
        }

        enemyBoardView.updateCell(
                row,
                column,
                false
        );

        switch (result) {

            case MISS:

                gameStatus.setText(
                        "Enemy's turn"
                );

                placementInstruction.setVisibility(
                        View.VISIBLE
                );

                placementInstruction.setText(
                        "Please wait"
                );

                if (!multiplayer) {
                    scheduleEnemyTurn();
                }

                break;

            case HIT:

                gameStatus.setText(
                        "Hit! Your turn"
                );

                placementInstruction.setVisibility(
                        View.VISIBLE
                );

                placementInstruction.setText(
                        "Tap where you want to shoot"
                );

                break;

            case DESTROYED:

                gameStatus.setText(
                        "Ship destroyed! Your turn"
                );

                placementInstruction.setVisibility(
                        View.VISIBLE
                );

                placementInstruction.setText(
                        "Tap where you want to shoot"
                );

                break;

            case GAME_OVER:

                gameStatus.setText(
                        "You win!"
                );

                beginGameOverTransition(true);

                break;

            default:
                break;
        }

        updateTurnIndicator();
    }

    private void scheduleEnemyTurn() {

        handler.postDelayed(
                this::enemyTurn,
                500
        );
    }

    private void observeMultiplayerEvents() {
        multiplayerRepository.observeEvents(lobbyId,
                new FirebaseGameRepository.EventListener() {
                    @Override
                    public void onEvent(MultiplayerEvent event) {
                        if (!eventProcessor.shouldProcess(event, playerId)) {
                            return;
                        }

                        runOnUiThread(() -> handleMultiplayerEvent(event));
                    }

                    @Override
                    public void onError(Exception error) {
                        runOnUiThread(() -> gameStatus.setText("Connection error"));
                    }
                });
    }

    private void observeMultiplayerLobby() {
        multiplayerRepository.observeLobby(lobbyId,
                new FirebaseGameRepository.LobbyListener() {
                    @Override
                    public void onLobbyChanged(
                            com.michael.battleshipgame.multiplayer.Lobby lobby) {
                        if ("REJECTED".equals(lobby.status) && challengeTargetId != null) {
                            runOnUiThread(() -> showChallengeRejected());
                        }
                        if ("READY".equals(lobby.status) && !opponentConnected) {
                            runOnUiThread(() -> {
                                opponentConnected = true;
                                if (game.getPhase() == GamePhase.PLACEMENT) {
                                    setPlacementControlsEnabled(true);
                                    gameStatus.setText("Place your ships");
                                }
                            });
                        }
                        if ("PLAYING".equals(lobby.status)
                                && lobby.startingPlayerId != null
                                && game.getPhase() == GamePhase.WAITING_FOR_OPPONENT) {
                            runOnUiThread(() -> {
                                boolean playerStarts =
                                        playerId.equals(lobby.startingPlayerId);
                                if (game.startMultiplayerBattle(playerStarts)) {
                                    showBattleScreen();
                                }
                            });
                        }
                    }

                    @Override
                    public void onError(Exception error) {
                        runOnUiThread(() -> gameStatus.setText("Connection error"));
                    }
                });
    }

    private void leaveGame() {
        if (game.getPhase() == GamePhase.BATTLE && !gameOverTransitionStarted) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.leave_match_title)
                    .setMessage(multiplayer
                            ? R.string.leave_match_message
                            : R.string.leave_single_player_match_message)
                    .setNegativeButton(R.string.stay_in_game, null)
                    .setPositiveButton(R.string.leave_match, (dialog, which) ->
                            leaveActiveMatchOrGame())
                    .show();
            return;
        }
        if (challengeTargetId == null || opponentConnected) {
            finish();
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.cancel_challenge_title)
                .setMessage(R.string.cancel_challenge_message)
                .setNegativeButton(R.string.stay_in_game, null)
                .setPositiveButton(R.string.leave_challenge, (dialog, which) ->
                        cancelWaitingChallenge())
                .show();
    }

    private void leaveActiveMatchOrGame() {
        if (multiplayer) {
            leaveActiveMatch();
        } else {
            finish();
        }
    }

    private void leaveActiveMatch() {
        if (leavingMatch) {
            return;
        }
        leavingMatch = true;
        multiplayerRepository.publishShot(
                lobbyId,
                MultiplayerEventFactory.playerLeft(playerId),
                new FirebaseGameRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void value) {
                        multiplayerRepository.recordMatch(
                                lobbyId, playerId, false,
                                new FirebaseGameRepository.Callback<Void>() {
                                    @Override
                                    public void onSuccess(Void value) {
                                        runOnUiThread(GameActivity.this::returnToLobby);
                                    }

                                    @Override
                                    public void onError(Exception error) {
                                        runOnUiThread(() -> {
                                            showLeaveError(
                                                    R.string.history_failed, error);
                                            returnToLobby();
                                        });
                                    }
                                });
                    }

                    @Override
                    public void onError(Exception error) {
                        runOnUiThread(() -> {
                            leavingMatch = false;
                            showLeaveError(R.string.action_failed, error);
                        });
                    }
                });
    }

    private void showLeaveError(int fallbackMessage, Exception error) {
        String message = error == null || error.getMessage() == null
                ? getString(fallbackMessage) : error.getMessage();
        android.widget.Toast.makeText(
                this, message, android.widget.Toast.LENGTH_LONG).show();
    }

    private void returnToLobby() {
        android.content.Intent intent = new android.content.Intent(this, LobbyActivity.class);
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
                | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }

    private void showChallengeRejected() {
        if (challengeRejectionShown || isFinishing()) {
            return;
        }
        challengeRejectionShown = true;
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.challenge_rejected_title)
                .setMessage(R.string.challenge_rejected_message)
                .setCancelable(false)
                .setPositiveButton(android.R.string.ok, (dialog, which) ->
                        closeRejectedChallenge())
                .show();
    }

    private void closeRejectedChallenge() {
        multiplayerRepository.deleteEndedChallengeLobby(
                lobbyId, playerId, playerId,
                new FirebaseGameRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void value) {
                        finish();
                    }

                    @Override
                    public void onError(Exception error) {
                        String message = error == null || error.getMessage() == null
                                ? getString(R.string.action_failed) : error.getMessage();
                        android.widget.Toast.makeText(
                                GameActivity.this, message, android.widget.Toast.LENGTH_LONG)
                                .show();
                        finish();
                    }
                });
    }

    private void cancelWaitingChallenge() {
        if (cancellingChallenge) {
            return;
        }
        cancellingChallenge = true;
        challengeAccounts.cancelChallenge(
                playerId, challengeTargetId, lobbyId,
                new FirebaseAccountRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void value) {
                        finish();
                    }

                    @Override
                    public void onError(Exception error) {
                        cancellingChallenge = false;
                        String message = error == null || error.getMessage() == null
                                ? getString(R.string.action_failed) : error.getMessage();
                        android.widget.Toast.makeText(
                                GameActivity.this, message, android.widget.Toast.LENGTH_LONG)
                                .show();
                    }
                });
    }

    @Override
    public void onBackPressed() {
        leaveGame();
    }

    private void handleMultiplayerEvent(MultiplayerEvent event) {
        if (event.type == MultiplayerEvent.Type.PLAYER_READY) {
            return;
        }

        if (event.type == MultiplayerEvent.Type.REMATCH_READY) {
            opponentRematchReady = true;
            if (localRematchReady) {
                resetGame(true);
            } else {
                gameStatus.setText(R.string.opponent_requests_rematch);
            }
            return;
        }

        if (event.type == MultiplayerEvent.Type.PLAYER_LEFT) {
            opponentLeftMatch = true;
            stopRematchWaitingAnimation();
            if (game.getPhase() == GamePhase.BATTLE && !gameOverTransitionStarted) {
                gameStatus.setText(R.string.opponent_forfeited_match);
                beginGameOverTransition(true);
                rematchButton.setEnabled(false);
                return;
            }
            rematchButton.setEnabled(false);
            gameStatus.setText(R.string.opponent_left_game);
            return;
        }

        if (event.type == MultiplayerEvent.Type.SHOT) {
            BattleshipGame.ShotResult result =
                    game.receiveMultiplayerShot(event.row, event.column);
            if (result == BattleshipGame.ShotResult.INVALID) {
                return;
            }
            updateTurnIndicator();
            playerBoardView.updateCell(event.row, event.column, true);
            MultiplayerEvent response = MultiplayerEventFactory.shotResult(
                    playerId, event.row, event.column, result);
            multiplayerRepository.publishShot(lobbyId, response,
                    new FirebaseGameRepository.Callback<Void>() {
                        @Override
                        public void onSuccess(Void value) {
                            updateOpponentShotStatus(result);
                        }

                        @Override
                        public void onError(Exception error) {
                            gameStatus.setText("Connection error");
                        }
                    });
            return;
        }

        if (event.type == MultiplayerEvent.Type.SHOT_RESULT) {
            BattleshipGame.ShotResult result = eventProcessor.parseResult(event.result);
            if (result == null) {
                return;
            }
            game.receiveMultiplayerResult(result);
            updateTurnIndicator();
            enemyBoardView.updateShotResult(
                    event.row,
                    event.column,
                    result);
            if (result == BattleshipGame.ShotResult.GAME_OVER) {
                gameStatus.setText("You win!");
                beginGameOverTransition(true);
            } else {
                updatePlayerShotStatus(result);
            }
        }
    }

    private void updatePlayerShotStatus(BattleshipGame.ShotResult result) {
        if (result == BattleshipGame.ShotResult.GAME_OVER) {
            gameStatus.setText("You win!");
            beginGameOverTransition(true);
            return;
        }

        switch (result) {
            case MISS:
                gameStatus.setText("Enemy's turn");
                break;
            case HIT:
                gameStatus.setText("Hit! Your turn");
                break;
            case DESTROYED:
                gameStatus.setText("Ship destroyed! Your turn");
                break;
            default:
                return;
        }
        updateTurnInstruction();
    }

    private void updateOpponentShotStatus(BattleshipGame.ShotResult result) {
        if (result == BattleshipGame.ShotResult.GAME_OVER) {
            gameStatus.setText("You lose");
            beginGameOverTransition(false);
            return;
        }

        if (result == BattleshipGame.ShotResult.MISS) {
            gameStatus.setText("Your turn");
        } else if (result == BattleshipGame.ShotResult.HIT) {
            gameStatus.setText("Opponent hit your ship");
        } else if (result == BattleshipGame.ShotResult.DESTROYED) {
            gameStatus.setText("Opponent destroyed your ship");
        } else {
            return;
        }
        updateTurnInstruction();
    }

    private void updateTurnInstruction() {
        boolean myTurn = game.getCurrentTurn() == BattleshipGame.Turn.PLAYER;
        placementInstruction.setText(myTurn
                ? "Tap where you want to shoot"
                : "Please wait");
        placementInstruction.setVisibility(View.VISIBLE);
        updateTurnIndicator();
    }

    private void updateTurnIndicator() {
        if (turnIndicator == null || game == null
                || game.getPhase() != GamePhase.BATTLE) {
            return;
        }

        boolean playerTurn = game.getCurrentTurn() == BattleshipGame.Turn.PLAYER;
        int indicatorColor = playerTurn
                ? Color.rgb(76, 175, 80)
                : Color.rgb(244, 67, 54);
        GradientDrawable background = new GradientDrawable();
        background.setShape(GradientDrawable.OVAL);
        background.setColor(indicatorColor);
        background.setStroke(
                Math.max(2, Math.round(2f * getResources().getDisplayMetrics().density)),
                darkenColor(indicatorColor)
        );
        turnIndicator.setBackground(background);
        turnIndicator.setContentDescription(playerTurn
                ? "Your turn"
                : "Opponent's turn");
    }

    private int darkenColor(int color) {
        return Color.rgb(
                Math.round(Color.red(color) * 0.65f),
                Math.round(Color.green(color) * 0.65f),
                Math.round(Color.blue(color) * 0.65f)
        );
    }

    private void beginGameOverTransition(boolean playerWon) {
        if (gameOverTransitionStarted) {
            return;
        }
        gameOverTransitionStarted = true;
        if (multiplayer) {
            multiplayerRepository.recordMatch(lobbyId, playerId, playerWon,
                    new FirebaseGameRepository.Callback<Void>() {
                        @Override
                        public void onSuccess(Void value) {
                        }

                        @Override
                        public void onError(Exception error) {
                            gameStatus.setText("Could not save match history");
                        }
                    });
        }
        handler.removeCallbacksAndMessages(null);
        playerBoardView.clearPlacementListener();
        if (enemyBoardView != null) {
            enemyBoardView.setOnCellClickListener(null);
        }
        showGameOverScreen();
        showGameOverAnimation(playerWon);
    }

    private void showGameOverAnimation(boolean playerWon) {
        if (gameOverAnimationView != null) {
            gameRoot.removeView(gameOverAnimationView);
        }
        gameOverAnimationView = new GameOverAnimationView(this, playerWon);
        gameRoot.addView(gameOverAnimationView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        gameOverAnimationView.start();
    }

    private void showGameOverScreen() {
        layoutController.showGameOver(playerBoardView, enemyBoardView, shipSelectors);
        playerBoardView.updateAllCells(true);
        if (enemyBoardView != null) {
            enemyBoardView.updateAllCells(false);
        }
        rematchButton.setEnabled(true);
        rematchButton.setText(R.string.rematch);
    }

    private void requestRematch() {
        if (localRematchReady || opponentLeftMatch) {
            return;
        }
        localRematchReady = true;
        if (!multiplayer) {
            resetGame();
            return;
        }

        gameStatus.setText(R.string.rematch_waiting);
        startRematchWaitingAnimation();
        multiplayerRepository.publishShot(
                lobbyId,
                MultiplayerEventFactory.rematchReady(playerId),
                new FirebaseGameRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void value) {
                        if (opponentRematchReady && !opponentLeftMatch) {
                            resetGame();
                        }
                    }

                    @Override
                    public void onError(Exception error) {
                        localRematchReady = false;
                        stopRematchWaitingAnimation();
                        if (!opponentLeftMatch) {
                            rematchButton.setEnabled(true);
                            gameStatus.setText("Could not request rematch");
                        }
                    }
                });
    }

    private void startRematchWaitingAnimation() {
        stopRematchWaitingAnimation();
        float distance = 6f * getResources().getDisplayMetrics().density;
        rematchWaitingAnimator = ObjectAnimator.ofFloat(
                rematchButton, View.TRANSLATION_Y, 0f, -distance);
        rematchWaitingAnimator.setDuration(450L);
        rematchWaitingAnimator.setRepeatMode(ValueAnimator.REVERSE);
        rematchWaitingAnimator.setRepeatCount(ValueAnimator.INFINITE);
        rematchWaitingAnimator.start();
    }

    private void stopRematchWaitingAnimation() {
        if (rematchWaitingAnimator != null) {
            rematchWaitingAnimator.cancel();
            rematchWaitingAnimator = null;
        }
        if (rematchButton != null) {
            rematchButton.setTranslationY(0f);
        }
    }

    private void publishReadyEvent() {
        MultiplayerEvent event = MultiplayerEventFactory.ready(playerId);
        multiplayerRepository.publishShot(
                lobbyId,
                event,
                new FirebaseGameRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void value) {
                    }

                    @Override
                    public void onError(Exception error) {
                        gameStatus.setText("Could not notify opponent");
                    }
                });
    }

    private void enemyTurn() {

        if (multiplayer || game.getPhase() != GamePhase.BATTLE || game.isGameOver()) {
            return;
        }

        if (game.getCurrentTurn() !=
                BattleshipGame.Turn.ENEMY) {

            return;
        }

        int[] position =
                getRandomUnshotPosition();

        if (position == null) {
            return;
        }

        int row = position[0];
        int column = position[1];

        BattleshipGame.ShotResult result =
                game.enemyShoot(
                        row,
                        column
                );

        if (result ==
                BattleshipGame.ShotResult.INVALID) {

            scheduleEnemyTurn();

            return;
        }

        playerBoardView.updateCell(
                row,
                column,
                true
        );

        switch (result) {

            case MISS:

                gameStatus.setText(
                        "Your turn"
                );

                placementInstruction.setVisibility(
                        View.VISIBLE
                );

                placementInstruction.setText(
                        "Tap where you want to shoot"
                );

                break;

            case HIT:

                gameStatus.setText(
                        "Enemy hit your ship"
                );

                placementInstruction.setText(
                        "Please wait"
                );

                placementInstruction.setVisibility(
                        View.VISIBLE
                );

                scheduleEnemyTurn();

                break;

            case DESTROYED:

                gameStatus.setText(
                        "Enemy destroyed your ship"
                );

                placementInstruction.setText(
                        "Please wait"
                );

                placementInstruction.setVisibility(
                        View.VISIBLE
                );

                scheduleEnemyTurn();

                break;

            case GAME_OVER:

                gameStatus.setText(
                        "You lose"
                );

                beginGameOverTransition(false);

                break;

            default:
                break;
        }
        updateTurnIndicator();
    }

    private int[] getRandomUnshotPosition() {

        return RandomShotSelector.select(game.getPlayerBoard(), random);
    }

    private int dp(int value) {

        float density =
                getResources()
                        .getDisplayMetrics()
                        .density;

        return Math.round(
                value * density
        );
    }

    @Override
    protected void onDestroy() {

        stopRematchWaitingAnimation();
        if (multiplayerRepository != null && lobbyId != null) {
            // Detach value listeners and delayed AI work with the Activity
            // lifecycle to avoid updates to a destroyed view hierarchy.
            multiplayerRepository.stopObserving(lobbyId);
            multiplayerRepository.stopObservingLobby(lobbyId);
        }
        handler.removeCallbacksAndMessages(
                null
        );

        super.onDestroy();
    }
}