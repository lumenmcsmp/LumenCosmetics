package dev.lumenmc.cosmetics;

import dev.lumenmc.cosmetics.hat.HatLogic;
import dev.lumenmc.cosmetics.hat.HatLogic.Action;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HatLogicTest {
    @Test
    void emptyEverything() {
        assertEquals(Action.NOTHING_TO_WEAR, HatLogic.decide(true, true, false, false, false));
    }

    @Test
    void emptyHandTakesOff() {
        assertEquals(Action.TAKE_OFF, HatLogic.decide(true, false, false, false, false));
    }

    @Test
    void boundHatBlocksEverythingUnlessBypass() {
        assertEquals(Action.BOUND, HatLogic.decide(false, false, true, false, false));
        assertEquals(Action.BOUND, HatLogic.decide(true, false, true, false, false));
        assertEquals(Action.WEAR, HatLogic.decide(false, false, true, true, false));
    }

    @Test
    void blockedItem() {
        assertEquals(Action.BLOCKED, HatLogic.decide(false, true, false, false, true));
    }

    @Test
    void wear() {
        assertEquals(Action.WEAR, HatLogic.decide(false, true, false, false, false));
        assertEquals(Action.WEAR, HatLogic.decide(false, false, false, false, false));
    }
}
