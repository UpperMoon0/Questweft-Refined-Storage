package dev.nstut.questweft.refined_storage;

import com.refinedmods.refinedstorage.RSItems;
import com.refinedmods.refinedstorage.api.util.Action;
import com.refinedmods.refinedstorage.blockentity.CrafterBlockEntity;
import com.refinedmods.refinedstorage.item.PatternItem;
import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import dev.nstut.questweft.api.EditorRules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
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
                540, 0, true, ControllerGameTest::monitorController));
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
        var rule = EditorRules.forMetric(ResourceLocation.parse("questweft_refined_storage:disks"));
        test.assertTrue(rule.problem("refinedstorage:1k_storage_disk").isEmpty(), "Valid disk target rejected");
        test.assertTrue(rule.problem("minecraft:iron_ingot").equals("questweft.editor.disk"), "Invalid disk target accepted");
        test.assertTrue(rule.problem("refinedstorage:1k_storage_disk@up").equals("questweft.editor.unsided"), "Side accepted");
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
            // Register one follow-up at a time. onEachTick inside a delayed callback
            // resizes the active GameTest schedule and can replay the submission.
            class ReloadOrder {
                boolean saved;
                boolean restored;

                void poll() {
                    if (!saved && team.getProgress(work) > 0) {
                        test.assertTrue(team.getProgress(work) < 9 && team.getProgress(job) == 0, "No partial stage");
                        manager.readFromNbt(manager.writeToNbt(new net.minecraft.nbt.CompoundTag()));
                        saved = true;
                    } else if (saved && manager.getTask(request.getId()) != request) {
                        test.assertTrue(manager.getTask(request.getId()) != null, "Snapshot disappeared");
                        restored = true;
                        System.out.println("Questweft RS active task UUID restored");
                        return;
                    }
                    test.runAfterDelay(1, this::poll);
                }
            }
            var reload = new ReloadOrder();
            test.runAfterDelay(1, reload::poll);
            test.runAfterDelay(330, () -> {
                test.assertTrue(reload.restored, "No active task reload");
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
                verifyFaces(test, pos, network, () -> {
                    test.setBlock(pos.west(), Blocks.AIR);
                    test.setBlock(pos.east(), Blocks.AIR);
                    test.setBlock(pos, Blocks.AIR);
                    test.succeed();
                    com.mojang.logging.LogUtils.getLogger().info("Questweft Refined Storage controller acceptance passed");
                });
            });
        });
    }

    // Both adapters and both backing barrels are real level blocks. Drive the work methods
    // synchronously after normal network formation so each rejection can be checked directly.
    private static void verifyFaces(GameTestHelper test, BlockPos center, com.refinedmods.refinedstorage.api.network.INetwork network, Runnable finish) {
        var level = test.getLevel();
        var in = center.north();
        var out = center.south();
        var direction = com.refinedmods.refinedstorage.block.BlockDirection.ANY.getProperty();
        for (var pos : List.of(in, out)) {
            test.setBlock(pos.above(), Blocks.BARREL);
            var id = pos.equals(in) ? "importer" : "exporter";
            test.setBlock(pos, BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("refinedstorage:" + id)).orElseThrow()
                    .defaultBlockState().setValue(direction, net.minecraft.core.Direction.UP));
        }
        // GameTestHelper sets the blocks directly, bypassing the player placement event.
        // Perform the same discovery as NetworkNodeListener for this already-running grid.
        network.getNodeGraph().invalidate(Action.PERFORM, network.getLevel(), network.getPosition());
        var source = (net.minecraft.world.Container)level.getBlockEntity(test.absolutePos(in.above()));
        var sink = (net.minecraft.world.Container)level.getBlockEntity(test.absolutePos(out.above()));
        var key = new ItemStack(Items.DIAMOND);
        java.util.function.IntSupplier stock = () -> network.extractItem(key, 8, Action.SIMULATE).getCount();
        test.runAfterDelay(45, () -> {
            var importer = ((com.refinedmods.refinedstorage.blockentity.ImporterBlockEntity)
                    level.getBlockEntity(test.absolutePos(in))).getNode();
            var exporter = ((com.refinedmods.refinedstorage.blockentity.ExporterBlockEntity)
                    level.getBlockEntity(test.absolutePos(out))).getNode();
            // Advance each node through at least two normal upgrade intervals.
            Runnable send = () -> { for (int j = 0; j < 64; j++) exporter.update(); };
            Runnable receive = () -> { for (int j = 0; j < 64; j++) importer.update(); };
            test.assertTrue(importer.getNetwork() == network && exporter.getNetwork() == network
                    && importer.isActive() && exporter.isActive(), "Disconnected block face");
            exporter.getItemFilters().setStackInSlot(0, key.copy());
            for (int slot = 0; slot < sink.getContainerSize(); slot++)
                sink.setItem(slot, new net.minecraft.world.item.ItemStack(Items.STONE, 64));
            source.setItem(0, new net.minecraft.world.item.ItemStack(Items.DIAMOND, 2));
            for (int i = 0; i < 4; i++) receive.run();
            test.assertTrue(source.isEmpty() && stock.getAsInt() == 2, "Barrel imports");
            send.run();
            test.assertTrue(stock.getAsInt() == 2, "Full barrel consumed items");
            sink.setItem(0, new net.minecraft.world.item.ItemStack(Items.DIAMOND, 63));
            send.run();
            send.run();
            test.assertTrue(stock.getAsInt() == 1 && sink.getItem(0).getCount() == 64, "Partial acceptance");
            sink.setItem(0, net.minecraft.world.item.ItemStack.EMPTY);
            send.run();
            test.assertTrue(stock.getAsInt() == 0 && sink.getItem(0).getCount() == 1, "Retry failed");
            source.setItem(0, sink.removeItem(0, 1));
            receive.run();
            send.run();
            test.assertTrue(stock.getAsInt() == 0 && sink.getItem(0).getCount() == 1, "Circulation duplicated items");
            test.runAfterDelay(2, () -> {
                test.assertTrue(Traffic.read(network, true) == 3 && Traffic.read(network, false) == 3, "Gross face counts");
                test.setBlock(in, Blocks.AIR);
                test.setBlock(out, Blocks.AIR);
                test.runAfterDelay(4, () -> {
                    test.assertTrue(Traffic.read(network, true) == 0 && Traffic.read(network, false) == 0,
                            "Removed endpoint retained transfer history");
                    source.clearContent();
                    sink.clearContent();
                    test.setBlock(in.above(), Blocks.AIR);
                    test.setBlock(out.above(), Blocks.AIR);
                    System.out.println("Questweft RS physical barrel full partial retry circulation removal passed");
                    finish.run();
                });
            });
        });
    }
}
