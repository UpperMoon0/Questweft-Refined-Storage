package dev.nstut.questweft.refined_storage;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.entity.BlockEntity;
import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import com.refinedmods.refinedstorage.api.network.impl.node.importer.*;
import com.refinedmods.refinedstorage.api.network.impl.node.exporter.*;
import com.refinedmods.refinedstorage.api.network.node.NetworkNodeActor;
import com.refinedmods.refinedstorage.api.network.node.NetworkNodeType;
import com.refinedmods.refinedstorage.api.network.node.container.NetworkNodeContainer;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.storage.*;
import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.resource.filter.Filter;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import net.minecraft.world.item.Items;
import com.refinedmods.refinedstorage.api.autocrafting.*;
import com.refinedmods.refinedstorage.api.autocrafting.task.*;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.network.impl.node.patternprovider.PatternProviderNetworkNode;
import com.refinedmods.refinedstorage.common.autocrafting.autocrafter.AutocrafterBlockEntity;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.*;
import dev.nstut.questweft.api.Metrics;
import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Blocks;
import com.refinedmods.refinedstorage.api.network.Network;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;

@EventBusSubscriber(modid = "questweft_refined_storage")
public class ControllerGameTest {
    private static final Identifier NAME = Identifier.parse("questweft_refined_storage:controller");

    @SubscribeEvent
    public static void functions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, NAME, () -> ControllerGameTest::monitorController);
    }

    @SubscribeEvent
    public static void tests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(NAME);
        event.registerTest(NAME, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, NAME),
                new TestData<>(environment, Identifier.parse("minecraft:empty"), 890, 0, true)));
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

    public static void monitorController(GameTestHelper test) {
        try {
            Class.forName("com.refinedmods.refinedstorage.api.autocrafting.task.InternalTaskPattern");
        } catch (ClassNotFoundException missing) {
            throw new AssertionError(missing);
        }
        var controller = BuiltInRegistries.BLOCK.getValue(Identifier.parse("refinedstorage:creative_controller"));
        test.setBlock(BlockPos.ZERO, controller);
        var crafterPos = BlockPos.ZERO.above();
        test.setBlock(crafterPos, BuiltInRegistries.BLOCK.getValue(Identifier.parse("refinedstorage:autocrafter")));
        var level = test.getLevel();
        var entity = level.getBlockEntity(test.absolutePos(BlockPos.ZERO));
        test.assertTrue(entity != null, "No creative controller");
        var metric = Identifier.parse("questweft_refined_storage:online");
        test.runAfterDelay(15, () -> {
            test.assertTrue(Metrics.identity(metric, entity) instanceof Network, "Controller failed to form a network");
            Network network = (Network)Metrics.identity(metric, entity);
            verifyWireless(test, network);
            NetworkNodeType nodeType = new NetworkNodeType() {};
            var importer = new ImporterNetworkNode(nodeType, 0);
            var exporter = new ExporterNetworkNode(nodeType, 0);
            NetworkNodeContainer input = () -> importer;
            NetworkNodeContainer output = () -> exporter;
            network.addContainer(input);
            network.addContainer(output);
            importer.setNetwork(network);
            exporter.setNetwork(network);
            importer.setActive(true);
            exporter.setActive(true);
            var key = new ItemResource(Items.IRON_INGOT);
            var storage = network.getComponent(StorageNetworkComponent.class);
            storage.addSource(new StorageImpl());
            class Source extends StorageImpl implements ImporterSource {
                @Override public java.util.Iterator<com.refinedmods.refinedstorage.api.resource.ResourceKey> getResources() {
                    return java.util.List.<com.refinedmods.refinedstorage.api.resource.ResourceKey>of(key).iterator();
                }
            }
            var source = new Source();
            source.insert(key, 32, Action.EXECUTE, Actor.EMPTY);
            new ImporterTransferStrategyImpl(source, resource -> 32)
                    .transfer(new Filter(), new NetworkNodeActor(importer), network);
            test.assertTrue(storage.get(key) == 32, "Importer failed to commit");
            new ExporterTransferStrategyImpl((resource, size, action, actor) ->
                    action == Action.SIMULATE ? size : 7L, resource -> 32)
                    .transfer(key, new NetworkNodeActor(exporter), network);
            test.assertTrue(storage.get(key) == 25, "Rejected export did not return");
            test.assertTrue(com.refinedmods.refinedstorage.common.Platform.INSTANCE.getBucketAmount() == 1000, "mB scale");
            var water = new com.refinedmods.refinedstorage.common.support.resource.FluidResource(
                    net.minecraft.world.level.material.Fluids.WATER);
            class Tank extends StorageImpl implements ImporterSource {
                @Override public java.util.Iterator<com.refinedmods.refinedstorage.api.resource.ResourceKey> getResources() {
                    return java.util.List.<com.refinedmods.refinedstorage.api.resource.ResourceKey>of(water).iterator();
                }
            }
            var tank = new Tank();
            tank.insert(water, 1000, Action.EXECUTE, Actor.EMPTY);
            new ImporterTransferStrategyImpl(tank, resource -> 1000)
                    .transfer(new Filter(), new NetworkNodeActor(importer), network);
            new ExporterTransferStrategyImpl((resource, size, action, actor) -> 0L, resource -> 1000)
                    .transfer(water, new NetworkNodeActor(exporter), network);
            test.assertTrue(storage.get(water) == 1000 && tank.extract(water, 1, Action.SIMULATE, Actor.EMPTY) == 0, "Full fluid destination");
            new ExporterTransferStrategyImpl((resource, size, action, actor) ->
                    action == Action.SIMULATE ? size : 250L, resource -> 1000)
                    .transfer(water, new NetworkNodeActor(exporter), network);
            test.assertTrue(storage.get(water) == 750, "Fluid remainder");
            var energy = network.getComponent(com.refinedmods.refinedstorage.api.network.energy.EnergyNetworkComponent.class);
            long drawn = energy.extract(777);
            test.assertTrue(drawn == 777 && Traffic.fluid(network, true) == 0, "Open tick or power failure");
            test.runAfterDelay(2, () -> {
                test.assertTrue(Traffic.read(network, true) == 32, "Expected 32 imports");
                test.assertTrue(Traffic.read(network, false) == 7, "Expected seven accepted exports");
                test.assertTrue(Traffic.fluid(network, true) == 1000 && Traffic.fluid(network, false) == 250,
                        "Fluid simulation, item mixing or partial acceptance error");
                test.assertTrue(Traffic.consumption(network) >= drawn, "Missing energy draw");
                System.out.println("RS measured fluid 1000 in / 250 out, 750 retained, energy draw " + drawn);
                network.removeContainer(input);
                network.removeContainer(output);
                test.assertTrue(Traffic.fluid(network, true) == 0 && Traffic.fluid(network, false) == 0, "Orphan fluid history");
                test.assertTrue(Traffic.read(network, true) == 0, "Removed importer retained traffic");
                var machine = (AutocrafterBlockEntity)level.getBlockEntity(test.absolutePos(crafterPos));
                var provider = machine.getContainerProvider().getContainers().stream()
                        .map(c -> c.getNode()).filter(PatternProviderNetworkNode.class::isInstance)
                        .map(PatternProviderNetworkNode.class::cast).findFirst().orElseThrow();
                test.assertTrue(provider.isActive() && provider.getNetwork() == network, "Autocrafter not connected");
                var file = ServerQuestFile.getInstance();
                var quest = new Quest(62001, new Chapter(62002, file, new ChapterGroup(62003, file)));
                var team = file.getOrCreateTeamData(UUID.randomUUID());
                var other = file.getOrCreateTeamData(UUID.randomUUID());
                test.assertTrue(bind(level.getServer(), team.getTeamId(), machine), "Cannot bind autocrafter");
                var type = TaskTypes.TYPES.get(Identifier.parse("questweft_refined_storage:completed_job"));
                test.assertTrue(dev.nstut.questweft.api.Processing.output(Identifier.parse("questweft_refined_storage:completed_job")).jobs()
                        && dev.nstut.questweft.api.Processing.withoutRecipe(Identifier.parse("questweft_refined_storage:internal_craft")),
                        "Invalid order or recipe selectors");
                var job = type.create(62004, quest);
                var intermediate = type.create(62005, quest);
                var work = TaskTypes.TYPES.get(Identifier.parse("questweft_refined_storage:internal_craft")).create(62006, quest);
                var config = new de.marhali.json5.Json5Object();
                config.addProperty("count", 20);
                config.addProperty("output", "minecraft:iron_nugget");
                job.readData(config, level.registryAccess());
                job.onCreated();
                work.readData(config, level.registryAccess());
                work.onCreated();
                var chapter = new Chapter(62010, file, file.getDefaultChapterGroup());
                chapter.onCreated();
                var gate = new Quest(62011, chapter);
                gate.onCreated();
                var dependent = new Quest(62012, chapter);
                dependent.onCreated();
                dependent.addDependency(gate);
                var trigger = TaskTypes.TYPES.get(Identifier.parse("questweft_refined_storage:internal_craft")).create(62013, gate);
                var blocked = type.create(62014, dependent);
                config.addProperty("count", 9);
                trigger.readData(config, level.registryAccess());
                trigger.onCreated();
                blocked.readData(config, level.registryAccess());
                blocked.onCreated();
                test.assertTrue(!team.canStartTasks(dependent), "Missing initial dependency");

                config.addProperty("output", "minecraft:iron_ingot");
                intermediate.readData(config, level.registryAccess());
                intermediate.onCreated();

                var block = new ItemResource(Items.IRON_BLOCK);
                storage.insert(block, 1, Action.EXECUTE, Actor.EMPTY);
                var unpack = new Pattern(UUID.randomUUID(), PatternLayout.internal(
                        List.of(new Ingredient(1, List.of(block))),
                        List.of(new ResourceAmount(key, 9)), List.of()));
                provider.tryUpdatePattern(1, unpack);
                var nugget = new ItemResource(Items.IRON_NUGGET);
                var pattern = new Pattern(UUID.randomUUID(), PatternLayout.internal(
                        List.of(new Ingredient(1, List.of(key))),
                        List.of(new ResourceAmount(nugget, 9)), List.of()));
                provider.tryUpdatePattern(0, pattern);
                var patternPlan = new TaskPlan.PatternPlan(true, 9, Map.of(0, Map.of(key, 9L)));
                var subPlan = new TaskPlan.PatternPlan(false, 1, Map.of(0, Map.of(block, 1L)));
                var plan = new TaskPlan(nugget, 81, pattern, Map.of(pattern, patternPlan, unpack, subPlan),
                        List.of(new ResourceAmount(block, 1)));
                TaskImpl cancelled = new TaskImpl(plan, Actor.EMPTY, true);
                TaskImpl accepted = new TaskImpl(plan, Actor.EMPTY, false);
                provider.addTask(cancelled);
                provider.cancelTask(cancelled.getId());
                provider.addTask(accepted);
                test.runAfterDelay(220, () -> whenReady(test, machine, pattern, () -> {
                    test.assertTrue(accepted.getState() == TaskState.COMPLETED, "Order incomplete");
                    test.assertTrue(storage.get(nugget) == 81 && storage.get(key) == 25 && storage.get(block) == 0, "Wrong final inventory");
                    test.assertTrue(((OrderReceipt)accepted).questweft$reportedOrder(), "Missing order event");
                    test.assertTrue(!((OrderReceipt)cancelled).questweft$reportedOrder(), "Cancelled order reported");
                    test.assertTrue(team.getProgress(job) == 1, "Expected one completed root job");
                    test.assertTrue(team.getProgress(intermediate) == 0, "Intermediate pattern counted as order");
                    test.assertTrue(team.getProgress(work) == 9, "Expected nine final operations");
                    test.assertTrue(other.getProgress(job) == 0 && other.getProgress(work) == 0, "Wrong team credited");
                    test.assertTrue(team.getProgress(trigger) == 9 && team.canStartTasks(dependent)
                            && team.getProgress(blocked) == 0, "Final iteration crossed order dependency");
                    chapter.deleteSelf();
                    System.out.println("RS final iteration held newly unlocked order while open work and order counted");
                    // Use the upstream task engine and live bound provider with a controlled
                    // processing sink. The fixture supplies the returns by hand.
                    for (int mode = 0; mode < 3; mode++) {
                        boolean liquid = mode != 0;
                        var resource = liquid ? water : key;
                        var order = TaskTypes.TYPES.get(Identifier.parse("questweft_refined_storage:" +
                                (liquid ? "completed_fluid_job" : "completed_external_job"))).create(62007 + mode, quest);
                        config.addProperty("output", liquid ? "minecraft:water" : "minecraft:iron_ingot");
                        order.readData(config, level.registryAccess());
                        order.onCreated();
                        var raw = new ItemResource(Items.CLAY_BALL);
                        // Leave one surplus input on the item order so RS has a real return phase.
                        int initial = liquid ? 1 : 2;
                        storage.insert(raw, initial, Action.EXECUTE, Actor.EMPTY);
                        int quantity = liquid ? 1000 : 2;
                        var processing = new Pattern(UUID.randomUUID(), PatternLayout.external(
                                List.of(new Ingredient(1, List.of(raw))), List.of(new ResourceAmount(resource, quantity))));
                        var step = new TaskPlan.PatternPlan(true, 1, Map.of(0, Map.of(raw, 1L)));
                        var external = new TaskImpl(new TaskPlan(resource, quantity, processing, Map.of(processing, step),
                                List.of(new ResourceAmount(raw, initial))), Actor.EMPTY, false);
                        provider.tryUpdatePattern(2, processing);
                        var selector = processing.id().toString();
                        var rule = dev.nstut.questweft.api.EditorRules.forMetric(
                                Identifier.parse("questweft_refined_storage:processing_patterns"));
                        test.assertTrue(rule.problem(selector).isEmpty() && !rule.problem("1-2-3-4-5").isEmpty()
                                && QuestweftRefinedStorage.processingPatterns(network, selector) == 1
                                && QuestweftRefinedStorage.processingPatterns(network, "") == 1
                                && QuestweftRefinedStorage.processingPatterns(network, unpack.id().toString()) == 0,
                                "Missing UUID or internal pattern counted as processing");
                        class Sink implements ExternalPatternSink {
                            int accepted;
                            final ExternalPatternSinkId id = ExternalPatternSinkId.create();
                            public ExternalPatternSinkId getId() { return id; }
                            public ExternalPatternSinkDetails getDetails() { return new ExternalPatternSinkDetails() {}; }
                            public Result insertAll(Pattern pattern, java.util.Collection<ResourceAmount> inputs, Action action) {
                                if (action == Action.EXECUTE) accepted++;
                                return Result.ACCEPTED;
                            }
                        }
                        var sink = new Sink();
                        ExternalPatternSinkProvider sinks = layout -> List.of(sink);
                        for (int i = 0; i < 20 && sink.accepted == 0; i++) external.step(storage, sinks, machine, provider);
                        test.assertTrue(sink.accepted == 1, "External pattern dispatch");
                        long half = storage.insert(resource, quantity / 2, Action.EXECUTE, Actor.EMPTY);
                        external.afterInsert(resource, half);
                        external.step(storage, sinks, machine, provider);
                        test.assertTrue(team.getProgress(order) == 0, "Premature external credit");
                        var saved = external.createSnapshot();
                        test.assertTrue(saved.patterns().containsKey(processing)
                                && saved.patterns().get(processing).pattern().id().toString().equals(selector), "Pattern ID changed");
                        external = new TaskImpl(saved);
                        if (mode == 2) external.cancel();
                        else external.afterInsert(resource, storage.insert(resource, quantity / 2, Action.EXECUTE, Actor.EMPTY));
                        if (!liquid) {
                            for (int i = 0; i < 20 && external.getState() == TaskState.RUNNING; i++)
                                external.step(storage, sinks, machine, provider);
                            var drain = external.createSnapshot();
                            test.assertTrue(external.getState() == TaskState.RETURNING_INTERNAL_STORAGE
                                    && drain.completedPatterns().isEmpty() && drain.patterns().isEmpty()
                                    && !drain.internalStorage().isEmpty() && team.getProgress(order) == 0, "No external drain gap");
                            external = new TaskImpl(drain);
                            external.step(storage, sinks, machine, provider);
                            test.assertTrue(team.getProgress(order) == 1, "Lost restored external stage");
                            test.assertTrue(!PendingExternal.take(machine, external), "Reusable external receipt");
                            System.out.println("RS external stage absent from snapshot, restored drain credited once");
                        }
                        for (int i = 0; i < 20; i++) external.step(storage, sinks, machine, provider);
                        test.assertTrue(external.getState() == TaskState.COMPLETED, "External order not finished");
                        test.assertTrue(team.getProgress(order) == (mode == 2 ? 0 : 1)
                                && other.getProgress(order) == 0 && team.getProgress(intermediate) == 0
                                && sink.accepted == 1, "External root credit " + mode);
                        order.deleteSelf();
                    }
                    System.out.println("RS partial external returns, snapshot restore, item and fluid jobs, cancellation passed");
                    var another = new TaskPlan(nugget, 81, pattern, Map.of(pattern, patternPlan),
                            List.of(new ResourceAmount(key, 9)));
                    var interrupted = new TaskImpl(another, Actor.EMPTY, false);
                    long before = team.getProgress(work);
                    // Step the registered order before another provider tick can finish it.
                    provider.addTask(interrupted);
                    for (int i = 0; i < 6 && team.getProgress(work) == before; i++)
                        interrupted.step(storage, layout -> List.of(), machine, provider);
                    long progress = team.getProgress(work);
                    var stage = interrupted.createSnapshot().patterns().get(pattern);
                    test.assertTrue(stage != null && stage.internalPattern() != null,
                            "Missing active pattern " + interrupted.getState() + " progress=" + progress);
                    test.assertTrue(progress > before && progress < before + 9 && interrupted.getState() != TaskState.COMPLETED,
                            "Active order progress=" + progress + " state=" + interrupted.getState());
                    var state = level.getBlockState(test.absolutePos(crafterPos));
                    test.setBlock(crafterPos, Blocks.AIR);
                    test.setBlock(crafterPos, state);
                    test.runAfterDelay(220, () -> {
                        test.assertTrue(machine.isRemoved() && Metrics.identity(metric, machine) == null
                                && level.getBlockEntity(test.absolutePos(crafterPos)) != machine, "Old crafter still live");
                        test.assertTrue(team.getProgress(work) == progress && team.getProgress(job) == 1
                                && other.getProgress(work) == 0 && other.getProgress(job) == 0
                                && !((OrderReceipt)interrupted).questweft$reportedOrder(), "Orphan order credit");
                        System.out.println("RS active replacement committed=" + (progress - before)
                                + " old state=" + interrupted.getState() + " no further work or job");
                        job.deleteSelf();
                        intermediate.deleteSelf();
                        work.deleteSelf();
                        bind(level.getServer(), team.getTeamId(), null);
                        verifyFaces(test, network, () -> {
                            test.setBlock(crafterPos, Blocks.AIR);
                            test.setBlock(BlockPos.ZERO, Blocks.AIR);
                            test.assertTrue(Metrics.identity(metric, entity) == null, "Removed controller remained online");
                            test.succeed();
                            com.mojang.logging.LogUtils.getLogger().info("Questweft Refined Storage controller acceptance passed");
                        });
                    });
                }));
            });
        });
    }

    private static void whenReady(GameTestHelper test, AutocrafterBlockEntity machine, Pattern pattern, Runnable run) {
        if (machine.canStep(pattern)) run.run();
        else test.runAfterDelay(1, () -> whenReady(test, machine, pattern, run));
    }

    // Both adapters and both backing barrels are real level blocks. Drive the work methods
    // synchronously after normal network formation so each rejection can be checked directly.
    private static void verifyFaces(GameTestHelper test, Network network, Runnable finish) {
        var level = test.getLevel();
        var in = BlockPos.ZERO.east();
        var out = BlockPos.ZERO.south();
        var direction = com.refinedmods.refinedstorage.common.support.direction.DefaultDirectionType.FACE_CLICKED.getProperty();
        for (var pos : List.of(in, out)) {
            test.setBlock(pos.above(), Blocks.BARREL);
            var id = pos.equals(in) ? "importer" : "exporter";
            test.setBlock(pos, BuiltInRegistries.BLOCK.getValue(Identifier.parse("refinedstorage:" + id))
                    .defaultBlockState().setValue(direction, net.minecraft.core.Direction.UP));
        }
        var source = (net.minecraft.world.Container)level.getBlockEntity(test.absolutePos(in.above()));
        var sink = (net.minecraft.world.Container)level.getBlockEntity(test.absolutePos(out.above()));
        var key = new ItemResource(Items.DIAMOND);
        var storage = network.getComponent(StorageNetworkComponent.class);
        test.runAfterDelay(20, () -> {
            var graph = network.getComponent(com.refinedmods.refinedstorage.api.network.node.GraphNetworkComponent.class);
            var importer = graph.getContainers().stream().map(c -> c.getNode())
                    .filter(ImporterNetworkNode.class::isInstance).map(ImporterNetworkNode.class::cast).findFirst().orElseThrow();
            var exporter = graph.getContainers().stream().map(c -> c.getNode())
                    .filter(ExporterNetworkNode.class::isInstance).map(ExporterNetworkNode.class::cast).findFirst().orElseThrow();
            test.assertTrue(importer.isActive() && exporter.isActive(), "Disconnected block face");
            exporter.setFilters(List.of(key));
            for (int slot = 0; slot < sink.getContainerSize(); slot++)
                sink.setItem(slot, new net.minecraft.world.item.ItemStack(Items.STONE, 64));
            source.setItem(0, new net.minecraft.world.item.ItemStack(Items.DIAMOND, 2));
            for (int i = 0; i < 4; i++) importer.doWork();
            test.assertTrue(source.isEmpty() && storage.get(key) == 2, "Barrel imports");
            exporter.doWork();
            test.assertTrue(storage.get(key) == 2, "Full barrel consumed items");
            sink.setItem(0, new net.minecraft.world.item.ItemStack(Items.DIAMOND, 63));
            exporter.doWork();
            exporter.doWork();
            test.assertTrue(storage.get(key) == 1 && sink.getItem(0).getCount() == 64, "Partial acceptance");
            sink.setItem(0, net.minecraft.world.item.ItemStack.EMPTY);
            exporter.doWork();
            test.assertTrue(storage.get(key) == 0 && sink.getItem(0).getCount() == 1, "Retry failed");
            source.setItem(0, sink.removeItem(0, 1));
            importer.doWork();
            exporter.doWork();
            test.assertTrue(storage.get(key) == 0 && sink.getItem(0).getCount() == 1, "Circulation duplicated items");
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
                    verifyDisks(test, finish);
                });
            });
        });
    }

    private static void verifyWireless(GameTestHelper test, Network network) {
        class Context implements com.refinedmods.refinedstorage.common.api.support.network.item.NetworkItemContext {
            boolean active = true, reachable = true;
            public java.util.Optional<Network> resolveNetwork(boolean force) {
                if (force) throw new AssertionError("Requested a chunk load");
                return java.util.Optional.ofNullable(reachable ? network : null);
            }
            public boolean isActive() { return active; }
            public void drainEnergy(long amount) { throw new AssertionError("Probe drained energy"); }
        }
        try {
            Class.forName("com.refinedmods.refinedstorage.common.grid.WirelessGridContainerMenu");
            var constructor = Class.forName("com.refinedmods.refinedstorage.common.grid.WirelessGrid")
                    .getDeclaredConstructor(com.refinedmods.refinedstorage.common.api.support.network.item.NetworkItemContext.class);
            constructor.setAccessible(true);
            var context = new Context();
            var grid = (com.refinedmods.refinedstorage.common.api.grid.Grid)constructor.newInstance(context);
            test.assertTrue(QuestweftRefinedStorage.connected(grid, network), "Wireless grid missing");
            context.active = false;
            test.assertTrue(!QuestweftRefinedStorage.connected(grid, network), "Inactive wireless counted");
            context.active = true;
            context.reachable = false;
            test.assertTrue(!QuestweftRefinedStorage.connected(grid, network), "Unreachable wireless counted");
            System.out.println("RS wireless grid context active, inactive and unreachable passed");
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }


    private static void linkedDrives(GameTestHelper test, BlockEntity first, BlockEntity second, String filter, String metric, int expected) {
        var server = test.getLevel().getServer();
        var file = ServerQuestFile.getInstance();
        var team = file.getOrCreateTeamData(UUID.randomUUID());
        var rival = file.getOrCreateTeamData(UUID.randomUUID());
        var quest = new Quest(62031, new Chapter(62032, file, new ChapterGroup(62033, file)));
        var type = TaskTypes.TYPES.get(Identifier.parse("questweft_refined_storage:" + metric));
        var task = type.create(62034, quest);
        var settings = new de.marhali.json5.Json5Object();
        settings.addProperty("filter", filter);
        settings.addProperty("scope", "LINKED");
        settings.addProperty("threshold", 1000);
        settings.addProperty("duration", 0);
        task.readData(settings, test.getLevel().registryAccess());
        task.onCreated();
        test.assertTrue(bind(server, team.getTeamId(), first), "Bind first drive");
        try {
            var bindings = Class.forName("dev.nstut.questweft.Bindings");
            var of = bindings.getDeclaredMethod("of", MinecraftServer.class);
            var add = bindings.getDeclaredMethod("add", UUID.class, BlockEntity.class);
            var measure = task.getClass().getDeclaredMethod("measure", TeamData.class, MinecraftServer.class);
            of.setAccessible(true);
            add.setAccessible(true);
            measure.setAccessible(true);
            test.assertTrue((boolean)add.invoke(of.invoke(null, server), team.getTeamId(), second), "Link second drive");
            measure.invoke(task, team, server);
            measure.invoke(task, rival, server);
            test.assertTrue(team.getProgress(task) == expected && rival.getProgress(task) == 0,
                    "Linked disk total " + team.getProgress(task) + " expected " + expected);
            System.out.println("RS linked " + metric + " owner=" + expected + " rival=0 passed");
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        } finally {
            bind(server, team.getTeamId(), null);
            task.deleteSelf();
        }
    }

    private static void verifyDisks(GameTestHelper test, Runnable finish) {
        var level = test.getLevel();
        var drive = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("refinedstorage:disk_drive")).orElseThrow();
        var cable = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("refinedstorage:cable")).orElseThrow();
        var item = BuiltInRegistries.ITEM.getOptional(Identifier.parse("refinedstorage:1k_storage_disk")).orElseThrow();
        var disk = (com.refinedmods.refinedstorage.common.api.storage.StorageContainerItem)item;
        String diskId = "refinedstorage:1k_storage_disk";
        var bare = dev.nstut.questweft.api.StackFilter.parse(diskId);
        var user = new net.neoforged.neoforge.common.util.FakePlayer(level,
                new com.mojang.authlib.GameProfile(UUID.nameUUIDFromBytes("OfflinePlayer:WeftDisk".getBytes(
                        java.nio.charset.StandardCharsets.UTF_8)), "WeftDisk"));
        var first = BlockPos.ZERO.east();
        var second = first.east(2);
        var bridge = first.east();
        test.setBlock(first, drive);
        test.setBlock(bridge, cable);
        test.setBlock(second, drive);
        class Mount {
            com.refinedmods.refinedstorage.common.storage.DiskInventory inventory(BlockPos pos) {
                return (com.refinedmods.refinedstorage.common.storage.DiskInventory)
                        ((com.refinedmods.refinedstorage.common.storage.diskdrive.AbstractDiskDriveBlockEntity)
                        level.getBlockEntity(test.absolutePos(pos))).getDiskInventory();
            }
            void insert(BlockPos pos, int count) {
                var stack = new net.minecraft.world.item.ItemStack(item);
                if (pos.equals(first)) stack.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
                item.inventoryTick(stack, level, user, null);
                var inventory = inventory(pos);
                inventory.setItem(0, stack);
                long accepted = inventory.resolve(0).orElseThrow()
                        .insert(new ItemResource(Items.STONE), count, Action.EXECUTE, Actor.EMPTY);
                test.assertTrue(accepted == count, "Mounted disk rejected items");
            }
            void check(int drives, int expected) {
                var endpoint = level.getBlockEntity(test.absolutePos(BlockPos.ZERO));
                var metric = Identifier.parse("questweft_refined_storage:network_disk_used");
                var network = (Network)Metrics.identity(metric, endpoint);
                test.assertTrue(network != null, "Missing disk network");
                long actual = QuestweftRefinedStorage.networkDisks(level, network, bare, "disk_used");
                test.assertTrue(actual == expected, "Network expected " + expected + " items, found " + actual);
                long mounted = QuestweftRefinedStorage.networkDisks(level, network, bare, "disks");
                long capacity = QuestweftRefinedStorage.networkDisks(level, network, bare, "disk_capacity");
                long percent = QuestweftRefinedStorage.networkDisks(level, network, bare, "disk_percent");
                var repo = com.refinedmods.refinedstorage.common.api.RefinedStorageApi.INSTANCE.getStorageRepository(level);
                long single = disk.getInfo(repo, inventory(first).getItem(0)).orElseThrow().capacity();
                System.out.println("RS mounted=" + mounted + " used=" + actual + " capacity=" + capacity + " percent=" + percent);
                test.assertTrue(mounted == drives && single > 0 && capacity == drives * single
                        && percent == expected * 100L / capacity, "Network capacity or utilization");
            }
        }
        var mount = new Mount();
        test.runAfterDelay(20, () -> {
            mount.insert(first, 200);
            mount.insert(second, 500);
            mount.check(2, 700);
            var sourceDrive = level.getBlockEntity(test.absolutePos(first));
            var metricId = Identifier.parse("questweft_refined_storage:network_disk_used");
            var connected = (Network)Metrics.identity(metricId, sourceDrive);
            var filter = diskId + "[minecraft:enchantment_glint_override=true]";
            var rule = dev.nstut.questweft.api.EditorRules.forMetric(metricId);
            test.assertTrue(rule.problem(filter).isEmpty() && !rule.problem(filter + "junk").isEmpty()
                    && !rule.problem(diskId + "[unknown:bad=true]").isEmpty(), "Disk filter validation");
            String[] selections = {diskId, filter, diskId + "[minecraft:enchantment_glint_override=false]",
                    diskId + "[!minecraft:enchantment_glint_override]"};
            int[] amounts = {700, 200, 0, 500};
            for (int i = 0; i < selections.length; i++) {
                var match = dev.nstut.questweft.api.StackFilter.parse(selections[i]);
                test.assertTrue(match != null && QuestweftRefinedStorage.networkDisks(level, connected, match, "disk_used") == amounts[i]
                        && QuestweftRefinedStorage.disks(sourceDrive, selections[i], "disk_used") == (i < 2 ? 200 : 0),
                        "Disk selection " + selections[i]);
            }
            System.out.println("RS component matching all=700 present=200 false=0 absent=500");
            test.setBlock(bridge, Blocks.AIR);
            test.setBlock(second.above(), BuiltInRegistries.BLOCK.getOptional(Identifier.parse("refinedstorage:creative_controller")).orElseThrow());
            test.runAfterDelay(20, () -> {
                mount.check(1, 200);
                var isolated = level.getBlockEntity(test.absolutePos(second));
                var separate = Metrics.identity(metricId, isolated);
                test.assertTrue(separate instanceof Network && separate != Metrics.identity(metricId, sourceDrive), "Second grid not independently powered");
                mount.inventory(second).setItem(1, mount.inventory(first).getItem(0).copy());
                for (boolean reverse : new boolean[]{false, true}) {
                    var a = reverse ? isolated : sourceDrive;
                    var b = reverse ? sourceDrive : isolated;
                    linkedDrives(test, a, b, diskId, "network_disk_used", 700);
                    linkedDrives(test, a, b, diskId, "network_disk_percent", 0);
                    linkedDrives(test, a, b, diskId, "disk_percent", 0);
                }
                var savedDisk = mount.inventory(second).removeItem(0, 1);
                linkedDrives(test, sourceDrive, isolated, diskId, "network_disk_used", 200);
                mount.inventory(second).removeItem(1, 1);
                mount.inventory(second).setItem(0, savedDisk);
                test.setBlock(second.above(), Blocks.AIR);
                test.setBlock(bridge, cable);
                test.runAfterDelay(20, () -> {
                    mount.check(2, 700);
                    var slot = mount.inventory(second);
                    slot.removeItem(0, 1);
                    mount.insert(second, 100);
                    mount.check(2, 300);
                    // A copied disk stack resolves to an existing repository backing.
                    var distinct = slot.removeItem(0, 1);
                    slot.setItem(0, mount.inventory(first).getItem(0).copy());
                    slot.setItem(1, mount.inventory(first).getItem(0).copy());
                    mount.check(1, 200);
                    var secondDrive = level.getBlockEntity(test.absolutePos(second));
                    var seen = new java.util.HashSet<Object>();
                    test.assertTrue(QuestweftRefinedStorage.disks(secondDrive, diskId, "disks") == 1
                            && QuestweftRefinedStorage.disks(secondDrive, diskId, "disk_used", seen) == 200
                            && QuestweftRefinedStorage.disks(sourceDrive, diskId, "disk_used", seen) == -2, "Repeated disk backing");
                    slot.setItem(2, distinct);
                    linkedDrives(test, sourceDrive, secondDrive, diskId, "disk_used", 300);
                    slot.removeItem(2, 1);
                    slot.removeItem(1, 1);
                    slot.removeItem(0, 1);
                    String unlimitedId = "refinedstorage:creative_storage_disk";
                    var unlimited = BuiltInRegistries.ITEM.getOptional(Identifier.parse(unlimitedId)).orElseThrow();
                    var stack = new net.minecraft.world.item.ItemStack(unlimited);
                    unlimited.inventoryTick(stack, level, user, null);
                    slot.setItem(0, stack);
                    long inserted = slot.resolve(0).orElseThrow().insert(new ItemResource(Items.STONE), 4097, Action.EXECUTE, Actor.EMPTY);
                    var target = level.getBlockEntity(test.absolutePos(second));
                    var network = (Network)Metrics.identity(Identifier.parse("questweft_refined_storage:online"), target);
                    var kind = dev.nstut.questweft.api.StackFilter.parse(unlimitedId);
                    test.assertTrue(inserted == 4097, "Unlimited disk insert");
                    for (var name : List.of("disk_used", "disk_capacity", "disk_percent")) {
                        long expected = name.equals("disk_used") ? 4097 : -1;
                        long local = QuestweftRefinedStorage.disks(target, unlimitedId, name);
                        long total = QuestweftRefinedStorage.networkDisks(level, network, kind, name);
                        test.assertTrue(local == expected && total == expected, "Unlimited " + name + " " + local + "/" + total);
                    }
                    System.out.println("RS unlimited used=4097 capacity and percent unavailable, local and network");
                    test.setBlock(second, Blocks.AIR);
                    test.runAfterDelay(15, () -> {
                        test.assertTrue(target.isRemoved() && Metrics.identity(
                                Identifier.parse("questweft_refined_storage:online"), target) == null, "Detached drive live");
                        mount.check(1, 200);
                        test.assertTrue(QuestweftRefinedStorage.networkDisks(level, network, kind, "disk_used") == 0,
                                "Removed drive retained 4097 items");
                        mount.inventory(first).removeItem(0, 1);
                        for (var pos : List.of(bridge, first)) test.setBlock(pos, Blocks.AIR);
                        System.out.println("RS two drives 700, split 200, rejoin, replacement 300, alias 200, occupied drive removal passed");
                        finish.run();
                    });
                });
            });
        });
    }
}
