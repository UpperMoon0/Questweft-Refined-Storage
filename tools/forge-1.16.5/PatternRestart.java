package dev.nstut.questweft.refined_storage;

import static dev.nstut.questweft.refined_storage.LegacyFactoryTest.*;

import com.refinedmods.refinedstorage.api.autocrafting.ICraftingManager;
import com.refinedmods.refinedstorage.api.autocrafting.task.ICraftingTask;
import com.refinedmods.refinedstorage.api.network.INetwork;
import com.refinedmods.refinedstorage.api.util.Action;
import com.refinedmods.refinedstorage.item.PatternItem;
import com.refinedmods.refinedstorage.tile.CrafterTile;
import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.*;
import java.util.UUID;
import net.minecraft.fluid.Fluids;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.*;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.fluids.FluidStack;

/** Dedicated test build only. The second process must load all state from disk. */
final class PatternRestart {
    private static final boolean RESUME = Boolean.getBoolean("questweft.resumePattern");
    private static final long BASE = 0xB22600L;
    private static final BlockPos POS = new BlockPos(5, 40, 5);
    private static final Item[] INPUT = {Items.SAND, Items.RED_SAND, Items.COBBLESTONE};
    private static final ResourceLocation[] KEYS = new ResourceLocation[3];
    private static UUID pending;
    private static int selected;
    private static boolean sent;

    private static void objective(int index, boolean fluid, ResourceLocation key) {
        Task goal = TaskType.createTask(quest, "questweft_refined_storage:" +
                (fluid ? "fluid_job" : "processing_job"));
        goal.id = BASE + 16 + index;
        CompoundNBT config = new CompoundNBT();
        config.putLong("count", 128);
        if (key != null) config.putString("recipe", key.toString());
        config.putString("output", fluid ? "minecraft:lava" : "minecraft:glass");
        goal.readData(config);
        goal.onCreated();
    }

    private static void verify(int... counts) {
        for (int i = 0; i < counts.length; i++) {
            Task goal = file.getTask(BASE + 16 + i);
            check(goal != null, "Missing task " + i);
            check(rs.getProgress(goal) == counts[i], "Task " + i + " expected " + counts[i]
                    + " got " + rs.getProgress(goal));
            check(unbound.getProgress(goal) == 0, "Rival credited " + i);
        }
    }

    private static void setup(ServerWorld level) throws Exception {
        level.setChunkForced(0, 0, true);
        level.getChunk(0, 0);
        file = ServerQuestFile.INSTANCE;
        unbound = file.getData(new UUID(16, 4));
        if (RESUME) {
            rs = file.getData(new UUID(16, 3));
            crafter = (CrafterTile)level.getBlockEntity(POS.east());
            pending = UUID.fromString(System.getProperty("questweft.patternTask"));
            KEYS[2] = new ResourceLocation(System.getProperty("questweft.expectedPattern"));
            return;
        }
        chapter = new Chapter(file, file.defaultChapterGroup);
        chapter.id = BASE;
        chapter.onCreated();
        quest = new Quest(chapter);
        quest.id = BASE + 1;
        quest.onCreated();
        block(level, POS.west(), "refinedstorage:1k_storage_block");
        block(level, POS, "refinedstorage:creative_controller");
        block(level, POS.below(), "refinedstorage:64k_fluid_storage_block");
        crafter = (CrafterTile)block(level, POS.east(), "refinedstorage:crafter");
        external = (IInventory)block(level, POS.east().relative(crafter.getNode().getDirection()), "minecraft:barrel");
        for (int i = 0; i < INPUT.length; i++) {
            ItemStack stack = pattern(INPUT[i]);
            PatternItem.setProcessing(stack, true);
            if (i < 2) PatternItem.setOutputSlot(stack, 0, new ItemStack(Items.GLASS));
            else PatternItem.setFluidOutputSlot(stack, 0, new FluidStack(Fluids.LAVA, 1000));
            crafter.getNode().getPatternInventory().setStackInSlot(i, stack);
            KEYS[i] = PatternKey.of(stack);
            objective(i, i == 2, KEYS[i]);
        }
        check(!KEYS[0].equals(KEYS[1]), "Glass layouts have identical keys");
        objective(3, false, null);
        objective(4, true, KEYS[0]);
        rs = bind(level, crafter);
        file.refreshIDMap();
    }

    private static void tracked(INetwork net, int amount) {
        check(net.insertFluidTracked(new FluidStack(Fluids.LAVA, amount), amount).isEmpty(), "Lava rejected");
    }

    private static void waiting(ICraftingManager manager) {
        ICraftingTask order = manager.getTask(pending);
        check(manager.getTasks().size() == 1 && order != null, "Missing partial order " + pending);
        check(order.getQuantity() == 1000 && KEYS[2].equals(PatternKey.of(order.getPattern().getStack())),
                "Changed order or layout");
        verify(1, 1, 0, 2, 0);
    }

    static void run(ServerWorld level) throws Exception {
        if (++tick == 1) setup(level);
        if (tick < 100) return;
        INetwork net = crafter.getNode().getNetwork();
        ICraftingManager manager = net.getCraftingManager();
        if (RESUME) {
            if (tick == 100 || tick == 130) {
                waiting(manager);
                System.out.println("RS_RESUME task=" + pending + " key=" + KEYS[2]
                        + " received=" + (tick == 100 ? 400 : 999) + " jobs=0");
                tracked(net, tick == 100 ? 599 : 1);
            }
            if (tick == 190) {
                check(manager.getTasks().isEmpty(), "Order not completed after final mB");
                verify(1, 1, 1, 2, 0);
                System.out.println("RS_RESTART_PASS received=1000 jobs=1 wrong=0 glass=1+1 rival=0");
                passed = true;
            }
            return;
        }
        if (tick == 100 || tick == 220) {
            if (tick == 100) {
                check(manager.getPatterns().size() == 3, "Patterns unavailable");
                for (Item input : INPUT)
                    check(net.insertItem(new ItemStack(input), 1, Action.PERFORM).isEmpty(), "Input rejected");
                System.out.println("RS_LAYOUTS sand=" + KEYS[0] + " red_sand=" + KEYS[1]);
            }
            ICraftingTask glass = manager.request(crafter, new ItemStack(Items.GLASS), 1);
            check(glass != null, "Glass order rejected");
            ResourceLocation layout = PatternKey.of(glass.getPattern().getStack());
            selected = KEYS[0].equals(layout) ? 0 : 1;
            check(KEYS[selected].equals(layout), "Unexpected glass layout");
            sent = false;
        }
        if (!sent && !external.getItem(0).isEmpty()) {
            check(external.getItem(0).getItem() == INPUT[selected], "Wrong dispatched input");
            external.removeItem(0, 1);
            if (selected == 2) tracked(net, 400);
            else check(net.insertItemTracked(new ItemStack(Items.GLASS), 1).isEmpty(), "Glass rejected");
            sent = true;
        }
        if (tick == 180 || tick == 300) {
            check(sent && manager.getTasks().isEmpty(), "Waiting for glass");
            if (tick == 180) {
                verify(1 - selected, selected, 0, 1, 0);
                crafter.getNode().getPatternInventory().setStackInSlot(selected, ItemStack.EMPTY);
            } else verify(1, 1, 0, 2, 0);
            System.out.println("RS_GLASS selected=" + selected + " sand=" + rs.getProgress(file.getTask(BASE + 16))
                    + " red_sand=" + rs.getProgress(file.getTask(BASE + 17))
                    + " total=" + rs.getProgress(file.getTask(BASE + 19)) + " rival=0");
        }
        if (tick == 320) {
            selected = 2;
            sent = false;
            pending = manager.request(crafter, new FluidStack(Fluids.LAVA, 1000), 1000).getId();
        }
        if (tick == 400) {
            check(sent, "No partial dispatch");
            waiting(manager);
            file.save();
            file.saveNow();
            System.out.println("RS_CHECKPOINT task=" + pending + " key=" + KEYS[2] + " received=400 jobs=0");
            passed = true;
        }
    }
}
