package dev.nstut.questweft.refined_storage;

import net.minecraft.core.BlockPos;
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
                new TestData<>(environment, Identifier.parse("minecraft:empty"), 60, 0, true)));
    }

    public static void monitorController(GameTestHelper test) {
        try {
            Class.forName("com.refinedmods.refinedstorage.api.autocrafting.task.InternalTaskPattern");
        } catch (ClassNotFoundException missing) {
            throw new AssertionError(missing);
        }
        var controller = BuiltInRegistries.BLOCK.getValue(Identifier.parse("refinedstorage:creative_controller"));
        test.setBlock(BlockPos.ZERO, controller);
        var level = test.getLevel();
        var entity = level.getBlockEntity(test.absolutePos(BlockPos.ZERO));
        test.assertTrue(entity != null, "No creative controller");
        var metric = Identifier.parse("questweft_refined_storage:online");
        test.runAfterDelay(15, () -> {
            test.assertTrue(Metrics.identity(metric, entity) instanceof Network, "Controller failed to form a network");
            Network network = (Network)Metrics.identity(metric, entity);
            NetworkNodeType type = new NetworkNodeType() {};
            var importer = new ImporterNetworkNode(type, 0);
            var exporter = new ExporterNetworkNode(type, 0);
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
            test.runAfterDelay(2, () -> {
                test.assertTrue(Traffic.read(network, true) == 32, "Expected 32 imports");
                test.assertTrue(Traffic.read(network, false) == 7, "Expected seven accepted exports");
                network.removeContainer(input);
                network.removeContainer(output);
                test.assertTrue(Traffic.read(network, true) == 0, "Removed importer retained traffic");
                test.setBlock(BlockPos.ZERO, Blocks.AIR);
                test.assertTrue(Metrics.identity(metric, entity) == null, "Removed controller remained online");
                test.succeed();
                com.mojang.logging.LogUtils.getLogger().info("Questweft Refined Storage controller acceptance passed");
            });
        });
    }
}
