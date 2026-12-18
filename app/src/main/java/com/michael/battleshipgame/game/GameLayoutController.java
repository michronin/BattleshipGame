package com.michael.battleshipgame.game;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;

import com.michael.battleshipgame.ui.BattleshipBoard;

/**
 * Owns the layout transitions shared by the placement and battle screens.
 * GameActivity keeps lifecycle and input wiring; this class only changes view
 * visibility and layout parameters.
 */
public final class GameLayoutController {
    private final View playerSection;
    private final View bottomControls;
    private final View playerBoardGroup;
    private final LinearLayout playerBoardContainer;
    private final LinearLayout enemySection;
    private final LinearLayout enemyBoardContainer;
    private final View selectorContainer;
    private final View placementInstruction;
    private final View gameOverControls;

    /** Binds the views whose visibility and weights define each game phase. */
    public GameLayoutController(View playerSection, View bottomControls,
                                View playerBoardGroup, LinearLayout playerBoardContainer,
                                LinearLayout enemySection, LinearLayout enemyBoardContainer,
                                View selectorContainer,
                                View placementInstruction, View gameOverControls) {
        this.playerSection = playerSection;
        this.bottomControls = bottomControls;
        this.playerBoardGroup = playerBoardGroup;
        this.playerBoardContainer = playerBoardContainer;
        this.enemySection = enemySection;
        this.enemyBoardContainer = enemyBoardContainer;
        this.selectorContainer = selectorContainer;
        this.placementInstruction = placementInstruction;
        this.gameOverControls = gameOverControls;
    }

    /** Restores the compact placement layout and editing controls. */
    public void showPlacement(BattleshipBoard playerBoard, View[] selectors) {
        enemySection.setVisibility(View.GONE);
        bottomControls.setVisibility(View.VISIBLE);
        playerSection.setVisibility(View.VISIBLE);
        playerBoardGroup.setVisibility(View.VISIBLE);
        playerBoardGroup.setTranslationY(0f);
        playerBoardGroup.setScaleX(1f);
        playerBoardGroup.setScaleY(1f);
        enemyBoardContainer.setTranslationY(0f);
        enemyBoardContainer.setScaleX(1f);
        enemyBoardContainer.setScaleY(1f);
        selectorContainer.setVisibility(View.VISIBLE);
        placementInstruction.setVisibility(View.VISIBLE);
        gameOverControls.setVisibility(View.GONE);
        setShowDeleteButtons(playerBoard, selectors, true);
        restorePlacementBoardLayout(playerBoard);
    }

    /** Expands the player board and reveals the opponent battle section. */
    public void showBattle(BattleshipBoard playerBoard, View[] selectors) {
        setShowDeleteButtons(playerBoard, selectors, false);
        bottomControls.setVisibility(View.GONE);
        selectorContainer.setVisibility(View.GONE);
        placementInstruction.setVisibility(View.VISIBLE);
        gameOverControls.setVisibility(View.GONE);
        enemySection.setVisibility(View.VISIBLE);
        setSectionWeight(enemySection, 2f);
        setSectionWeight(playerSection, 1f);
        movePlayerBoardGroupUp();
        playerBoardGroup.setScaleX(1f);
        playerBoardGroup.setScaleY(1f);
        moveEnemyBoardCloserToTitle();
        enemyBoardContainer.setScaleX(0.9f);
        enemyBoardContainer.setScaleY(0.9f);
        expandPlayerBoardGroup();
        setBattleBoardLayout(playerBoardContainer, playerBoard);
    }

    /** Keeps both boards visible while exposing rematch/home controls. */
    public void showGameOver(BattleshipBoard playerBoard, BattleshipBoard enemyBoard,
                             View[] selectors) {
        setShowDeleteButtons(playerBoard, selectors, false);
        bottomControls.setVisibility(View.GONE);
        selectorContainer.setVisibility(View.GONE);
        placementInstruction.setVisibility(View.INVISIBLE);
        gameOverControls.setVisibility(View.VISIBLE);
        enemySection.setVisibility(View.VISIBLE);
        playerSection.setVisibility(View.VISIBLE);
        setSectionWeight(enemySection, 2f);
        setSectionWeight(playerSection, 1f);
        movePlayerBoardGroupUp();
        playerBoardGroup.setScaleX(1f);
        playerBoardGroup.setScaleY(1f);
        moveEnemyBoardCloserToTitle();
        enemyBoardContainer.setScaleX(0.9f);
        enemyBoardContainer.setScaleY(0.9f);
        setBattleBoardLayout(playerBoardContainer, playerBoard);
    }

    private void setShowDeleteButtons(BattleshipBoard board, View[] selectors,
                                      boolean show) {
        board.setShowDeleteButtons(show);
        int visibility = show ? View.VISIBLE : View.GONE;
        for (View selector : selectors) {
            selector.setVisibility(visibility);
        }
    }

    private void expandPlayerBoardGroup() {
        android.widget.FrameLayout.LayoutParams params =
                (android.widget.FrameLayout.LayoutParams) playerBoardGroup.getLayoutParams();
        params.width = android.widget.FrameLayout.LayoutParams.MATCH_PARENT;
        params.height = android.widget.FrameLayout.LayoutParams.MATCH_PARENT;
        params.gravity = Gravity.CENTER;
        playerBoardGroup.setLayoutParams(params);
    }

    private void setBattleBoardLayout(LinearLayout container, BattleshipBoard board) {
        LinearLayout.LayoutParams boardParams =
                (LinearLayout.LayoutParams) board.getLayoutParams();
        boardParams.width = LinearLayout.LayoutParams.MATCH_PARENT;
        boardParams.height = LinearLayout.LayoutParams.MATCH_PARENT;
        boardParams.weight = 0;
        board.setLayoutParams(boardParams);

        LinearLayout.LayoutParams containerParams =
                (LinearLayout.LayoutParams) container.getLayoutParams();
        containerParams.width = LinearLayout.LayoutParams.MATCH_PARENT;
        containerParams.height = 0;
        containerParams.weight = 1f;
        container.setLayoutParams(containerParams);
    }

    private void restorePlacementBoardLayout(BattleshipBoard board) {
        LinearLayout.LayoutParams containerParams =
                (LinearLayout.LayoutParams) playerBoardContainer.getLayoutParams();
        containerParams.width = LinearLayout.LayoutParams.MATCH_PARENT;
        containerParams.height = LinearLayout.LayoutParams.WRAP_CONTENT;
        containerParams.weight = 0;
        playerBoardContainer.setLayoutParams(containerParams);

        LinearLayout.LayoutParams boardParams =
                (LinearLayout.LayoutParams) board.getLayoutParams();
        boardParams.width = LinearLayout.LayoutParams.MATCH_PARENT;
        boardParams.height = LinearLayout.LayoutParams.WRAP_CONTENT;
        boardParams.weight = 0;
        board.setLayoutParams(boardParams);

        android.widget.FrameLayout.LayoutParams groupParams =
                (android.widget.FrameLayout.LayoutParams) playerBoardGroup.getLayoutParams();
        groupParams.width = android.widget.FrameLayout.LayoutParams.MATCH_PARENT;
        groupParams.height = android.widget.FrameLayout.LayoutParams.WRAP_CONTENT;
        groupParams.gravity = Gravity.CENTER;
        playerBoardGroup.setLayoutParams(groupParams);
    }

    private void setSectionWeight(View section, float weight) {
        LinearLayout.LayoutParams params =
                (LinearLayout.LayoutParams) section.getLayoutParams();
        params.weight = weight;
        params.height = 0;
        section.setLayoutParams(params);
    }

    private void movePlayerBoardGroupUp() {
        float density = playerBoardGroup.getResources().getDisplayMetrics().density;
        playerBoardGroup.setTranslationY(-64f * density);
    }

    private void moveEnemyBoardCloserToTitle() {
        float density = enemyBoardContainer.getResources().getDisplayMetrics().density;
        enemyBoardContainer.setTranslationY(-12f * density);
    }
}
