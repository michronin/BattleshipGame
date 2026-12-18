package com.michael.battleshipgame.ui;

import android.content.Context;
import android.graphics.Color;
import android.view.MotionEvent;
import android.view.View;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageButton;

import com.michael.battleshipgame.R;
import com.michael.battleshipgame.game.Board;
import com.michael.battleshipgame.game.BattleshipGame;
import com.michael.battleshipgame.game.Cell;
import com.michael.battleshipgame.game.Ship;

import java.util.HashMap;
import java.util.Map;

/**
 * Custom ten-by-ten board view that maps pixel gestures to game coordinates.
 *
 * <p>The child grid is square and fills the available dimension. During
 * placement, touch events are intercepted here to provide continuous
 * previews while delete buttons continue to receive normal child clicks.</p>
 */
public class BattleshipBoard extends FrameLayout {

    private static final int SIZE = 10;

    private final Board gameBoard;
    private final BoardCell[][] boardCells;
    private final boolean enemyBoard;

    private final GridLayout gridLayout;

    private final Map<Ship, ImageButton>
            deleteButtons;

    private OnCellClickListener onCellClickListener;
    private OnPlacementListener onPlacementListener;
    private OnShipRemoveListener onShipRemoveListener;

    private boolean showDeleteButtons;
    private boolean deleteButtonTouchActive;

    public interface OnCellClickListener {
        /** Receives a battle tap as a zero-based row and column. */
        void onCellClick(
                int row,
                int column);
    }

    public interface OnPlacementListener {

        /** Receives the cell currently under a placement drag. */
        void onPlacementMove(
                int row,
                int column);

        /** Receives the final cell when the placement gesture is released. */
        void onPlacementRelease(
                int row,
                int column);
    }

    public interface OnShipRemoveListener {
        /** Receives the model ship associated with a delete overlay. */
        void onShipRemove(Ship ship);
    }

    /** Creates a player board whose cells may display ships. */
    public BattleshipBoard(
            Context context,
            Board gameBoard) {
        this(context, gameBoard, false);
    }

    /** Creates a board bound to a model, optionally hiding enemy ships. */
    public BattleshipBoard(
            Context context,
            Board gameBoard,
            boolean enemyBoard) {

        super(context);

        setClipChildren(false);
        setClipToPadding(false);

        this.gameBoard = gameBoard;
        this.enemyBoard = enemyBoard;

        this.boardCells =
                new BoardCell[SIZE][SIZE];

        this.deleteButtons =
                new HashMap<>();

        this.showDeleteButtons = false;
        this.deleteButtonTouchActive = false;

        gridLayout =
                new GridLayout(context);

        gridLayout.setColumnCount(SIZE);
        gridLayout.setRowCount(SIZE);

        LayoutParams gridParams =
                new LayoutParams(
                        LayoutParams.MATCH_PARENT,
                        LayoutParams.MATCH_PARENT
                );

        addView(
                gridLayout,
                gridParams
        );

        createBoard();

    }

    @Override
    protected void onMeasure(
            int widthMeasureSpec,
            int heightMeasureSpec) {

        int widthMode =
                MeasureSpec.getMode(
                        widthMeasureSpec
                );

        int widthSize =
                MeasureSpec.getSize(
                        widthMeasureSpec
                );

        int heightMode =
                MeasureSpec.getMode(
                        heightMeasureSpec
                );

        int heightSize =
                MeasureSpec.getSize(
                        heightMeasureSpec
                );

        int availableWidth =
                widthMode ==
                        MeasureSpec.UNSPECIFIED
                        ? Integer.MAX_VALUE
                        : widthSize;

        int availableHeight =
                heightMode ==
                        MeasureSpec.UNSPECIFIED
                        ? Integer.MAX_VALUE
                        : heightSize;

        int size =
                Math.min(
                        availableWidth,
                        availableHeight
                );

        if (size == Integer.MAX_VALUE) {
            size = 0;
        }

        if (size < 0) {
            size = 0;
        }

        int exactSpec =
                MeasureSpec.makeMeasureSpec(
                        size,
                        MeasureSpec.EXACTLY
                );

        gridLayout.measure(
                exactSpec,
                exactSpec
        );

        setMeasuredDimension(
                size,
                size
        );
    }

    @Override
    protected void onLayout(
            boolean changed,
            int left,
            int top,
            int right,
            int bottom) {

        gridLayout.layout(
                0,
                0,
                right - left,
                bottom - top
        );

        positionDeleteButtons();
    }

    private void createBoard() {

        for (int row = 0;
             row < SIZE;
             row++) {

            for (int column = 0;
                 column < SIZE;
                 column++) {

                BoardCell cell =
                        createCell(
                                row,
                                column,
                                this.enemyBoard
                        );

                boardCells[row][column] =
                        cell;

                gridLayout.addView(cell);
            }
        }
    }

    private BoardCell createCell(
            int row,
            int column,
            boolean enemyBoard) {

        BoardCell cell =
                new BoardCell(
                        getContext(),
                        enemyBoard
                );

        GridLayout.LayoutParams params =
                new GridLayout.LayoutParams();

        params.width = 0;
        params.height = 0;

        params.columnSpec =
                GridLayout.spec(
                        column,
                        1f
                );

        params.rowSpec =
                GridLayout.spec(
                        row,
                        1f
                );

        params.setGravity(Gravity.FILL);
        cell.setLayoutParams(params);

        cell.setOnClickListener(v -> {

            if (onCellClickListener != null) {

                onCellClickListener.onCellClick(
                        row,
                        column
                );
            }
        });

        return cell;
    }

    @Override
    public boolean dispatchTouchEvent(
            MotionEvent event) {

        if (onPlacementListener == null) {
            return super.dispatchTouchEvent(event);
        }

        if (event.getActionMasked() ==
                MotionEvent.ACTION_DOWN) {

            deleteButtonTouchActive =
                    isInsideDeleteButton(
                            event.getX(),
                            event.getY()
                    );
        }

        if (deleteButtonTouchActive) {

            boolean result =
                    super.dispatchTouchEvent(event);

            if (event.getActionMasked() ==
                    MotionEvent.ACTION_UP ||
                    event.getActionMasked() ==
                            MotionEvent.ACTION_CANCEL) {

                deleteButtonTouchActive =
                        false;
            }

            return result;
        }

        float x = event.getX();
        float y = event.getY();

        boolean insideBoard =
                x >= 0 &&
                        x < getWidth() &&
                        y >= 0 &&
                        y < getHeight();

        if (event.getActionMasked() ==
                MotionEvent.ACTION_OUTSIDE) {

            clearPlacementPreview();

            return true;
        }

        if ((event.getActionMasked() ==
                MotionEvent.ACTION_MOVE ||
                event.getActionMasked() ==
                        MotionEvent.ACTION_UP) &&
                !insideBoard) {

            clearPlacementPreview();

            return true;
        }

        // Grid coordinates are derived from the rendered square, not from the
        // model, so touch behavior remains correct after layout scaling.
        int cellSize =
                getWidth() / SIZE;

        if (cellSize <= 0) {
            return true;
        }

        int column =
                (int) (x / cellSize);

        int row =
                (int) (y / cellSize);

        if (column < 0) {
            column = 0;
        }

        if (column >= SIZE) {
            column = SIZE - 1;
        }

        if (row < 0) {
            row = 0;
        }

        if (row >= SIZE) {
            row = SIZE - 1;
        }

        switch (event.getActionMasked()) {

            case MotionEvent.ACTION_DOWN:

                onPlacementListener
                        .onPlacementMove(
                                row,
                                column
                        );

                return true;

            case MotionEvent.ACTION_MOVE:

                onPlacementListener
                        .onPlacementMove(
                                row,
                                column
                        );

                return true;

            case MotionEvent.ACTION_UP:

                onPlacementListener
                        .onPlacementRelease(
                                row,
                                column
                        );

                clearPlacementPreview();

                performClick();

                return true;

            case MotionEvent.ACTION_CANCEL:

                clearPlacementPreview();

                return true;
        }

        return true;
    }

    @Override
    /** Reports the synthesized click required after handling ACTION_UP. */
    public boolean performClick() {

        super.performClick();

        return true;
    }

    private boolean isInsideDeleteButton(
            float x,
            float y) {

        for (ImageButton button :
                deleteButtons.values()) {

            if (button.getVisibility() !=
                    View.VISIBLE) {

                continue;
            }

            if (x >= button.getLeft() &&
                    x <= button.getRight() &&
                    y >= button.getTop() &&
                    y <= button.getBottom()) {

                return true;
            }
        }

        return false;
    }

    /** Registers the listener used for battle shots. */
    public void setOnCellClickListener(
            OnCellClickListener listener) {

        this.onCellClickListener =
                listener;
    }

    /** Registers listeners for drag previews and placement release. */
    public void setOnPlacementListener(
            OnPlacementListener listener) {

        this.onPlacementListener =
                listener;
    }

    /** Registers the callback for a ship's overlay delete button. */
    public void setOnShipRemoveListener(
            OnShipRemoveListener listener) {

        this.onShipRemoveListener =
                listener;
    }

    /** Disables placement gesture handling and clears any preview. */
    public void clearPlacementListener() {

        this.onPlacementListener = null;

        clearPlacementPreview();
    }

    /** Shows or hides one delete control per placed ship. */
    public void setShowDeleteButtons(
            boolean show) {

        showDeleteButtons = show;

        refreshDeleteButtons();
    }

    private ImageButton createDeleteButton(
            Ship ship) {

        ImageButton button =
                new ImageButton(
                        getContext()
                );

        button.setImageResource(
                R.drawable.ic_delete
        );

        button.setBackgroundResource(
                R.drawable.bg_delete_circle
        );

        button.setPadding(
                dp(3),
                dp(3),
                dp(3),
                dp(3)
        );

        button.setColorFilter(
                Color.WHITE
        );

        button.setContentDescription(
                "Remove " +
                        ship.getName()
        );

        button.setOnClickListener(v -> {

            if (onShipRemoveListener != null) {

                onShipRemoveListener
                        .onShipRemove(ship);
            }
        });

        return button;
    }

    private void refreshDeleteButtons() {

        for (ImageButton button :
                deleteButtons.values()) {

            removeView(button);
        }

        deleteButtons.clear();

        if (!showDeleteButtons) {
            return;
        }

        for (Ship ship :
                gameBoard.getShips()) {

            if (ship.getCells().isEmpty()) {
                continue;
            }

            ImageButton button =
                    createDeleteButton(ship);

            deleteButtons.put(
                    ship,
                    button
            );

            addView(button);

            button.bringToFront();
        }

        positionDeleteButtons();
    }

    private void positionDeleteButtons() {

        if (getWidth() <= 0 ||
                getHeight() <= 0) {

            return;
        }

        int cellSize =
                getWidth() / SIZE;

        int buttonSize =
                dp(18);

        for (Map.Entry<Ship, ImageButton> entry :
                deleteButtons.entrySet()) {

            Ship ship =
                    entry.getKey();

            ImageButton button =
                    entry.getValue();

            if (ship.getCells().isEmpty()) {
                continue;
            }

            Cell firstCell =
                    ship.getCells().get(0);

            /*
             * Put the CENTER of the delete button
             * exactly on the top-left corner of
             * the ship's first cell.
             */
            int cornerX =
                    firstCell.getColumn()
                            * cellSize;

            int cornerY =
                    firstCell.getRow()
                            * cellSize;

            int left =
                    cornerX -
                            buttonSize / 2;

            int top =
                    cornerY -
                            buttonSize / 2;

            int right =
                    left +
                            buttonSize;

            int bottom =
                    top +
                            buttonSize;

            int buttonSpec =
                    MeasureSpec.makeMeasureSpec(
                            buttonSize,
                            MeasureSpec.EXACTLY
                    );

            button.measure(
                    buttonSpec,
                    buttonSpec
            );

            button.layout(
                    left,
                    top,
                    right,
                    bottom
            );

            button.setVisibility(
                    View.VISIBLE
            );

            button.bringToFront();
        }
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

    /** Returns the rendered cell at a valid coordinate. */
    public BoardCell getCell(
            int row,
            int column) {

        if (row < 0 ||
                row >= SIZE ||
                column < 0 ||
                column >= SIZE) {

            return null;
        }

        return boardCells[row][column];
    }

    /** Renders a valid/invalid preview without mutating the model board. */
    public void showPlacementPreview(
            int startRow,
            int startColumn,
            int shipSize,
            boolean horizontal,
            boolean valid) {

        clearPlacementPreview();

        BoardCell.State state =
                valid
                        ? BoardCell.State.PREVIEW_VALID
                        : BoardCell.State.PREVIEW_INVALID;

        for (int i = 0;
             i < shipSize;
             i++) {

            int row =
                    startRow +
                            (horizontal
                                    ? 0
                                    : i);

            int column =
                    startColumn +
                            (horizontal
                                    ? i
                                    : 0);

            if (row < 0 ||
                    row >= SIZE ||
                    column < 0 ||
                    column >= SIZE) {

                continue;
            }

            BoardCell visualCell =
                    boardCells[row][column];

            Cell gameCell =
                    gameBoard.getCell(
                            row,
                            column
                    );

            if (gameCell != null &&
                    gameCell.hasShip()) {

                continue;
            }

            visualCell.setState(state);
        }
    }

    /** Restores visual states from the model after a preview or edit. */
    public void clearPlacementPreview() {

        for (int row = 0;
             row < SIZE;
             row++) {

            for (int column = 0;
                 column < SIZE;
                 column++) {

                Cell gameCell =
                        gameBoard.getCell(
                                row,
                                column
                        );

                BoardCell visualCell =
                        boardCells[row][column];

                if (gameCell != null &&
                        gameCell.hasShip()) {

                    visualCell.setState(
                            BoardCell.State.SHIP
                    );

                } else {

                    visualCell.setState(
                            BoardCell.State.EMPTY
                    );
                }
            }
        }

        refreshDeleteButtons();
    }

    /** Synchronizes one rendered cell with model shot and ship state. */
    public void updateCell(
            int row,
            int column,
            boolean showShips) {

        Cell gameCell =
                gameBoard.getCell(
                        row,
                        column
                );

        BoardCell visualCell =
                getCell(
                        row,
                        column
                );

        if (gameCell == null ||
                visualCell == null) {

            return;
        }

        if (!gameCell.isShot()) {

            if (showShips &&
                    gameCell.hasShip()) {

                visualCell.setState(
                        BoardCell.State.SHIP
                );

            } else {

                visualCell.setState(
                        BoardCell.State.EMPTY
                );
            }

            return;
        }

        if (!gameCell.hasShip()) {

            visualCell.setState(
                    BoardCell.State.MISS
            );

            return;
        }

        Ship ship =
                gameCell.getShip();

        if (ship.isDestroyed()) {
            markDestroyedShip(ship);

        } else {

            visualCell.setState(
                    BoardCell.State.HIT
            );
        }
    }

    /** Applies the immediate visual result of a local or remote shot. */
    public void updateShotResult(
            int row,
            int column,
            BattleshipGame.ShotResult result) {

        BoardCell visualCell = getCell(row, column);
        if (visualCell == null || result == null) {
            return;
        }

        if (result == BattleshipGame.ShotResult.MISS) {
            visualCell.setState(BoardCell.State.MISS);
        } else if (result == BattleshipGame.ShotResult.DESTROYED
                || result == BattleshipGame.ShotResult.GAME_OVER) {
            Cell gameCell = gameBoard.getCell(row, column);
            if (gameCell != null && gameCell.getShip() != null) {
                markDestroyedShip(gameCell.getShip());
            } else {
                visualCell.setState(BoardCell.State.DEAD);
            }
        } else if (result == BattleshipGame.ShotResult.HIT) {
            visualCell.setState(BoardCell.State.HIT);
        }
    }

    private void markDestroyedShip(Ship ship) {
        for (Cell shipCell : ship.getCells()) {
            if (shipCell.isShot()) {
                BoardCell visualShipCell = getCell(
                        shipCell.getRow(),
                        shipCell.getColumn()
                );
                if (visualShipCell != null) {
                    visualShipCell.setState(BoardCell.State.DEAD);
                }
            }
        }
    }

    /** Marks a sent multiplayer shot while its result is in flight. */
    public void showPendingShot(int row, int column) {
        BoardCell visualCell = getCell(row, column);
        if (visualCell != null) {
            visualCell.setState(BoardCell.State.PENDING);
        }
    }

    /** Clears a pending visual when a publish operation fails. */
    public void clearShotResult(int row, int column) {
        BoardCell visualCell = getCell(row, column);
        if (visualCell != null) {
            visualCell.setState(BoardCell.State.EMPTY);
        }
    }

    /** Refreshes every cell, optionally revealing the player's fleet. */
    public void updateAllCells(
            boolean showShips) {

        for (int row = 0;
             row < SIZE;
             row++) {

            for (int column = 0;
                 column < SIZE;
                 column++) {

                updateCell(
                        row,
                        column,
                        showShips
                );
            }
        }

        refreshDeleteButtons();
    }
}