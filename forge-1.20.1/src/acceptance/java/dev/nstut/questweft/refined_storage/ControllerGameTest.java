package dev.nstut.questweft.refined_storage;

import com.refinedmods.refinedstorage.RSItems;
import com.refinedmods.refinedstorage.api.util.Action;
import com.refinedmods.refinedstorage.blockentity.CrafterBlockEntity;
import com.refinedmods.refinedstorage.item.PatternItem;
import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.gametest.GameTestHolder;
import java.util.List;
import java.util.UUID;

@GameTestHolder("questweft_refined_storage")
public class ControllerGameTest {
    @GameTestGenerator
    public static List<TestFunction> tests() {
        return List.of(new TestFunction("controller", "orders", "questweft_refined_storage:empty",
                480, 0, true, ControllerGameTest::monitorController));
    }

    // Test-only equivalent of a player linking the autocrafter without a connected client.
    private static boolean bind(MinecraftServer server, UUID team, BlockEntity machine) {
        try {
            var bindings = Class.forName("dev.nstut.questweft.Bindings");
            var of = bindings.getDeclaredMethod("of", MinecraftServer.class);
            var bind = bindings.getDeclaredMethod("bind", UUID.class, BlockEntity.class);
            of.setAccessible(true);
            bind.setAccessible(true);
            return (boolean)bind.invoke(of.invoke(null, server), team, machine);
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }

    private static ItemStack pattern(Item input) {
        var stack = new ItemStack(RSItems.PATTERN.get());
        PatternItem.setToCurrentVersion(stack);
        PatternItem.setProcessing(stack, false);
        PatternItem.setInputSlot(stack, 0, new ItemStack(input));
        return stack;
    }

    private static void monitorController(GameTestHelper test) {
        var level = test.getLevel();
        var pos = new BlockPos(1, 1, 1);
        var storage = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("refinedstorage:1k_storage_block")).orElseThrow();
        test.setBlock(pos.west(), storage);
        storage.setPlacedBy(level, test.absolutePos(pos.west()), storage.defaultBlockState(), null, new ItemStack(storage));
        test.setBlock(pos, BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("refinedstorage:creative_controller")).orElseThrow());
        test.setBlock(pos.east(), BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("refinedstorage:crafter")).orElseThrow());
        var machine = (CrafterBlockEntity)level.getBlockEntity(test.absolutePos(pos.east()));
        test.assertTrue(machine != null, "Missing crafter");
        var node = machine.getNode();
        node.getPatternInventory().setStackInSlot(0, pattern(Items.IRON_BLOCK));
        node.getPatternInventory().setStackInSlot(1, pattern(Items.IRON_INGOT));
        var file = ServerQuestFile.INSTANCE;
        var chapter = new Chapter(62002, file, file.getDefaultChapterGroup());
        chapter.onCreated();
        var quest = new Quest(62001, chapter);
        quest.onCreated();
        var team = file.getOrCreateTeamData(UUID.randomUUID());
        var other = file.getOrCreateTeamData(UUID.randomUUID());
        test.assertTrue(bind(level.getServer(), team.getTeamId(), machine), "Cannot bind autocrafter");
        var type = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_refined_storage:completed_job"));
        var job = type.createTask(62004, quest);
        var intermediate = type.createTask(62005, quest);
        var work = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_refined_storage:internal_craft")).createTask(62006, quest);
        var config = new net.minecraft.nbt.CompoundTag();
        config.putLong("count", 20);
        config.putString("output", "minecraft:iron_nugget");
        job.readData(config);
        job.onCreated();
        work.readData(config);
        work.onCreated();
        config.putString("output", "minecraft:iron_ingot");
        intermediate.readData(config);
        intermediate.onCreated();

        file.refreshIDMap();
        test.runAfterDelay(60, () -> {
            var network = node.getNetwork();
            test.assertTrue(node.isActive() && network != null, "Offline crafter");
            test.assertTrue(node.getPatterns().size() == 2, "Missing patterns");
            var nuggets = new ItemStack(Items.IRON_NUGGET);
            test.assertTrue(network.insertItem(nuggets, 1, Action.PERFORM).isEmpty(), "Deposit rejected");
            test.assertTrue(network.extractItem(nuggets, 1, Action.PERFORM).getCount() == 1, "Withdrawal failed");
            test.assertTrue(team.getProgress(job) == 0 && team.getProgress(work) == 0, "Deposit credited");
            test.assertTrue(network.insertItem(new ItemStack(Items.IRON_BLOCK), 1, Action.PERFORM).isEmpty(), "Input rejected");
            var manager = network.getCraftingManager();
            var request = manager.request(machine, nuggets, 81);
            test.assertTrue(request != null, "Multistage request rejected");
            test.runAfterDelay(330, () -> {
                test.assertTrue(manager.getTasks().isEmpty(), "Unfinished request");
                test.assertTrue(network.extractItem(nuggets, 81, Action.SIMULATE).getCount() == 81, "Missing output");
                test.assertTrue(team.getProgress(job) == 1, "Expected one completed root job");
                test.assertTrue(team.getProgress(intermediate) == 0, "Intermediate pattern counted as order");
                test.assertTrue(team.getProgress(work) == 9, "Expected nine final operations");
                test.assertTrue(other.getProgress(job) == 0 && other.getProgress(work) == 0, "Wrong team credited");
                job.deleteSelf();
                intermediate.deleteSelf();
                work.deleteSelf();
                quest.deleteSelf();
                chapter.deleteSelf();
                bind(level.getServer(), team.getTeamId(), null);
                test.succeed();
                com.mojang.logging.LogUtils.getLogger().info("Questweft Refined Storage controller acceptance passed");
            });
        });
    }
}
