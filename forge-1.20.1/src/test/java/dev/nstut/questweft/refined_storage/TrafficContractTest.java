package dev.nstut.questweft.refined_storage;

import java.io.InputStream;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;
import static org.junit.jupiter.api.Assertions.*;

class TrafficContractTest {
    private ClassNode read(String name) throws Exception {
        try (InputStream in = getClass().getResourceAsStream(name + ".class")) {
            assertNotNull(in, name);
            ClassNode result = new ClassNode();
            new ClassReader(in).accept(result, ClassReader.SKIP_FRAMES);
            return result;
        }
    }

    private static Object value(AnnotationNode annotation, String key) {
        int i = annotation.values.indexOf(key);
        return i < 0 ? null : annotation.values.get(i + 1);
    }

    @Test void redirectsWrapOnlyThePinnedCallsAndPreserveTheirDescriptors() throws Exception {
        for (String mixin : new String[]{"ImportTraffic", "ExportTraffic"}) {
            ClassNode hook = read("mixin/" + mixin);
            AnnotationNode annotation = hook.invisibleAnnotations.stream()
                    .filter(a -> a.desc.endsWith("/Mixin;")).findFirst().get();
            Type type = (Type)((List<?>)value(annotation, "value")).get(0);
            ClassNode owner = read("/" + type.getInternalName());
            int redirects = 0;
            for (MethodNode handler : hook.methods) {
                if (handler.visibleAnnotations == null) continue;
                for (AnnotationNode redirect : handler.visibleAnnotations) {
                    if (!redirect.desc.endsWith("/Redirect;")) continue;
                    String name = (String)((List<?>)value(redirect, "method")).get(0);
                    AnnotationNode at = (AnnotationNode)value(redirect, "at");
                    String target = (String)value(at, "target");
                    Integer ordinal = (Integer)value(at, "ordinal");
                    int matches = 0;
                    for (MethodNode method : owner.methods) {
                        if (!method.name.equals(name)) continue;
                        for (AbstractInsnNode insn : method.instructions.toArray()) {
                            if (!(insn instanceof MethodInsnNode)) continue;
                            MethodInsnNode call = (MethodInsnNode)insn;
                            String receiver = "L" + call.owner + ";";
                            if (!target.equals(receiver + call.name + call.desc)) continue;
                            matches++;
                            String expected = call.getOpcode() == Opcodes.INVOKESTATIC
                                    ? call.desc : "(" + receiver + call.desc.substring(1);
                            assertEquals(expected, handler.desc);
                        }
                    }
                    assertEquals(ordinal == null ? 1 : ordinal + 1, matches, target);
                    redirects++;
                }
            }
            assertTrue(redirects > 0);
        }
    }

    @Test void fluidCapacityProbePrecedesExecution() throws Exception {
        var owner = read("/com/refinedmods/refinedstorage/apiimpl/network/node/ExporterNetworkNode");
        var actions = new java.util.ArrayList<String>();
        String action = null;
        for (var method : owner.methods) {
            if (!method.name.equals("update")) continue;
            for (var instruction : method.instructions) {
                if (instruction instanceof FieldInsnNode field && field.owner.endsWith("IFluidHandler$FluidAction"))
                    action = field.name;
                if (instruction instanceof MethodInsnNode call && call.name.equals("fill")) {
                    actions.add(action);
                    action = null;
                }
            }
        }
        assertEquals(List.of("SIMULATE", "EXECUTE"), actions);
    }

    @Test void networkDebitUsesTheMeasuredStorageAndNoSimulation() throws Exception {
        var owner = read("/com/refinedmods/refinedstorage/apiimpl/network/Network");
        int calls = 0;
        for (var method : owner.methods) {
            if (!method.name.equals("update")) continue;
            for (var instruction : method.instructions) {
                if (instruction instanceof MethodInsnNode call && call.name.equals("extractEnergyBypassCanExtract")) {
                    assertEquals("(IZ)V", call.desc);
                    assertEquals(Opcodes.ICONST_0, call.getPrevious().getOpcode());
                    calls++;
                }
            }
        }
        assertEquals(1, calls);
    }
}
