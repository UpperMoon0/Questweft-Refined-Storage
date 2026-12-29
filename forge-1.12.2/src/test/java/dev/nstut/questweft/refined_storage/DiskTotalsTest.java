package dev.nstut.questweft.refined_storage;

import java.util.UUID;
import org.junit.Test;
import static org.junit.Assert.*;

public class DiskTotalsTest {
    @Test public void sameDiskIsCountedOnceAndFillIsWeighted() {
        DiskTotals totals = new DiskTotals();
        assertEquals(0, totals.read("disks"));
        assertEquals(-1, totals.read("disk_percent"));
        totals.add(new UUID(0, 1), 5, 10);
        totals.add(new UUID(0, 1), 5, 10);
        totals.add(new UUID(0, 2), 0, 90);
        assertEquals(2, totals.read("disks"));
        assertEquals(100, totals.read("disk_capacity"));
        assertEquals(5, totals.read("disk_used"));
        assertEquals(5, totals.read("disk_percent"));
        totals.add(new UUID(0, 2), 1, 90);
        assertEquals(-1, totals.read("disks"));
    }

    @Test public void unlimitedCapacityDoesNotGiveAFalsePercentage() {
        DiskTotals totals = new DiskTotals();
        totals.add(new UUID(0, 1), 8, -1);
        assertEquals(8, totals.read("disk_used"));
        assertEquals(-1, totals.read("disk_capacity"));
        assertEquals(-1, totals.read("disk_percent"));
        totals.add(null, 0, 64);
        assertEquals(-1, totals.read("disks"));
    }
}
