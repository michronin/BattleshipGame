package com.michael.battleshipgame.game;

import java.util.List;
import java.util.Random;

/**
 * Domain model for a Battleship match.
 *
 * <p>The phase and turn fields form the state machine used by both local and
 * Firebase-backed games. A hit keeps the current turn; a miss hands it over.</p>
 */
public class BattleshipGame {

    /** Identifies which side may make the next shot. */
    public enum Turn {
        PLAYER,
        ENEMY
    }

    /** Outcome returned by every shot operation. */
    public enum ShotResult {
        INVALID,
        MISS,
        HIT,
        DESTROYED,
        GAME_OVER
    }

    private final Board playerBoard;
    private final Board enemyBoard;

    private Turn currentTurn;
    private boolean gameOver;
    private GamePhase phase;
    private final Random random;

    public BattleshipGame() {

        playerBoard = new Board();
        enemyBoard = new Board();

        currentTurn = Turn.PLAYER;
        gameOver = false;
        phase = GamePhase.PLACEMENT;

        random = new Random();

        // Only the enemy ships are placed automatically.
        placeShipsRandomly(enemyBoard);
    }

    /** Clears the locally generated enemy fleet before remote data arrives. */
    public void prepareForMultiplayer() {
        enemyBoard.reset();
    }

    /** Decodes the opponent's public fleet into the enemy board. */
    public boolean loadMultiplayerEnemyFleet(List<String> fleet) {
        return FleetCodec.decodeInto(
                enemyBoard,
                fleet,
                ShipDefinition.standardFleet().size());
    }

    /** Starts an online battle with the local player taking the first turn. */
    public boolean startMultiplayerBattle() {
        return startMultiplayerBattle(true);
    }

    /** Starts an online battle after the server has selected the first player. */
    public boolean startMultiplayerBattle(boolean playerStarts) {
        if (gameOver || !playerBoard.allShipsPlaced(ShipDefinition.standardFleet().size())) {
            return false;
        }
        currentTurn = playerStarts ? Turn.PLAYER : Turn.ENEMY;
        phase = GamePhase.BATTLE;
        return true;
    }

    /** Applies a local player's online shot to the decoded enemy board. */
    public ShotResult playerFireMultiplayer(int row, int column) {
        if (gameOver || phase != GamePhase.BATTLE || currentTurn != Turn.PLAYER
                || enemyBoard.hasBeenShot(row, column)) {
            return ShotResult.INVALID;
        }
        return shootBoard(enemyBoard, row, column);
    }

    /** Applies an opponent's online shot to this player's private board. */
    public ShotResult receiveMultiplayerShot(int row, int column) {
        if (gameOver || phase != GamePhase.BATTLE || currentTurn != Turn.ENEMY) {
            return ShotResult.INVALID;
        }
        return shootBoard(playerBoard, row, column);
    }

    /**
         * Advances the online turn from the result of a shot sent to the
         * opponent. Hits retain the turn while misses return it to the enemy.
         */
    public void receiveMultiplayerResult(ShotResult result) {
        if (gameOver || phase != GamePhase.BATTLE) {
            return;
        }
        if (result == ShotResult.GAME_OVER) {
            gameOver = true;
            phase = GamePhase.GAME_OVER;
            return;
        }
        if (result == ShotResult.MISS) {
            currentTurn = Turn.ENEMY;
        } else {
            currentTurn = Turn.PLAYER;
        }
    }

    /** Returns the board whose ship positions belong to this player. */
    public Board getPlayerBoard() {
        return playerBoard;
    }

    /** Returns the board representing the opponent. */
    public Board getEnemyBoard() {
        return enemyBoard;
    }

    /** Returns which side is currently allowed to fire. */
    public Turn getCurrentTurn() {
        return currentTurn;
    }

    /** Returns whether a shot has ended the match. */
    public boolean isGameOver() {
        return gameOver;
    }

    /** Returns the explicit lifecycle phase of this match. */
    public GamePhase getPhase() {
        return phase;
    }

    /** Fires a shot in a local game when it is the player's turn. */
    public ShotResult playerShoot(int row, int column) {

        if (gameOver || phase != GamePhase.BATTLE || currentTurn != Turn.PLAYER) {
            return ShotResult.INVALID;
        }

        return shootBoard(enemyBoard, row, column);
    }

    /** Fires a shot in a local game when it is the computer's turn. */
    public ShotResult enemyShoot(int row, int column) {

        if (gameOver || phase != GamePhase.BATTLE || currentTurn != Turn.ENEMY) {
            return ShotResult.INVALID;
        }

        return shootBoard(playerBoard, row, column);
    }

    private ShotResult shootBoard(
            Board board,
            int row,
            int column) {

        Cell cell = board.getCell(row, column);

        if (cell == null || cell.isShot()) {
            return ShotResult.INVALID;
        }

        board.shoot(row, column);

        // A miss is the only normal result that transfers the turn.
        if (!cell.hasShip()) {
            changeTurn();
            return ShotResult.MISS;
        }

        // Hits intentionally leave the turn unchanged, including destruction.
        Ship ship = cell.getShip();

        // The ship was completely destroyed.
        if (ship.isDestroyed()) {

            // The phase transition is made here so every caller sees one
            // consistent GAME_OVER result.
            if (board.allShipsDestroyed()) {
                gameOver = true;
                phase = GamePhase.GAME_OVER;
                return ShotResult.GAME_OVER;
            }

            // Ship was destroyed, but the player still gets
            // another turn because the shot was a hit.
            return ShotResult.DESTROYED;
        }

        // Normal hit.
        // The same player gets another turn.
        return ShotResult.HIT;
    }

    private void changeTurn() {

        if (currentTurn == Turn.PLAYER) {
            currentTurn = Turn.ENEMY;
        } else {
            currentTurn = Turn.PLAYER;
        }
    }

    private void placeShipsRandomly(Board board) {

        placeShipRandomly(board, "Carrier", 5);
        placeShipRandomly(board, "Battleship", 4);
        placeShipRandomly(board, "Cruiser", 3);
        placeShipRandomly(board, "Submarine", 3);
        placeShipRandomly(board, "Destroyer", 2);
    }

    private void placeShipRandomly(
            Board board,
            String name,
            int size) {

        boolean placed = false;

        while (!placed) {

            int row = random.nextInt(10);
            int column = random.nextInt(10);
            boolean horizontal = random.nextBoolean();

            Ship ship = new Ship(name, size);

            placed = board.addShip(
                    ship,
                    row,
                    column,
                    horizontal
            );
        }
    }

    /** Starts a local battle only after the complete fleet is placed. */
    public boolean startBattle() {
        if (gameOver || !playerBoard.allShipsPlaced(ShipDefinition.standardFleet().size())) {
            return false;
        }
        currentTurn = Turn.PLAYER;
        phase = GamePhase.BATTLE;
        return true;
    }

    /** Marks a multiplayer game as waiting for the second player's fleet. */
    public void waitForOpponent() {
        if (!gameOver) {
            phase = GamePhase.WAITING_FOR_OPPONENT;
        }
    }

    /** Reopens placement after a player changes a ship before readiness. */
    public void returnToPlacement() {
        if (!gameOver) {
            phase = GamePhase.PLACEMENT;
        }
    }

    /** Restores both boards and the phase to a new placement session. */
    public void resetGame() {

        playerBoard.reset();
        enemyBoard.reset();

        currentTurn = Turn.PLAYER;
        gameOver = false;
        phase = GamePhase.PLACEMENT;

        placeShipsRandomly(enemyBoard);
    }
}