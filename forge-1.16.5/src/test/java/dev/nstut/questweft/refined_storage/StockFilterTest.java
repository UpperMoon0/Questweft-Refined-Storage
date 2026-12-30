package dev.nstut.questweft.refined_storage;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class StockFilterTest {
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
        assertFalse(StockFilter.fluid("water"));
    }
}
