package dev.nstut.questweft.refined_storage;

import org.junit.Test;
import static org.junit.Assert.*;

public class TickSamplesTest {
    @Test public void endTickDropsLiveNetworkWithoutWaitingForAnotherRead() {
        TickSamples<Object> samples = new TickSamples<>();
        Object network = new Object();
        assertEquals(1, samples.get(network, 8, "online", () -> 1));
        samples.clear();
        assertEquals(0, samples.get(network, 8, "online", () -> 0));
    }

    @Test public void invalidAndOverflowingTotalsRemainUnavailable() {
        assertEquals(-1, TickSamples.add(20, -1));
        assertEquals(-1, TickSamples.add(-1, 20));
        assertEquals(-1, TickSamples.add(Long.MAX_VALUE, 1));
        assertEquals(6, TickSamples.add(1, 5));
    }

    @Test public void utilizationRoundsDownAndHandlesLargeValues() {
        assertEquals(66, TickSamples.percent(2, 3));
        assertEquals(99, TickSamples.percent(Long.MAX_VALUE - 1, Long.MAX_VALUE));
        assertEquals(-1, TickSamples.percent(0, 0));
        assertEquals(-1, TickSamples.percent(4, 3));
    }

    @Test public void largeNetworkSharesOneReadPerMetricAndTick() {
        TickSamples<Object> samples = new TickSamples<>();
        Object first = new Object(), other = new Object();
        int[] reads = {0};
        for (int link = 0; link < 10000; link++) {
            assertEquals(1, samples.get(first, 10, "devices", () -> ++reads[0]));
        }
        assertEquals(2, samples.get(other, 10, "devices", () -> ++reads[0]));
        assertEquals(3, samples.get(first, 10, "jobs", () -> ++reads[0]));
        assertEquals(4, samples.get(first, 11, "devices", () -> ++reads[0]));
    }

    @Test public void rejectMalformedDiskVariants() {
        assertEquals(0, StockFilter.metadata("refinedstorage:storage_disk"));
        assertEquals(3, StockFilter.metadata("refinedstorage:storage_disk@3"));
        assertEquals(-1, StockFilter.metadata("a:b@9@2"));
        assertEquals(-1, StockFilter.metadata("a:b@99999"));
        assertEquals(-1, StockFilter.metadata("a:b@"));
    }

    @Test public void requestedOutputCountsJobsIncludingUnfilteredFluidJobs() {
        Object plate = new Object(), bolt = new Object();
        java.util.List<Object> jobs = java.util.Arrays.asList(plate, null, plate, bolt);
        assertEquals(4, JobRequests.count(jobs, null, job -> { throw new AssertionError(); }));
        assertEquals(2, JobRequests.count(jobs, plate, job -> job));
        assertEquals(0, JobRequests.count(jobs, new Object(), job -> job));
    }
}
