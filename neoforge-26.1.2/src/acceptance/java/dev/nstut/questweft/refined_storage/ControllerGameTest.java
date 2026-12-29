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
                new TestData<>(environment, Identifier.parse("minecraft:empty"), 280, 0, true)));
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
                test.runAfterDelay(220, () -> {
                    test.assertTrue(accepted.getState() == TaskState.COMPLETED, "Order incomplete");
                    test.assertTrue(storage.get(nugget) == 81 && storage.get(key) == 25 && storage.get(block) == 0, "Wrong final inventory");
                    test.assertTrue(((OrderReceipt)accepted).questweft$reportedOrder(), "Missing order event");
                    test.assertTrue(!((OrderReceipt)cancelled).questweft$reportedOrder(), "Cancelled order reported");
                    test.assertTrue(team.getProgress(job) == 1, "Expected one completed root job");
                    test.assertTrue(team.getProgress(intermediate) == 0, "Intermediate pattern counted as order");
                    test.assertTrue(team.getProgress(work) == 9, "Expected nine final operations");
                    test.assertTrue(other.getProgress(job) == 0 && other.getProgress(work) == 0, "Wrong team credited");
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
            });
        });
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
                    finish.run();
                });
            });
        });
    }
}
