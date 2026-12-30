package dev.nstut.questweft.refined_storage.launch;

import org.junit.Test;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.io.InputStream;
import static org.junit.Assert.*;

public class CraftTransformerTest {
    @Test public void patchActualReleaseExactlyOnce() throws Exception {
        String name = CraftTransformer.TARGET;
        try (InputStream in = getClass().getResourceAsStream("/" + name.replace('.', '/') + ".class")) {
            assertNotNull(in);
            ClassWriter writer = new ClassWriter(0);
            new ClassReader(in).accept(writer, 0);
            byte[] original = writer.toByteArray();
            CraftTransformer transformer = new CraftTransformer();
            assertSame(original, transformer.transform(name, "other.Class", original));
            byte[] patched = transformer.transform(name, name, original);
            assertNotSame(original, patched);
            assertSame(patched, transformer.transform(name, name, patched));
            ClassNode owner = new ClassNode();
            new ClassReader(patched).accept(owner, 0);
            int reports = 0;
            for (MethodNode method : owner.methods) {
                if (method.name.equals("update")) {
                    int orders = 0;
                    for (AbstractInsnNode insn : method.instructions.toArray()) {
                        if (insn instanceof MethodInsnNode && ((MethodInsnNode)insn).name.equals("order")) orders++;
                    }
                    assertEquals(3, orders);
                    new org.objectweb.asm.tree.analysis.Analyzer<>(new org.objectweb.asm.tree.analysis.BasicVerifier())
                            .analyze(owner.name, method);
                }
                if (!method.name.equals("updateCrafting")) continue;
                for (AbstractInsnNode instruction : method.instructions.toArray()) {
                    if (!(instruction instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode)instruction;
                    if (call.owner.equals(CraftTransformer.HOOK) && call.name.equals("finish")) reports++;
                }
                new org.objectweb.asm.tree.analysis.Analyzer<>(new org.objectweb.asm.tree.analysis.BasicVerifier())
                        .analyze(owner.name, method);
            }
            assertEquals(1, reports);
        }
    }

    @Test public void verifyBothDeviceHooksAgainstPinnedNodes() throws Exception {
        for (String suffix : new String[]{"Importer", "Exporter", "Controller"}) {
            String name = suffix.equals("Controller") ? "com.raoulvdberge.refinedstorage.tile.TileController"
                    : "com.raoulvdberge.refinedstorage.apiimpl.network.node.NetworkNode" + suffix;
            try (InputStream in = getClass().getResourceAsStream("/" + name.replace('.', '/') + ".class")) {
                ClassWriter writer = new ClassWriter(0);
                new ClassReader(in).accept(writer, 0);
                byte[] original = writer.toByteArray();
                CraftTransformer transformer = new CraftTransformer();
                byte[] patched = transformer.transform(name, name, original);
                assertNotSame(original, patched);
                assertSame(patched, transformer.transform(name, name, patched));
                ClassNode owner = new ClassNode();
                new ClassReader(patched).accept(owner, 0);
                for (MethodNode method : owner.methods) if (method.name.equals("update")) {
                    new org.objectweb.asm.tree.analysis.Analyzer<>(new org.objectweb.asm.tree.analysis.BasicVerifier())
                            .analyze(owner.name, method);
                }
            }
        }
    }
}
