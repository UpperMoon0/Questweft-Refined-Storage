package dev.nstut.questweft.refined_storage;

import net.minecraft.nbt.JsonToNBT;
import org.junit.Test;
import static org.junit.Assert.*;

public class MediumFilterTest {
    @Test public void partialTagIncludesExtraFieldsAndPreservesNumericType() throws Exception {
        MediumFilter filter = MediumFilter.parse("test:cell{display:{Name:Alpha},level:3b}");
        assertEquals("test:cell", filter.id);
        assertTrue(filter.matches(JsonToNBT.getTagFromJson("{display:{Name:Alpha},level:3b,id:7}")));
        assertFalse(filter.matches(JsonToNBT.getTagFromJson("{display:{Name:Alpha},level:3}")));
        assertFalse(filter.matches(null));
        assertTrue(MediumFilter.parse("test:cell").matches(null));
        assertNull(MediumFilter.parse("{id:3}"));
        assertNull(MediumFilter.parse("test:cell{bad"));
        assertNull(MediumFilter.parse("test:cell{}x"));
        assertNull(MediumFilter.parse(new String(new char[513])));
    }
}
