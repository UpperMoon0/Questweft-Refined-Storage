package dev.nstut.questweft.refined_storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class TickSamplesTest {
    @Test void isolatesNetworksFiltersAndTicks() {
        var samples = new TickSamples<Object>();
        var network = new Object();
        assertEquals(20, samples.get(network, 4, "iron", () -> 20));
        for (int i = 0; i < 10000; i++) {
            assertEquals(20, samples.get(network, 4, "iron", () -> { throw new AssertionError(); }));
        }
        assertEquals(12, samples.get(network, 4, "gold", () -> 12));
        assertEquals(37, samples.get(new Object(), 4, "iron", () -> 37));
        assertEquals(-1, samples.get(network, 5, "iron", () -> -1));
        assertEquals(5, samples.get(network, 1, "iron", () -> 5));
    }

    @Test void utilizationFailsClosedAndNeverRoundsUp() {
        assertEquals(-1, TickSamples.percent(0, 0));
        assertEquals(-1, TickSamples.percent(2, 1));
        assertEquals(-1, TickSamples.percent(-1, 1));
        assertEquals(0, TickSamples.percent(0, 12));
        assertEquals(66, TickSamples.percent(2, 3));
        assertEquals(99, TickSamples.percent(Long.MAX_VALUE - 1, Long.MAX_VALUE));
        assertEquals(100, TickSamples.percent(Long.MAX_VALUE, Long.MAX_VALUE));
    }
}
