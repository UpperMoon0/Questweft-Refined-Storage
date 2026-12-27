package dev.nstut.questweft.refined_storage;

import org.junit.Test;
import static org.junit.Assert.*;

public class TransferWindowTest {
    @Test public void onlyCompletedTicksCount() {
        Object grid = new Object();
        TransferWindow window = new TransferWindow();
        window.add(grid, 100, 5);
        window.add(grid, 100, 7);
        window.add(grid, 101, 1);
        assertEquals(0, window.read(grid, 100));
        assertEquals(12, window.read(grid, 101));
        assertEquals(13, window.read(grid, 120));
        assertEquals(1, window.read(grid, 121));
        assertEquals(0, window.read(grid, 122));
    }

    @Test public void topologyAndRefusalDoNotCreateTraffic() {
        Object first = new Object(), second = new Object();
        TransferWindow window = new TransferWindow();
        window.add(first, 0, 12);
        assertEquals(0, window.read(second, 1));
        window.add(second, 1, 5);
        window.add(second, 1, 0);
        assertEquals(5, window.read(second, 2));
        assertEquals(0, window.read(first, 2));
    }

    @Test public void highTrafficRemainsBoundedAndOverflowIsUnavailable() {
        Object grid = new Object();
        TransferWindow window = new TransferWindow();
        for (int i = 0; i < 100000; ++i) window.add(grid, i, 100);
        assertEquals(2000, window.read(grid, 100000));
        window.add(grid, 100000, Long.MAX_VALUE);
        assertEquals(-1, window.read(grid, 100001));
    }
}
