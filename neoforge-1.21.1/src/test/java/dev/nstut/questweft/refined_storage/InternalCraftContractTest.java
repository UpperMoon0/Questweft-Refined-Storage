package dev.nstut.questweft.refined_storage;

import java.io.IOException;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

import static org.junit.jupiter.api.Assertions.*;

class InternalCraftContractTest {
    @Test void outputsAndByproductsPrecedeTheSingleCommittedIteration() throws IOException {
        var owner = new ClassNode();
        try (var in = getClass().getResourceAsStream(
                "/com/refinedmods/refinedstorage/api/autocrafting/task/InternalTaskPattern.class")) {
            assertNotNull(in);
            new ClassReader(in).accept(owner, ClassReader.SKIP_FRAMES);
        }
        var step = owner.methods.stream().filter(m -> m.name.equals("step")).findFirst().orElseThrow();
        var events = new ArrayList<String>();
        for (var instruction : step.instructions) {
            if (instruction instanceof MethodInsnNode call) {
                switch (call.name) {
                    case "extractAll", "forEach", "useIteration" -> events.add(call.name);
                }
            }
        }
        assertEquals(java.util.List.of("extractAll", "extractAll", "forEach", "forEach", "useIteration"), events);
    }
}
