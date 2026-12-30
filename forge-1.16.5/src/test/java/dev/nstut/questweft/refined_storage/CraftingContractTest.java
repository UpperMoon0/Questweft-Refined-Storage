package dev.nstut.questweft.refined_storage;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.AbstractInsnNode;
import static org.junit.jupiter.api.Assertions.*;

class CraftingContractTest {
    @Test void verifyCommitSequenceInPinnedDependency() throws Exception {
        ClassNode owner = new ClassNode();
        try (InputStream in = getClass().getResourceAsStream("/com/refinedmods/refinedstorage/apiimpl/autocrafting/task/v6/node/CraftingNode.class")) {
            assertNotNull(in);
            new ClassReader(in).accept(owner, ClassReader.SKIP_FRAMES);
        }
        List<String> events = new ArrayList<>();
        for (org.objectweb.asm.tree.MethodNode method : owner.methods) {
            if (!method.name.equals("update")) continue;
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode)instruction;
                if (call.name.equals("extractFromInternalItemStorage")) events.add("extract");
                if (call.name.equals("getOutput")) events.add("output");
                if (call.name.equals("getByproducts")) events.add("byproducts");
                if (call.name.equals("next") && call.owner.equals(owner.name) && call.desc.equals("()V")) events.add("advance");
                if (call.name.equals("onSingleDone")) events.add("commit");
                if (call.name.equals("onAllDone")) events.add("finish");
            }
        }
        assertEquals(Arrays.asList("extract", "extract", "output", "byproducts", "advance", "commit", "finish"), events);
    }
}
