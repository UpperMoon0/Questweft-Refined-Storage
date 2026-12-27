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
        for (MethodNode method : owner.methods) {
            if (method.name.equals("onCancelled")) cancelled = true;
            if (!method.name.equals("update")) continue;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (insn instanceof MethodInsnNode && ((MethodInsnNode)insn).name.equals("getStacks")) buffers++;
                if (insn.getOpcode() == Opcodes.IRETURN) {
                    assertEquals(4, buffers);
                    returns++;
                }
            }
        }
        assertTrue(cancelled);
        assertEquals(2, returns);
    }
}
