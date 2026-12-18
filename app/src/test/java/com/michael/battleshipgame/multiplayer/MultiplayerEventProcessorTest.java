package com.michael.battleshipgame.multiplayer;

import com.michael.battleshipgame.game.BattleshipGame;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Covers deduplication and safe parsing at the multiplayer boundary. */
public class MultiplayerEventProcessorTest {
    /** Firebase snapshot replay must not process one event twice. */
    @Test
    public void processesEachRemoteEventOnlyOnce() {
        MultiplayerEventProcessor processor = new MultiplayerEventProcessor();
        MultiplayerEvent event = new MultiplayerEvent(
                "event-1", "remote", MultiplayerEvent.Type.SHOT, 1, 2);

        assertTrue(processor.shouldProcess(event, "local"));
        assertFalse(processor.shouldProcess(event, "local"));
        assertFalse(processor.shouldProcess(event, "remote"));
    }

    /** Unknown wire values are ignored rather than crashing the match. */
    @Test
    public void ignoresUnknownShotResults() {
        MultiplayerEventProcessor processor = new MultiplayerEventProcessor();

        assertEquals(BattleshipGame.ShotResult.HIT,
                processor.parseResult("HIT"));
        assertNull(processor.parseResult("not-a-result"));
    }
}
