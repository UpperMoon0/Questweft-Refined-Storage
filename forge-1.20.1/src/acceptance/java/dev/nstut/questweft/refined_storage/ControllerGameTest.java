package dev.nstut.questweft.refined_storage;

import com.refinedmods.refinedstorage.RSItems;
import com.refinedmods.refinedstorage.api.util.Action;
import com.refinedmods.refinedstorage.blockentity.CrafterBlockEntity;
import com.refinedmods.refinedstorage.item.PatternItem;
import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import dev.nstut.questweft.api.EditorRules;
import dev.nstut.questweft.api.Metrics;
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
                1250, 0, true, ControllerGameTest::monitorController));
    }

    // Test-only equivalent of a player linking the autocrafter without a connected client.
    private static boolean bind(MinecraftServer server, UUID team, BlockEntity machine) {
        return link(server, team, machine, "bind");
    }

    private static boolean link(MinecraftServer server, UUID team, BlockEntity machine, String method) {
        try {
            var bindings = Class.forName("dev.nstut.questweft.Bindings");
            var of = bindings.getDeclaredMethod("of", MinecraftServer.class);
            var bind = bindings.getDeclaredMethod(method, UUID.class, BlockEntity.class);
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
        var fluidBlock = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("refinedstorage:64k_fluid_storage_block")).orElseThrow();
        test.setBlock(pos.below(), fluidBlock);
        fluidBlock.setPlacedBy(level, test.absolutePos(pos.below()), fluidBlock.defaultBlockState(), null, new ItemStack(fluidBlock));
        var storage = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("refinedstorage:1k_storage_block")).orElseThrow();
        test.setBlock(pos.west(), storage);
        storage.setPlacedBy(level, test.absolutePos(pos.west()), storage.defaultBlockState(), null, new ItemStack(storage));
        test.setBlock(pos, BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("refinedstorage:creative_controller")).orElseThrow());
        test.setBlock(pos.east(), BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("refinedstorage:crafter")).orElseThrow()
                .defaultBlockState().setValue(com.refinedmods.refinedstorage.block.BlockDirection.ANY.getProperty(), net.minecraft.core.Direction.UP));
        test.setBlock(pos.east().above(), Blocks.BARREL);
        var receiver = (net.minecraft.world.Container) level.getBlockEntity(test.absolutePos(pos.east().above()));
        var machine = (CrafterBlockEntity)level.getBlockEntity(test.absolutePos(pos.east()));
        test.assertTrue(machine != null, "Missing crafter");
        var node = machine.getNode();
        node.getPatternInventory().setStackInSlot(0, pattern(Items.IRON_BLOCK));
        node.getPatternInventory().setStackInSlot(1, pattern(Items.IRON_INGOT));
        var water = new net.minecraftforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000);
        var external = pattern(Items.GOLD_INGOT);
        PatternItem.setProcessing(external, true);
        PatternItem.setOutputSlot(external, 0, new ItemStack(Items.EMERALD));
        node.getPatternInventory().setStackInSlot(2, external);
        var fluid = pattern(Items.DIAMOND);
        PatternItem.setProcessing(fluid, true);
        PatternItem.setFluidOutputSlot(fluid, 0, water.copy());
        node.getPatternInventory().setStackInSlot(3, fluid);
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
        var units = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_refined_storage:internal_units")).createTask(62007, quest);
        var config = new net.minecraft.nbt.CompoundTag();
        config.putLong("count", 20);
        config.putString("output", "minecraft:iron_nugget");
        job.readData(config);
        job.onCreated();
        config.putString("recipe", PatternKey.of(node.getPatternInventory().getStackInSlot(1)).toString());
        work.readData(config);
        work.onCreated();
        config.putLong("count", 200);
        units.readData(config);
        units.onCreated();
        config.remove("recipe");
        config.putString("output", "minecraft:iron_ingot");
        intermediate.readData(config);
        intermediate.onCreated();

        var processing = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_refined_storage:processing_order")).createTask(62008, quest);
        var fluidOrder = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_refined_storage:fluid_order")).createTask(62009, quest);
        var wrong = type.createTask(62010, quest);
        config.putString("output", "minecraft:emerald");
        wrong.readData(config);
        wrong.onCreated();
        config.putString("recipe", PatternKey.of(external).toString());
        processing.readData(config);
        processing.onCreated();
        config.putLong("count", 3000);
        config.putString("output", "minecraft:water");
        config.putString("recipe", PatternKey.of(fluid).toString());
        fluidOrder.readData(config);
        fluidOrder.onCreated();
        var fluidJobs = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_refined_storage:fluid_jobs")).createTask(62014, quest);
        fluidJobs.readData(config);
        fluidJobs.onCreated();
        var gateQuest = new Quest(62015, chapter);
        gateQuest.onCreated();
        var followQuest = new Quest(62016, chapter);
        followQuest.onCreated();
        followQuest.addDependency(gateQuest);
        var gate = work.getType().createTask(62017, gateQuest);
        var follow = units.getType().createTask(62018, followQuest);
        var terms = new net.minecraft.nbt.CompoundTag();
        terms.putString("output", "minecraft:iron_nugget");
        terms.putLong("count", 1);
        gate.readData(terms);
        gate.onCreated();
        terms.putLong("count", 200);
        follow.readData(terms);
        follow.onCreated();
        file.refreshIDMap();
        test.runAfterDelay(60, () -> {
            var network = node.getNetwork();
            test.assertTrue(node.isActive() && network != null, "Offline crafter");
            test.assertTrue(node.getPatterns().size() == 4, "Missing patterns");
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
                boolean drained;
                int storedBeforeBlock;

                void checkBuffer() {
                    if (team.getProgress(work) < 9) {
                        test.runAfterDelay(1, this::checkBuffer);
                        return;
                    }
                    test.runAfterDelay(20, () -> {
                        test.assertTrue(manager.getTask(request.getId()) != null && team.getProgress(job) == 0,
                                "Order finished with blocked output");
                        test.assertTrue(network.extractItem(nuggets, 81, Action.SIMULATE).getCount() == storedBeforeBlock
                                && storedBeforeBlock < 81, "Storage gained items while blocked");
                        test.assertTrue(network.extractItem(new ItemStack(Items.DIRT), 1000, Action.PERFORM).getCount() >= 81,
                                "Failed to unblock storage");
                        drained = true;
                        System.out.println("Questweft RS blocked final output for 20 ticks after operation nine, then freed storage");
                    });
                }

                void poll() {
                    if (!saved && team.getProgress(work) > 0) {
                        test.assertTrue(team.getProgress(work) < 9 && team.getProgress(job) == 0, "No partial stage");
                        test.assertTrue(team.getProgress(gate) == 1 && team.getProgress(follow) == 0 && team.getProgress(units) == 9,
                                "A single commit unlocked and credited its own output");
                        manager.readFromNbt(manager.writeToNbt(new net.minecraft.nbt.CompoundTag()));
                        saved = true;
                    } else if (saved && manager.getTask(request.getId()) != request) {
                        test.assertTrue(manager.getTask(request.getId()) != null, "Snapshot disappeared");
                        restored = true;
                        System.out.println("Questweft RS active task UUID restored");
                        var dirt = new ItemStack(Items.DIRT);
                        storedBeforeBlock = network.extractItem(nuggets, 81, Action.SIMULATE).getCount();
                        network.insertItem(dirt, 2000, Action.PERFORM);
                        System.out.println("Questweft RS stored before blocking " + storedBeforeBlock);
                        test.assertTrue(!network.insertItem(dirt, 1, Action.SIMULATE).isEmpty(), "Storage still available");
                        checkBuffer();
                        return;
                    }
                    test.runAfterDelay(1, this::poll);
                }
            }
            var reload = new ReloadOrder();
            test.runAfterDelay(1, reload::poll);
            test.runAfterDelay(330, () -> {
                test.assertTrue(reload.restored && reload.drained, "No active task reload or buffer recovery");
                test.assertTrue(manager.getTasks().isEmpty(), "Unfinished request");
                test.assertTrue(network.extractItem(nuggets, 81, Action.SIMULATE).getCount() == 81, "Missing output");
                test.assertTrue(team.getProgress(job) == 1, "Expected one completed root job");
                test.assertTrue(team.getProgress(intermediate) == 0, "Intermediate pattern counted as order");
                test.assertTrue(team.getProgress(work) == 9, "Expected nine final operations");
                test.assertTrue(other.getProgress(job) == 0 && other.getProgress(work) == 0, "Wrong team credited");
                test.assertTrue(team.getProgress(units) == 81 && other.getProgress(units) == 0, "Wrong quantity credit");
                test.assertTrue(team.getProgress(follow) == 72, "Expected output from the next eight commits");
                System.out.println("Questweft RS craft gate dependent units 0 then 72, open units 9 then 81");
                follow.deleteSelf();
                gate.deleteSelf();
                followQuest.deleteSelf();
                gateQuest.deleteSelf();
                System.out.println("Questweft RS NBT restore 9 operations 81 units one job other team zero");
                test.assertTrue(network.extractItem(nuggets, 81, Action.PERFORM).getCount() == 81, "First output missing");
                test.assertTrue(network.insertItem(new ItemStack(Items.IRON_BLOCK), 1, Action.PERFORM).isEmpty(), "Second iron");
                var partial = manager.request(machine, nuggets, 81);
                test.assertTrue(partial != null, "Partial job missing");
                class Orders {
                    final ItemStack emerald = new ItemStack(Items.EMERALD);
                    long workDone;

                    void poll() {
                        workDone = team.getProgress(work);
                        if (workDone == 9) { test.runAfterDelay(1, this::poll); return; }
                        manager.cancel(partial.getId());
                        test.runAfterDelay(15, this::externalRequest);
                    }

                    void externalRequest() {
                        test.assertTrue(workDone > 9 && workDone < 18 && team.getProgress(job) == 1
                                && team.getProgress(work) == workDone && team.getProgress(units) == workDone * 9,
                                "Cancellation rolled back or completed");
                        System.out.println("Questweft RS partial cancel retained " + (workDone - 9) + " operations and zero additional orders");
                        network.insertItem(new ItemStack(Items.GOLD_INGOT), 1, Action.PERFORM);
                        test.assertTrue(manager.request(machine, emerald, 1) != null, "No processing request");
                        test.runAfterDelay(60, this::supplyItem);
                    }

                    void supplyItem() {
                        test.assertTrue(receiver.getItem(0).is(Items.GOLD_INGOT) && team.getProgress(processing) == 0,
                                "Missing dispatch or premature credit");
                        network.insertItemTracked(emerald, 1);
                        test.runAfterDelay(25, this::fluidRequest);
                    }

                    void fluidRequest() {
                        test.assertTrue(team.getProgress(processing) == 1 && team.getProgress(wrong) == 0,
                                "External order not distinct");
                        network.insertItemTracked(emerald, 1);
                        network.insertItem(new ItemStack(Items.DIAMOND), 1, Action.PERFORM);
                        test.assertTrue(manager.request(machine, water, 1000) != null, "Fluid request");
                        test.runAfterDelay(60, this::supplyFluid);
                    }

                    void supplyFluid() {
                        test.assertTrue(receiver.getItem(1).is(Items.DIAMOND), "No fluid input dispatch");
                        network.insertFluidTracked(water.copy(), 400);
                        test.runAfterDelay(5, () -> {
                            test.assertTrue(team.getProgress(fluidOrder) == 0 && team.getProgress(fluidJobs) == 0, "Partial fluid completion");
                            manager.readFromNbt(manager.writeToNbt(new net.minecraft.nbt.CompoundTag()));
                            test.runAfterDelay(10, () -> {
                                test.assertTrue(team.getProgress(fluidOrder) == 0, "Reload completed a partial order");
                                network.insertFluidTracked(water.copy(), 600);
                                test.runAfterDelay(35, this::finish);
                            });
                        });
                    }

                    void finish() {
                        test.assertTrue(team.getProgress(fluidOrder) == 1000 && team.getProgress(fluidJobs) == 1
                                && other.getProgress(fluidJobs) == 0 && team.getProgress(processing) == 1
                                && team.getProgress(wrong) == 0 && other.getProgress(fluidOrder) == 0
                                && other.getProgress(processing) == 0, "Wrong processing credit");
                        network.extractFluid(water, 1000, Action.PERFORM);
                        System.out.println("Questweft RS manual external fulfillment one item and 400+reload+600 mB patterns "
                                + PatternKey.of(external) + " " + PatternKey.of(fluid));
                        if (java.nio.file.Files.exists(java.nio.file.Path.of("config/ftbquests/quests/chapters/weft_foundry.snbt"))) {
                            long base = 0x5A20030000000000L;
                            test.assertTrue(file.getChapter(base) != null && file.getChapter(base).getQuests().size() == 3,
                                    "Failed chapter import");
                            test.assertTrue(team.isCompleted(file.getTask(base + 0x21))
                                    && team.isCompleted(file.getTask(base + 0x22))
                                    && team.isCompleted(file.getTask(base + 0x23))
                                    && !other.isCompleted(file.getTask(base + 0x23)), "Example stages or team isolation");
                            System.out.println("Questweft weft_foundry imported and completed three tasks on live hardware");
                        }
                        System.out.println("Questweft RS one finished fluid job 1000 mB no early or other team credit");
                        // Interrupt a fresh order after its input has left the still-linked crafter.
                        receiver.clearContent();
                        network.extractItem(emerald, 64, Action.PERFORM);
                        network.insertItem(new ItemStack(Items.GOLD_INGOT), 1, Action.PERFORM);
                        var interrupted = manager.request(machine, emerald, 1);
                        test.assertTrue(interrupted != null, "Replacement request");
                        test.runAfterDelay(60, () -> {
                            test.assertTrue(receiver.getItem(0).is(Items.GOLD_INGOT), "No input before replacement");
                            var state = machine.getBlockState();
                            test.setBlock(pos.east(), Blocks.AIR);
                            test.setBlock(pos.east(), state);
                            network.getNodeGraph().invalidate(Action.PERFORM, level, network.getPosition());
                            test.runAfterDelay(30, () -> {
                                var replacement = (CrafterBlockEntity)level.getBlockEntity(test.absolutePos(pos.east()));
                                test.assertTrue(replacement != machine && replacement.getNode() != node, "Same crafter");
                                network.insertItemTracked(emerald, 1);
                                test.runAfterDelay(35, () -> {
                                    test.assertTrue(team.getProgress(processing) == 1 && team.getProgress(wrong) == 0,
                                            "Replacement inherited the interrupted order");
                                    if (manager.getTask(interrupted.getId()) != null) manager.cancel(interrupted.getId());
                                    System.out.println("Questweft RS replacement after external dispatch did not inherit order credit");
                                    cleanup();
                                });
                            });
                        });
                    }

                    void cleanup() {
                        wrong.deleteSelf();
                        processing.deleteSelf();
                        fluidJobs.deleteSelf();
                        fluidOrder.deleteSelf();
                        units.deleteSelf();
                        job.deleteSelf();
                        intermediate.deleteSelf();
                        work.deleteSelf();
                        quest.deleteSelf();
                        chapter.deleteSelf();
                        bind(level.getServer(), team.getTeamId(), null);
                        verifyFaces(test, pos, network, () -> verifyDrives(test, pos, network));
                    }
                }
                new Orders().poll();
            });
        });
    }

    private static void verifyDiskFilters(GameTestHelper test, dev.ftb.mods.ftbquests.quest.Quest quest,
            dev.ftb.mods.ftbquests.quest.TeamData team, net.minecraft.server.level.ServerPlayer player,
            net.minecraft.world.level.block.entity.BlockEntity target) {
        long next = 62400;
        for (String event : List.of("completed_job", "processing_order", "fluid_jobs", "fluid_order", "internal_craft", "internal_units")) {
            var key = ResourceLocation.parse("questweft_refined_storage:" + event);
            boolean internal = event.startsWith("internal_");
            var settings = new net.minecraft.nbt.CompoundTag();
            settings.putString("recipe", "questweft:pattern/example");
            settings.putString("input", "minecraft:stick");
            settings.putString("output", "minecraft:water");
            var task = TaskTypes.TYPES.get(key).createTask(next++, quest);
            task.readData(settings);
            var saved = new net.minecraft.nbt.CompoundTag();
            task.writeData(saved);
            test.assertTrue(EditorRules.inputSupported(key) == internal && EditorRules.recipeSupported(key)
                    && saved.getString("input").equals(internal ? "minecraft:stick" : "")
                    && saved.getString("recipe").equals("questweft:pattern/example")
                    && saved.getString("output").equals("minecraft:water"), "Unsupported selector on " + event);
        }
        var file = ServerQuestFile.INSTANCE;
        for (var metric : List.of("disks", "disk_capacity", "disk_used", "disk_percent",
                "network_disks", "network_disk_capacity", "network_disk_used", "network_disk_percent")) {
            var type = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_refined_storage:" + metric));
            var rule = EditorRules.forMetric(ResourceLocation.parse("questweft_refined_storage:" + metric));
            String base = "refinedstorage:1k_storage_disk";
            test.assertTrue(rule.problem("").isEmpty() == false
                    && rule.problem(base + "{Factory:1b}").isEmpty()
                    && rule.problem(base + "{Label:'@[[['}").isEmpty()
                    && !rule.problem(base + "{Factory:1b}junk").isEmpty()
                    && !rule.problem(base + "{A:".repeat(17) + "0" + "}".repeat(17)).isEmpty()
                    && !rule.problem("minecraft:iron_ingot").isEmpty(), "Editor medium rules " + metric);
            for (String comparison : List.of("EXACT", "MAXIMUM")) {
                var task = type.createTask(next++, quest);
                var settings = new net.minecraft.nbt.CompoundTag();
                settings.putLong("threshold", 0);
                settings.putString("comparison", comparison);
                settings.putString("filter", "minecraft:iron_ingot");
                task.readData(settings);
                task.onCreated();
                file.refreshIDMap();
                var probe = probe(task);
                for (String bad : List.of("minecraft:iron_ingot", "minecraft:iron_ingot{Factory:1b}",
                        "minecraft:air", "missing:unknown", "Bad ID", "refinedstorage:1k_storage_disk{")) {
                    // Repeat in the same tick to include the shared network cache.
                    for (int i = 0; i < 2; i++) {
                        var value = Metrics.inspect(() -> probe.read(target, bad));
                        test.assertTrue(value.value() == -1 && value.reason() == Metrics.Failure.FILTER,
                                metric + " accepted invalid filter " + bad + " " + value);
                    }
                }
                task.submitTask(team, player, ItemStack.EMPTY);
                test.assertTrue(!team.isCompleted(task), metric + " invalid " + comparison + " zero passed");
                task.deleteSelf();
                var valid = type.createTask(next++, quest);
                settings.putString("filter", "refinedstorage:4k_storage_disk");
                valid.readData(settings);
                valid.onCreated();
                file.refreshIDMap();
                valid.submitTask(team, player, ItemStack.EMPTY);
                test.assertTrue(team.isCompleted(valid) == !metric.endsWith("percent"),
                        metric + " valid absent medium " + comparison + " zero");
                valid.deleteSelf();
            }
        }
        file.refreshIDMap();
        System.out.println("Questweft RS order selector normalization and bounded SNBT editor checks passed");
        System.out.println("Questweft RS eight disk metrics invalid FILTER twice, EXACT and MAXIMUM zero rejected, valid absent counts zero");
    }

    private static Metrics.Probe probe(dev.ftb.mods.ftbquests.quest.task.Task task) {
        try {
            var field = task.getClass().getDeclaredField("probe");
            field.setAccessible(true);
            return (Metrics.Probe)field.get(task);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    private static void verifyDrives(GameTestHelper test, BlockPos pos, com.refinedmods.refinedstorage.api.network.INetwork network) {
        var level = test.getLevel();
        var controller = level.getBlockEntity(test.absolutePos(pos));
        var block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("refinedstorage:disk_drive")).orElseThrow();
        var id = "refinedstorage:1k_storage_disk";
        var choices = EditorRules.choicesFor(ResourceLocation.parse("questweft_refined_storage:network_disks"));
        test.assertTrue(choices.contains(id) && !choices.contains("minecraft:iron_ingot"), "Disk choices");
        var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElseThrow();
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        for (var position : List.of(pos.above(), pos.above(2))) {
            test.setBlock(position, block);
            var entity = (com.refinedmods.refinedstorage.blockentity.DiskDriveBlockEntity)level.getBlockEntity(test.absolutePos(position));
            var disk = new ItemStack(item);
            item.inventoryTick(disk, level, player, 0, false);
            disk.getOrCreateTag().putBoolean("Factory", position.equals(pos.above()));
            test.assertTrue(entity.getNode().getDisks().insertItem(0, disk, false).isEmpty(), "Disk rejected");
        }
        Runnable scan = () -> network.getNodeGraph().invalidate(Action.PERFORM, network.getLevel(), network.getPosition());
        var file = ServerQuestFile.INSTANCE;
        var chapter = new Chapter(62011, file, file.getDefaultChapterGroup());
        chapter.onCreated();
        var quest = new Quest(62012, chapter);
        quest.onCreated();
        var uptime = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_refined_storage:online")).createTask(62013, quest);
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.putLong("threshold", 1);
        tag.putInt("duration", 200);
        uptime.readData(tag);
        uptime.onCreated();
        file.refreshIDMap();
        var team = file.getOrCreateTeamData(UUID.randomUUID());
        var link = level.getBlockEntity(test.absolutePos(pos.above(2)));
        test.assertTrue(bind(level.getServer(), team.getTeamId(), link), "Drive binding");
        scan.run();
        class Probe implements Runnable {
            boolean done;

            @Override public void run() {
                if (done) return;
                uptime.submitTask(team, player, ItemStack.EMPTY);
                // GameTest removes the just-run Runnable from its schedule after the call.
                test.runAfterDelay(1, this::run);
            }
        }
        var probe = new Probe();
        probe.run();
        test.runAfterDelay(30, () -> {
            verifyDiskFilters(test, quest, team, player, link);
            System.out.println("Questweft RS connected uptime " + team.getProgress(uptime));
            test.assertTrue(team.getProgress(uptime) > 0, "Drive did not start uptime");
            test.assertTrue(QuestweftRefinedStorage.networkDisks(controller, id, "disks") == 2
                    && QuestweftRefinedStorage.networkDisks(controller, id + "{Factory:1b}", "disks") == 1
                    && QuestweftRefinedStorage.networkDisks(controller, id + "{", "disks") == -1
                    && QuestweftRefinedStorage.networkDisks(controller, id, "disk_capacity") == 2000, "Aggregate and tagged disks");
            test.setBlock(pos.above(), Blocks.AIR);
            scan.run();
            test.runAfterDelay(30, () -> {
                System.out.println("Questweft RS split uptime " + team.getProgress(uptime)
                        + " disks " + QuestweftRefinedStorage.networkDisks(controller, id, "disks"));
                test.assertTrue(team.getProgress(uptime) == 0, "Drive uptime continued during split");
                test.assertTrue(QuestweftRefinedStorage.networkDisks(controller, id, "disks") == 0, "Split retained disks");
                test.setBlock(pos.above(), block);
                scan.run();
                test.runAfterDelay(30, () -> {
                    test.assertTrue(QuestweftRefinedStorage.networkDisks(controller, id, "disks") == 1, "Rejoin lost drive");
                    System.out.println("Questweft RS reconnected uptime " + team.getProgress(uptime));
                    test.assertTrue(team.getProgress(uptime) > 0 && team.getProgress(uptime) <= 30, "Drive uptime failed to restart");
                    var bridge = (com.refinedmods.refinedstorage.blockentity.DiskDriveBlockEntity)
                            level.getBlockEntity(test.absolutePos(pos.above()));
                    var original = (com.refinedmods.refinedstorage.blockentity.DiskDriveBlockEntity)link;
                    var alias = original.getNode().getDisks().getStackInSlot(0).copy();
                    test.assertTrue(!alias.isEmpty() && bridge.getNode().getDisks().insertItem(0, alias, false).isEmpty(),
                            "Could not install a second reference to the disk");
                    test.assertTrue(QuestweftRefinedStorage.networkDisks(controller, id, "disks") == 1
                            && QuestweftRefinedStorage.networkDisks(controller, id, "disk_capacity") == 1000,
                            "One backing disk counted twice");
                    System.out.println("Questweft RS two drives one disk UUID measured 1000 capacity");
                    // The second drive presents both an alias and a second, unrelated disk.
                    var seen = new java.util.HashSet<Object>();
                    test.assertTrue(QuestweftRefinedStorage.disks(original, id, "disks", seen) == 1
                            && QuestweftRefinedStorage.disks(bridge, id, "disks", seen) == -2,
                            "A duplicate drive must not contribute a false zero");
                    var second = new ItemStack(item);
                    item.inventoryTick(second, level, player, 0, false);
                    second.getOrCreateTag().putBoolean("Factory", true);
                    var slots = bridge.getNode().getDisks();
                    test.assertTrue(slots.insertItem(1, second, false).isEmpty(), "Second backing rejected");
                    original.getNode().getItemDisks()[0].insert(new ItemStack(Items.DIAMOND), 200, Action.PERFORM);
                    bridge.getNode().getItemDisks()[1].insert(new ItemStack(Items.GOLD_INGOT), 100, Action.PERFORM);
                    test.assertTrue(QuestweftRefinedStorage.disks(bridge, id + "{Factory:1b}", "disk_used",
                            new java.util.HashSet<>()) == 100, "Tagged local disk filter");
                    seen.clear();
                    test.assertTrue(QuestweftRefinedStorage.disks(original, id, "disk_used", seen) == 200
                            && QuestweftRefinedStorage.disks(bridge, id, "disk_used", seen) == 100
                            && QuestweftRefinedStorage.networkDisks(controller, id, "disk_used") == 300, "Partial alias overcount");
                    test.assertTrue(link(level.getServer(), team.getTeamId(), bridge, "add"), "Second linked drive");
                    var rival = file.getOrCreateTeamData(UUID.randomUUID());
                    long nextId = 62700;
                    for (String metric : List.of("disk_used", "network_disk_used")) {
                        var distinct = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_refined_storage:" + metric))
                                .createTask(nextId++, quest);
                        var settings = new net.minecraft.nbt.CompoundTag();
                        settings.putString("filter", id);
                        settings.putString("scope", "LINKED");
                        settings.putString("aggregation", "SUM");
                        settings.putLong("threshold", 1000);
                        distinct.readData(settings);
                        distinct.onCreated();
                        file.refreshIDMap();
                        distinct.submitTask(team, player, ItemStack.EMPTY);
                        distinct.submitTask(rival, player, ItemStack.EMPTY);
                        test.assertTrue(team.getProgress(distinct) == 300 && rival.getProgress(distinct) == 0,
                                metric + " linked aggregate " + team.getProgress(distinct));
                        distinct.deleteSelf();
                    }
                    var detached = slots.extractItem(1, 1, false);
                    test.assertTrue(!detached.isEmpty()
                            && QuestweftRefinedStorage.networkDisks(controller, id, "disk_used") == 200,
                            "Removed disk retained");
                    test.assertTrue(slots.insertItem(1, detached, false).isEmpty()
                            && QuestweftRefinedStorage.networkDisks(controller, id, "disk_used") == 300,
                            "Reinserted disk lost contents");
                    System.out.println("Questweft RS linked 200 + alias + 100 = 300 local and network, rival zero, eject/reinsert 200/300");
                    probe.done = true;
                    var empty = new ItemStack(item);
                    item.inventoryTick(empty, level, player, 0, false);
                    test.assertTrue(!slots.extractItem(1, 1, false).isEmpty() && slots.insertItem(1, empty, false).isEmpty(),
                            "Empty disk replacement failed");
                    original.getNode().getItemDisks()[0].insert(new ItemStack(Items.DIAMOND), 800, Action.PERFORM);
                    test.assertTrue(QuestweftRefinedStorage.disks(original, id, "disk_percent", new java.util.HashSet<>()) == 100
                            && QuestweftRefinedStorage.disks(bridge, id, "disk_percent", new java.util.HashSet<>()) == 50,
                            "Expected full X and copied X plus empty Y");
                    for (boolean reverse : List.of(false, true)) {
                        test.assertTrue(bind(level.getServer(), team.getTeamId(), reverse ? bridge : original)
                                && link(level.getServer(), team.getTeamId(), reverse ? original : bridge, "add"),
                                "Bind percentage order " + reverse);
                        for (String metric : List.of("disk_percent", "network_disk_percent")) {
                            var percent = TaskTypes.TYPES.get(ResourceLocation.parse("questweft_refined_storage:" + metric))
                                    .createTask(nextId++, quest);
                            var terms = new net.minecraft.nbt.CompoundTag();
                            terms.putString("filter", id);
                            terms.putString("scope", "LINKED");
                            terms.putString("aggregation", "SUM");
                            terms.putLong("threshold", 100);
                            percent.readData(terms);
                            percent.onCreated();
                            file.refreshIDMap();
                            percent.submitTask(team, player, ItemStack.EMPTY);
                            percent.submitTask(rival, player, ItemStack.EMPTY);
                            test.assertTrue(team.getProgress(percent) == 50 && rival.getProgress(percent) == 0,
                                    metric + " reversed " + reverse + " reported " + team.getProgress(percent));
                            percent.deleteSelf();
                        }
                    }
                    System.out.println("Questweft RS full X + alias X and empty Y linked SUM 50% both orders local and network, rival zero");
                    uptime.deleteSelf();
                    quest.deleteSelf();
                    chapter.deleteSelf();
                    bind(level.getServer(), team.getTeamId(), null);
                    System.out.println("Questweft RS linked uptime reset on split and restarted after reconnect");
                    System.out.println("Questweft RS network disks 2 tagged 1 split 0 replaced bridge rejoined 1");
                    for (var p : List.of(pos.above(2), pos.above(), pos.east().above(), pos.west(), pos.east(), pos.below(), pos))
                        test.setBlock(p, Blocks.AIR);
                    test.assertTrue(Traffic.energy(network) == 0, "Creative controller credited energy");
                    verifyEnergy(test, pos.south(4));
                });
            });
        });
    }

    private static void verifyEnergy(GameTestHelper test, BlockPos pos) {
        var level = test.getLevel();
        var barrel = pos.north().west();
        test.setBlock(barrel, Blocks.BARREL);
        var face = com.refinedmods.refinedstorage.block.BlockDirection.ANY.getProperty();
        var proxy = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("refinedstorage:external_storage")).orElseThrow();
        test.setBlock(pos.north(), proxy.defaultBlockState().setValue(face, net.minecraft.core.Direction.WEST));
        test.setBlock(pos.west(), proxy.defaultBlockState().setValue(face, net.minecraft.core.Direction.NORTH));
        test.setBlock(pos, BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("refinedstorage:controller")).orElseThrow());
        test.runAfterDelay(15, () -> {
            var n = com.refinedmods.refinedstorage.apiimpl.API.instance().getNetworkManager(level).getNetwork(test.absolutePos(pos));
            test.assertTrue(n != null, "Unregistered standard controller");
            for (int i = 0; i < 32; i++) n.getEnergyStorage().receiveEnergy(32000, false);
            n.getNodeGraph().invalidate(Action.PERFORM, level, test.absolutePos(pos));
            test.runAfterDelay(60, () -> {
                long active = n.getNodeGraph().all().stream().map(e -> e.getNode())
                        .filter(node -> node.isActive() && node instanceof com.refinedmods.refinedstorage.apiimpl.network.node.ExternalStorageNetworkNode)
                        .count();
                test.assertTrue(active == 2 && QuestweftRefinedStorage.externalTargets(n) == 1, "External target counted twice");
                int before = n.getEnergyStorage().getEnergyStored();
                test.runAfterDelay(20, () -> {
                    long spent = before - n.getEnergyStorage().getEnergyStored();
                    test.assertTrue(spent > 0 && Traffic.energy(n) == spent, "Consumption differs from balance change");
                    test.setBlock(barrel, Blocks.AIR);
                    test.assertTrue(QuestweftRefinedStorage.externalTargets(n) == 0, "External target survived removal");
                    System.out.println("Questweft RS controller debit " + spent + " FE in 20 ticks, two proxies one barrel then zero");
                    test.setBlock(barrel, Blocks.BEACON);
                    test.setBlock(pos.east(2), Blocks.BEACON);
                    test.setBlock(pos.east(), proxy.defaultBlockState().setValue(face, net.minecraft.core.Direction.EAST));
                    test.setBlock(pos.above(), BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("refinedstorage:wireless_transmitter")).orElseThrow());
                    n.getNodeGraph().invalidate(Action.PERFORM, level, test.absolutePos(pos));
                    test.runAfterDelay(55, () -> {
                        long mounts = n.getNodeGraph().all().stream().map(e -> e.getNode())
                                .filter(entry -> entry.isActive() && entry instanceof com.refinedmods.refinedstorage.apiimpl.network.node.ExternalStorageNetworkNode node
                                        && !node.getItemStorages().isEmpty()).count();
                        test.assertTrue(mounts == 3 && QuestweftRefinedStorage.externalTargets(n) == 1,
                                "Shared mounting " + mounts + " / " + QuestweftRefinedStorage.externalTargets(n));
                        test.setBlock(barrel, Blocks.AIR);
                        test.assertTrue(QuestweftRefinedStorage.externalTargets(n) == 1, "Second mount lost");
                        test.setBlock(pos.east(2), Blocks.AIR);
                        test.assertTrue(QuestweftRefinedStorage.externalTargets(n) == 0, "Stale mount");
                        System.out.println("Questweft RS three mounted nodes two proxies one shared backing, removed 1/0");
                        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
                        var location = test.absolutePos(pos);
                        player.setPos(location.getX(), location.getY() + 1, location.getZ());
                        var grid = new ItemStack(BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("refinedstorage:creative_wireless_grid")).orElseThrow());
                        player.getInventory().selected = 0;
                        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, grid);
                        grid.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                                new net.minecraft.world.phys.BlockHitResult(location.getCenter(), net.minecraft.core.Direction.UP, location, false)));
                        List<net.minecraft.server.level.ServerPlayer> players = List.of(player);
                        test.assertTrue(QuestweftRefinedStorage.wireless(n, players) == 0, "Bound item was counted");
                        grid.use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND);
                        test.assertTrue(QuestweftRefinedStorage.wireless(n, players) == 1, "Wireless grid open");
                        player.closeContainer();
                        test.assertTrue(QuestweftRefinedStorage.wireless(n, players) == 0, "Wireless grid close");
                        System.out.println("Questweft RS wireless grid bound/open/closed 0/1/0");
                        test.succeed();
                        com.mojang.logging.LogUtils.getLogger().info("Questweft Refined Storage controller acceptance passed");
                    });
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
            importer.setType(com.refinedmods.refinedstorage.blockentity.config.IType.FLUIDS);
            exporter.setType(com.refinedmods.refinedstorage.blockentity.config.IType.FLUIDS);
            var from = TestTanks.of(source);
            var to = TestTanks.of(sink);
            var water = new net.minecraftforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000);
            exporter.getFluidFilters().setFluid(0, water.copy());
            from.setFluid(water.copy());
            to.setFluid(water.copy());
            for (int i = 0; i < 8; i++) receive.run();
            send.run();
            test.assertTrue(from.isEmpty() && network.extractFluid(water, 1000, Action.SIMULATE).getAmount() == 1000,
                    "Missing fluid intake or full endpoint lost fluid");
            to.getFluid().setAmount(750);
            send.run();
            send.run();
            test.assertTrue(to.getFluidAmount() == 1000 && network.extractFluid(water, 1000, Action.SIMULATE).getAmount() == 750,
                    "Partial fluid acceptance");
            to.setFluid(net.minecraftforge.fluids.FluidStack.EMPTY);
            for (int i = 0; i < 8; i++) send.run();
            test.assertTrue(to.getFluidAmount() == 750, "Fluid retry");
            test.runAfterDelay(2, () -> {
                test.assertTrue(Traffic.read(network, true, true) == 1000 && Traffic.read(network, false, true) == 1000,
                        "Fluid counts wrong");
                System.out.println("Questweft RS fluid barrel full partial retry 1000 mB each direction and 3 items each");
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
