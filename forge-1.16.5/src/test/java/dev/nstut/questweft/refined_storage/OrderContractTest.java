package dev.nstut.questweft.refined_storage;

import java.io.InputStream;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import static org.junit.jupiter.api.Assertions.*;

class OrderContractTest {
    @Test void pinnedTaskChecksBothBuffersBeforeItsTerminalReturn() throws Exception {
        ClassNode owner = new ClassNode();
        try (InputStream in = getClass().getResourceAsStream(
                "/com/refinedmods/refinedstorage/apiimpl/autocrafting/task/v6/CraftingTask.class")) {
            assertNotNull(in);
            new ClassReader(in).accept(owner, 0);
        }
        int returns = 0, buffers = 0;
        boolean cancelled = false;
        int updates = 0, removals = 0;
        for (MethodNode method : owner.methods) {
            if (method.name.equals("onCancelled")) cancelled = true;
            if (!method.name.equals("update")) continue;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (insn instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) insn;
                    if (call.name.equals("getStacks")) buffers++;
                    if (call.owner.endsWith("/node/Node") && call.name.equals("update")) {
                        assertEquals(1, returns, "Only the earlier empty-node branch may finish the order");
                        updates++;
                    }
                    if (call.name.equals("removeMarkedForRemoval")) {
                        assertEquals(1, updates);
                        removals++;
                    }
                }
                if (insn.getOpcode() == Opcodes.IRETURN) {
                    assertEquals(4, buffers);
                    if (returns == 1) {
                        assertEquals(1, removals);
                        assertEquals(Opcodes.ICONST_0, insn.getPrevious().getOpcode(),
                                "An update committing node work must return false");
                    }
                    returns++;
                }
            }
        }
        assertTrue(cancelled);
        assertEquals(2, returns);
    }
}
