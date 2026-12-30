package dev.nstut.questweft.refined_storage;

import org.junit.Test;
import static org.junit.Assert.*;

public class StockFilterTest {
    @org.junit.Test public void onlyNativeDiskTiersAreSelectable() {
        org.junit.Assert.assertTrue(StockFilter.disk("refinedstorage:storage_disk@0"));
        org.junit.Assert.assertTrue(StockFilter.disk("refinedstorage:fluid_storage_disk@4"));
        org.junit.Assert.assertFalse(StockFilter.disk("minecraft:bread@0"));
        org.junit.Assert.assertFalse(StockFilter.disk("refinedstorage:storage_disk@5"));
        org.junit.Assert.assertFalse(StockFilter.disk("refinedstorage:storage_disk@north"));
    }

    @Test public void onlyValidDiskFiltersMayReportZero() {
        for (String key : new String[]{"refinedstorage:storage_disk", "refinedstorage:fluid_storage_disk"}) {
            assertTrue(StockFilter.disk(key));
            for (int tier = 0; tier <= 4; tier++) assertTrue(StockFilter.disk(key + "@" + tier));
            for (String invalid : new String[]{"@", "@-1", "@5", "@32767", "@0@1", "@north", "@ 1"})
                assertFalse(invalid, StockFilter.disk(key + invalid));
        }
        assertFalse(StockFilter.disk("minecraft:diamond"));
        assertFalse(StockFilter.disk(""));
    }

    @Test public void rejectAmbiguousItems() {
        assertTrue(StockFilter.item("minecraft:iron_ingot"));
        assertFalse(StockFilter.item(""));
        assertFalse(StockFilter.item("air"));
        assertFalse(StockFilter.item("minecraft:air"));
        assertFalse(StockFilter.item("test:one:two"));
        assertFalse(StockFilter.item("test:with space"));
    }

    @Test public void requireValidFluidId() {
        assertTrue(StockFilter.fluid("test:molten_iron"));
        assertFalse(StockFilter.fluid(""));
        assertFalse(StockFilter.fluid("minecraft:empty"));
        assertFalse(StockFilter.fluid("test:"));
        assertTrue(StockFilter.fluid("water"));
    }
}
