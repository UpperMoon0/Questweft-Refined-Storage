package dev.nstut.questweft.refined_storage.launch;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Patch only the verified upstream method shape. Unknown revisions remain untouched. */
public final class CraftTransformer implements IClassTransformer, Opcodes {
    static final String TARGET = "com.raoulvdberge.refinedstorage.apiimpl.autocrafting.task.CraftingTask";
    static final String HOOK = "dev/nstut/questweft/refined_storage/CraftCredit";
    private static final String STACK = "Lnet/minecraft/item/ItemStack;";

    @Override public byte[] transform(String name, String mapped, byte[] original) {
        if (original != null && "com.raoulvdberge.refinedstorage.tile.TileController".equals(mapped))
            return energy(original);
        String base = "com.raoulvdberge.refinedstorage.apiimpl.network.node.NetworkNode";
        if (original != null && ((base + "Importer").equals(mapped) || (base + "Exporter").equals(mapped))) {
            return traffic(original, mapped.endsWith("Importer"));
        }
        if (original == null || !TARGET.equals(mapped)) return original;
        ClassNode owner = new ClassNode();
        new ClassReader(original).accept(owner, 0);
        for (MethodNode method : owner.methods) {
            if (!method.name.equals("updateCrafting")) continue;
            if (!install(owner, method) || !installOrder(owner)) return original;
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            owner.accept(writer);
            return writer.toByteArray();
        }
        return original;
    }

    private boolean install(ClassNode owner, MethodNode method) {
        String root = "com/raoulvdberge/refinedstorage/";
        String crafting = root + "apiimpl/autocrafting/task/Crafting";
        String network = "L" + root + "api/network/INetwork;";
        String pattern = "L" + root + "api/autocrafting/ICraftingPattern;";
        String list = "Lnet/minecraft/util/NonNullList;";
        if (owner.fields.stream().noneMatch(f -> "network".equals(f.name) && network.equals(f.desc))) return false;
        int craft = -1, output = -1;
        MethodInsnNode done = null;
        boolean byproducts = false;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction.getOpcode() == CHECKCAST && crafting.equals(((TypeInsnNode)instruction).desc)
                    && instruction.getNext().getOpcode() == ASTORE) {
                if (craft != -1) return false;
                craft = ((VarInsnNode)instruction.getNext()).var;
            }
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode)instruction;
            if (call.owner.equals(HOOK)) return false;
            if (call.name.equals("getOutput") && call.desc.equals("(" + list + ")" + STACK)
                    && call.getNext().getOpcode() == ASTORE) {
                if (craft == -1 || output != -1) return false;
                output = ((VarInsnNode)call.getNext()).var;
            }
            if (call.name.equals("getByproducts") && output != -1) byproducts = true;
            if (call.owner.equals("java/util/Iterator") && call.name.equals("remove")) {
                if (!byproducts || done != null) return false;
                done = call;
            }
        }
        if (done == null) return false;
        // The task removes this exact iteration only after outputs and byproducts are committed.
        InsnList after = new InsnList();
        after.add(new VarInsnNode(ALOAD, 0));
        after.add(new FieldInsnNode(GETFIELD, owner.name, "network", network));
        after.add(new VarInsnNode(ALOAD, craft));
        after.add(new MethodInsnNode(INVOKEVIRTUAL, crafting, "getPattern", "()" + pattern, false));
        after.add(new VarInsnNode(ALOAD, craft));
        after.add(new MethodInsnNode(INVOKEVIRTUAL, crafting, "getTook", "()" + list, false));
        after.add(new VarInsnNode(ALOAD, output));
        after.add(new VarInsnNode(ALOAD, craft));
        after.add(new MethodInsnNode(INVOKESTATIC, HOOK, "finish",
                "(" + network + pattern + list + STACK + "Ljava/lang/Object;)V", false));
        method.instructions.insert(done, after);
        return true;
    }

    private static byte[] energy(byte[] original) {
        ClassNode owner = new ClassNode();
        new ClassReader(original).accept(owner, 0);
        String api = "com/raoulvdberge/refinedstorage/api/";
        String descriptor = "(IL" + api + "util/Action;)I";
        int calls = 0;
        for (MethodNode method : owner.methods) {
            if (!method.name.equals("update") && !method.name.equals("func_73660_a")) continue;
            if (!method.desc.equals("()V")) continue;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode)insn;
                if (!call.owner.equals(api + "energy/IEnergy") || !call.name.equals("extract")
                        || !call.desc.equals(descriptor)) continue;
                method.instructions.insertBefore(insn, new VarInsnNode(ALOAD, 0));
                method.instructions.set(insn, new MethodInsnNode(INVOKESTATIC,
                        "dev/nstut/questweft/refined_storage/Traffic", "debit",
                        "(L" + call.owner + ";IL" + api + "util/Action;L" + api + "network/INetwork;)I", false));
                calls++;
            }
        }
        if (calls != 2) return original;
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        owner.accept(writer);
        return writer.toByteArray();
    }

    private static byte[] traffic(byte[] original, boolean inbound) {
        ClassNode owner = new ClassNode();
        new ClassReader(original).accept(owner, 0);
        String api = "com/raoulvdberge/refinedstorage/api/network/";
        String receiver = inbound ? api + "INetwork" : "net/minecraftforge/items/ItemHandlerHelper";
        String handler = "Lnet/minecraftforge/items/IItemHandler;";
        String signature = inbound ? "(" + STACK + "I)" + STACK : "(" + handler + STACK + "Z)" + STACK;
        String hook = "dev/nstut/questweft/refined_storage/Traffic";
        String fluid = "Lnet/minecraftforge/fluids/FluidStack;";
        String fluidOwner = inbound ? api + "INetwork" : "net/minecraftforge/fluids/capability/IFluidHandler";
        String fluidSignature = inbound ? "(" + fluid + "I)" + fluid : "(" + fluid + "Z)I";
        int calls = 0, fluids = 0;
        for (MethodNode method : owner.methods) {
            if (!method.name.equals("update") || !method.desc.equals("()V")) continue;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode)insn;
                if (call.owner.equals(hook)) return original;
                if (call.owner.equals(fluidOwner) && call.name.equals(inbound ? "insertFluidTracked" : "fill")
                        && call.desc.equals(fluidSignature)) {
                    String args = "(L" + fluidOwner + ";" + fluid + (inbound ? "I" : "Z");
                    method.instructions.insertBefore(insn, new VarInsnNode(ALOAD, 0));
                    method.instructions.set(insn, new MethodInsnNode(INVOKESTATIC, hook, inbound ? "acceptFluid" : "deliverFluid",
                            args + "L" + api + "node/INetworkNode;)" + (inbound ? fluid : "I"), false));
                    fluids++;
                    continue;
                }
                if (!call.owner.equals(receiver) || !call.name.equals(inbound ? "insertItemTracked" : "insertItem")
                        || !call.desc.equals(signature)) continue;
                String args = inbound ? "L" + receiver + ";" + STACK + "I" : handler + STACK + "Z";
                method.instructions.insertBefore(insn, new VarInsnNode(ALOAD, 0));
                method.instructions.set(insn, new MethodInsnNode(INVOKESTATIC, hook, inbound ? "accept" : "deliver",
                        "(" + args + "L" + api + "node/INetworkNode;)" + STACK, false));
                calls++;
            }
        }
        if (calls != (inbound ? 1 : 2) || fluids != calls) return original;
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        owner.accept(writer);
        return writer.toByteArray();
    }

    private static boolean installOrder(ClassNode owner) {
        String api = "com/raoulvdberge/refinedstorage/api/";
        String network = "L" + api + "network/INetwork;";
        for (MethodNode method : owner.methods) {
            if (!method.name.equals("update") || !method.desc.equals("()Z")) continue;
            int returns = 0;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (insn.getOpcode() != IRETURN) continue;
                InsnList report = new InsnList();
                report.add(new InsnNode(DUP));
                report.add(new VarInsnNode(ALOAD, 0));
                report.add(new VarInsnNode(ALOAD, 0));
                report.add(new FieldInsnNode(GETFIELD, owner.name, "network", network));
                report.add(new MethodInsnNode(INVOKESTATIC, HOOK, "order",
                        "(ZL" + api + "autocrafting/task/ICraftingTask;" + network + ")V", false));
                method.instructions.insertBefore(insn, report);
                returns++;
            }
            return returns == 3;
        }
        return false;
    }
}
