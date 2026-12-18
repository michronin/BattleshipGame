package com.michael.battleshipgame.game;

import java.util.Random;

/** Selects an unshot board coordinate for the local opponent. */
public final class RandomShotSelector {
    private static final int MAX_RANDOM_ATTEMPTS = 1000;

    private RandomShotSelector() {
    }

    /**
         * Returns an unshot coordinate, using random attempts then a
         * deterministic fallback so nearly-full boards cannot loop forever.
         */
    public static int[] select(Board board, Random random) {
        if (board == null || random == null) {
            return null;
        }

        for (int attempt = 0; attempt < MAX_RANDOM_ATTEMPTS; attempt++) {
            int row = random.nextInt(Board.SIZE);
            int column = random.nextInt(Board.SIZE);
            if (!board.hasBeenShot(row, column)) {
                return new int[]{row, column};
            }
        }

        for (int row = 0; row < Board.SIZE; row++) {
            for (int column = 0; column < Board.SIZE; column++) {
                if (!board.hasBeenShot(row, column)) {
                    return new int[]{row, column};
                }
            }
        }
        return null;
    }
}
