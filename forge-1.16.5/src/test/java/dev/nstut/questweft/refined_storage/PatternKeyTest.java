package dev.nstut.questweft.refined_storage;

import net.minecraft.nbt.JsonToNBT;
import net.minecraft.util.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PatternKeyTest {
    @Test void compoundOrderIsIrrelevantButSlotOrderAndTypesMatter() throws Exception {
        ResourceLocation key = PatternKey.fromTag(JsonToNBT.parseTag("{input:[{id:stone,n:1},{id:dirt}],out:glass}"));
        assertEquals(key, PatternKey.fromTag(JsonToNBT.parseTag("{out:glass,input:[{n:1,id:stone},{id:dirt}]}")));
        assertNotEquals(key, PatternKey.fromTag(JsonToNBT.parseTag("{input:[{id:dirt},{id:stone,n:1}],out:glass}")));
        assertNotEquals(key, PatternKey.fromTag(JsonToNBT.parseTag("{input:[{id:stone,n:1b},{id:dirt}],out:glass}")));
        assertEquals("questweft_refined_storage", key.getNamespace());
        assertTrue(key.getPath().startsWith("pattern/"));
    }
}
