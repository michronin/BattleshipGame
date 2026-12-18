package com.michael.battleshipgame.game;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

/** Verifies random shot selection never repeats and terminates when full. */
public class RandomShotSelectorTest {
    /** Random selection skips a coordinate already targeted. */
    @Test
    public void selectsAnUnshotCell() {
        Board board = new Board();
        board.shoot(0, 0);

        int[] position = RandomShotSelector.select(board, new Random(0));

        assertFalse(position[0] == 0 && position[1] == 0);
    }

    /** Fully shot boards return null instead of retrying forever. */
    @Test
    public void returnsNullWhenBoardIsFullyShot() {
        Board board = new Board();
        for (int row = 0; row < Board.SIZE; row++) {
            for (int column = 0; column < Board.SIZE; column++) {
                board.shoot(row, column);
            }
        }

        assertNull(RandomShotSelector.select(board, new Random(0)));
    }
}
