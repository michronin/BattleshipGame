package com.michael.battleshipgame.game;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** The standard fleet used by both local and multiplayer games. */
public final class ShipDefinition {
    private final String name;
    private final int size;

    /** Creates an immutable name/size fleet definition. */
    public ShipDefinition(String name, int size) {
        this.name = name;
        this.size = size;
    }

    /** Returns the definition's stable display/serialization name. */
    public String getName() {
        return name;
    }

    /** Returns the number of cells required for this ship. */
    public int getSize() {
        return size;
    }

    /** Creates the immutable five-ship fleet used by all game modes. */
    public static List<ShipDefinition> standardFleet() {
        return Collections.unmodifiableList(Arrays.asList(
                new ShipDefinition("Carrier", 5),
                new ShipDefinition("Battleship", 4),
                new ShipDefinition("Cruiser", 3),
                new ShipDefinition("Submarine", 3),
                new ShipDefinition("Destroyer", 2)
        ));
    }
}
