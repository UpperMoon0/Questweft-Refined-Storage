package dev.nstut.questweft;

import com.refinedmods.refinedstorage.common.grid.WirelessGridItem;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import com.refinedmods.refinedstorage.common.support.direction.DefaultDirectionType;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import dev.nstut.questweft.api.Metrics;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import java.net.InetAddress;
import java.nio.file.*;
import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import de.marhali.json5.Json5Object;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;

@EventBusSubscriber(modid = "questweft")
public final class WirelessSession {
    private static final Identifier TEST = Identifier.parse("questweft:radio");

    @SubscribeEvent public static void functions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, TEST, () -> WirelessSession::radio);
    }

    @SubscribeEvent public static void tests(RegisterGameTestsEvent event) {
        var env = event.registerEnvironment(TEST);
        event.registerTest(TEST, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, TEST),
                new TestData<>(env, Identifier.parse("minecraft:empty"), 25000, 0, true)));
    }

    private static final Path ROOT = Path.of(System.getProperty("questweft.radio"));
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;
    private ServerLevel level;
    private ServerPlayer player;
    private TeamData owner, other;
    private MeasurementTask rs, stock, targets;
    private BlockPos controller, barrel;
    private int time;
    private long opened;

    public static void radio(GameTestHelper test) {
        var run = new WirelessSession();
        run.level = test.getLevel();
        var server = run.level.getServer();
        if (!(server instanceof GameTestServer)) throw new IllegalStateException();
        server.getPlayerList().setViewDistance(3);
        server.getPlayerList().setSimulationDistance(3);
        server.setUsesAuthentication(false);
        try {
            server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"), 25687);
        } catch (java.io.IOException ex) { throw new java.io.UncheckedIOException(ex); }
        System.out.println("RADIO_READY");
        test.onEachTick(() -> {
            java.util.concurrent.locks.LockSupport.parkNanos(45000000L);
            try { run.step(test); }
            catch (Exception e) { throw new IllegalStateException(e); }
        });
    }

    private void block(BlockPos pos, String id) {
        level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.getOptional(Identifier.parse(id)).orElseThrow().defaultBlockState());
    }

    private MeasurementTask task(Quest quest, String key, long id) {
        var task = (MeasurementTask)TaskTypes.TYPES.get(Identifier.parse(key)).create(id, quest);
        var tag = new Json5Object();
        tag.addProperty("threshold", 100);
        if (key.endsWith("item_stock")) tag.addProperty("filter", "minecraft:diamond");
        tag.addProperty("scope", "LINKED");
        task.readData(tag, level.registryAccess());
        task.onCreated();
        return task;
    }

    private void prepare(GameTestHelper test) {
        var file = ServerQuestFile.getInstance();
        player = level.getServer().getPlayerList().getPlayerByName("WeftA");
        test.assertTrue(player.getUUID().equals(UUID.nameUUIDFromBytes("OfflinePlayer:WeftA"
                .getBytes(java.nio.charset.StandardCharsets.UTF_8))), "Unexpected login");
        owner = file.getTeamData(player).orElseThrow();
        other = file.getOrCreateTeamData(new UUID(0, 251));
        var chapter = new Chapter(87301, file, file.getDefaultChapterGroup());
        chapter.onCreated();
        var quest = new Quest(87302, chapter);
        quest.onCreated();
        rs = task(quest, "questweft_refined_storage:wireless_users", 87304);
        stock = task(quest, "questweft_refined_storage:item_stock", 87305);
        targets = task(quest, "questweft:external_targets", 87306);
        var stand = test.absolutePos(new BlockPos(3, 6, 3));
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            level.setBlockAndUpdate(stand.offset(x, -1, z), Blocks.STONE.defaultBlockState());
        player.teleportTo(stand.getX() + .5, stand.getY(), stand.getZ() + .5);
        controller = stand.east(2);
        block(controller, "refinedstorage:creative_controller");
        var transmitter = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("refinedstorage:wireless_transmitter")).orElseThrow();
        level.setBlockAndUpdate(controller.above(), transmitter.defaultBlockState()
                .setValue(DefaultDirectionType.FACE_CLICKED.getProperty(), Direction.DOWN));
        var bindings = Bindings.of(level.getServer());
        test.assertTrue(bindings.add(owner.getTeamId(), level.getBlockEntity(controller)), "Owner link");
        block(controller.south(4), "refinedstorage:creative_controller");
        test.assertTrue(bindings.add(other.getTeamId(), level.getBlockEntity(controller.south(4))), "Other link");
        barrel = controller.south(2);
        level.setBlockAndUpdate(barrel, Blocks.BARREL.defaultBlockState());
        ((BarrelBlockEntity)level.getBlockEntity(barrel)).setItem(0, new ItemStack(Items.DIAMOND, 17));
        block(barrel.east(2), "refinedstorage:creative_controller");
        test.assertTrue(bindings.add(owner.getTeamId(), level.getBlockEntity(barrel))
                && bindings.add(owner.getTeamId(), level.getBlockEntity(barrel.east(2))), "Physical storage links");
        for (var side : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST}) {
            var mount = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("refinedstorage:external_storage")).orElseThrow();
            level.setBlockAndUpdate(barrel.relative(side), mount.defaultBlockState()
                    .setValue(DefaultDirectionType.FACE_CLICKED.getProperty(), side.getOpposite()));
        }
    }

    private void checkStorage(GameTestHelper test, int expected) {
        for (var task : new MeasurementTask[]{stock, targets}) {
            task.measure(owner, level.getServer());
            task.measure(other, level.getServer());
            test.assertTrue(other.getProgress(task) == 0, "Rival backing credit");
        }
        long amount = owner.getProgress(stock);
        if (expected == -1) {
            test.assertTrue(amount <= 5, "Stale external inventory");
            return;
        }
        var seen = new java.util.HashSet<Network>();
        for (var side : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST}) {
            var endpoint = level.getBlockEntity(barrel.relative(side, 2));
            var network = (Network)Metrics.identity(Identifier.parse("questweft_refined_storage:online"), endpoint);
            test.assertTrue(network != null && seen.add(network)
                    && network.getComponent(StorageNetworkComponent.class).get(new ItemResource(Items.DIAMOND)) == expected,
                    "Wrong upstream quantity or joined grid");
        }
        System.out.printf("External networks=%d owner=%d targets=%d rival=0%n", seen.size(), amount, owner.getProgress(targets));
        test.assertTrue(amount == expected && owner.getProgress(targets) == 1, "Duplicate external stock");
    }

    private void hold() {
        var terminal = new ItemStack(BuiltInRegistries.ITEM.getOptional(Identifier.parse("refinedstorage:creative_wireless_grid")).orElseThrow());
        player.setItemInHand(HAND, terminal);
        var item = (WirelessGridItem)terminal.getItem();
        item.useOn(new UseOnContext(player, HAND, new BlockHitResult(Vec3.atCenterOf(controller),
                Direction.UP, controller, false)));
        if (!item.isBound(terminal)) throw new AssertionError("RS terminal not bound");
        player.inventoryMenu.broadcastChanges();
    }

    private void sample(GameTestHelper test, int expected) {
        if (player.containerMenu instanceof com.refinedmods.refinedstorage.common.grid.WirelessGridContainerMenu) {
            var menu = (dev.nstut.questweft.refined_storage.mixin.MenuAccess)player.containerMenu;
            var grid = menu.questweft$grid();
            System.out.println("RS live grid " + grid.getClass());
            var context = ((dev.nstut.questweft.refined_storage.mixin.WirelessAccess)grid).questweft$context();
            var endpoint = level.getBlockEntity(controller);
            var identity = dev.nstut.questweft.api.Metrics.identity(Identifier.parse("questweft_refined_storage:online"), endpoint);
            System.out.println("RS context active=" + context.isActive() + " sameNetwork="
                    + (context.resolveNetwork(false).orElse(null) == identity) + " endpoint=" + identity
                    + " item=" + player.getItemInHand(HAND) + " pos=" + player.position());
        }
        rs.measure(owner, level.getServer());
        rs.measure(other, level.getServer());
        long value = owner.getProgress(rs);
        test.assertTrue(other.getProgress(rs) == 0, "Other network credited");
        System.out.printf("Radio tick=%d menu=%s RS=%d other=0%n", time, player.containerMenu.getClass().getName(), value);
        test.assertTrue(value == expected, "Wrong session count");
    }

    private void step(GameTestHelper test) {
        if (!Files.exists(ROOT.resolve("ready"))) return;
        // GameTest ticks can run faster than the display. Keep the live menu open
        // until the client acknowledges rendering it, with an independent timeout.
        if (time == 199 && System.nanoTime() - opened < 30_000_000_000L
                && !Files.exists(ROOT.resolve("rs"))) return;
        switch (++time) {
            case 1 -> prepare(test);
            case 100 -> checkStorage(test, 17);
            case 101 -> {
                ((BarrelBlockEntity)level.getBlockEntity(barrel)).removeItem(0, 12);
                checkStorage(test, -1);
            }
            case 120 -> hold();
            case 140 -> {
                sample(test, 0);
                opened = System.nanoTime();
                player.getItemInHand(HAND).use(level, player, HAND);
            }
            case 200 -> {
                checkStorage(test, 5);
                sample(test, 1);
                test.assertTrue(Files.exists(ROOT.resolve("rs")), "Missing client screen");
                player.closeContainer();
            }
            case 240 -> {
                sample(test, 0);
                System.out.println("RADIO_PASS");
                test.succeed();
            }
        }
    }
}
