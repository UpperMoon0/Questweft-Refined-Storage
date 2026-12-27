package dev.nstut.questweft.refined_storage;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

import static org.junit.jupiter.api.Assertions.*;

class CraftingContractTest {
    @Test void internalCraftCallbackFollowsConsumptionAndOutput() throws IOException {
        var owner = new ClassNode();
        try (var stream = getClass().getResourceAsStream(
                "/com/refinedmods/refinedstorage/apiimpl/autocrafting/task/v6/node/CraftingNode.class")) {
            assertNotNull(stream);
            new ClassReader(stream).accept(owner, ClassReader.SKIP_FRAMES);
        }
        var update = owner.methods.stream().filter(m -> m.name.equals("update")).findFirst().orElseThrow();
        var events = new ArrayList<String>();
        for (var instruction : update.instructions) {
            if (!(instruction instanceof MethodInsnNode call)) continue;
            if (List.of("extractFromInternalItemStorage", "getOutput", "getByproducts", "onSingleDone").contains(call.name))
                events.add(call.name);
        }
        assertEquals(List.of("extractFromInternalItemStorage", "extractFromInternalItemStorage",
                "getOutput", "getByproducts", "onSingleDone"), events);
        assertTrue(update.localVariables.stream().anyMatch(local -> local.index == 12 && local.desc.equals("Ljava/util/List;")));
        assertTrue(update.localVariables.stream().anyMatch(local -> local.index == 13 &&
                local.desc.equals("Lnet/minecraft/world/item/ItemStack;")));
    }
}
