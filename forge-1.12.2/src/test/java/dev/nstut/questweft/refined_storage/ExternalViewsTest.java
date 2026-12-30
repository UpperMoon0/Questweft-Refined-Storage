package dev.nstut.questweft.refined_storage;

import static org.junit.Assert.*;
import org.junit.Test;

public class ExternalViewsTest {
    @Test public void oneBackingCanHaveThreeViewsAndIndependentStock() {
        Object chest = new Object();
        ExternalViews views = new ExternalViews();
        views.observe(chest, chest, () -> 13);
        views.observe(chest, chest, () -> 13);
        views.observe(new Object(), chest, () -> 13);
        views.observe(new Object(), new Object(), () -> { throw new AssertionError("single read"); });
        assertEquals(18, views.stock(44));
        assertEquals(-1, views.stock(38));
    }

    @Test public void conflictingReadingsOrFacesCannotGiveAnExactZero() {
        Object chest = new Object();
        ExternalViews views = new ExternalViews();
        views.observe(chest, chest, () -> 7);
        views.observe(chest, chest, () -> 6);
        assertEquals(-1, views.stock(13));
        views = new ExternalViews();
        views.observe(chest, chest, () -> 0);
        views.observe(chest, new Object(), () -> 0);
        assertEquals(-1, views.stock(0));
    }
}
