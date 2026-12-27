package dev.nstut.questweft.refined_storage;

import net.minecraft.core.BlockPos;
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
            test.setBlock(BlockPos.ZERO, Blocks.AIR);
            test.assertTrue(Metrics.identity(metric, entity) == null, "Removed controller remained online");
            test.succeed();
            com.mojang.logging.LogUtils.getLogger().info("Questweft Refined Storage controller acceptance passed");
        });
    }
}
