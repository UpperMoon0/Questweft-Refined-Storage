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

    @Test void twoAnchorsCanSplitAndRejoinWithoutRetainingOldMeasurements() {
        var samples = new TickSamples<Object>();
        var first = new Object();
        var second = new Object();
        assertEquals(80, samples.get(first, 5, "items", () -> 80));
        assertEquals(80, samples.get(first, 5, "items", () -> { throw new AssertionError(); }));
        assertEquals(30, samples.get(first, 6, "items", () -> 30));
        assertEquals(45, samples.get(second, 6, "items", () -> 45));
        assertEquals(75, samples.get(second, 7, "items", () -> 75));
        assertEquals(75, samples.get(second, 7, "items", () -> { throw new AssertionError(); }));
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

    @Test public void requestedOutputCountsJobsIncludingUnfilteredFluidJobs() {
        Object plate = new Object(), bolt = new Object();
        java.util.List<Object> jobs = java.util.Arrays.asList(plate, null, plate, bolt);
        assertEquals(4, JobRequests.count(jobs, null, job -> { throw new AssertionError(); }));
        assertEquals(2, JobRequests.count(jobs, plate, job -> job));
        assertEquals(0, JobRequests.count(jobs, new Object(), job -> job));
    }
}
