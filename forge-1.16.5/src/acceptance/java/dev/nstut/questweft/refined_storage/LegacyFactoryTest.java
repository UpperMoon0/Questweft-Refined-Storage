package dev.nstut.questweft.refined_storage;

import com.refinedmods.refinedstorage.api.util.Action;
import com.refinedmods.refinedstorage.item.PatternItem;
import com.refinedmods.refinedstorage.tile.CrafterTile;

import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.*;

import net.minecraft.block.Block;
import dev.nstut.questweft.api.EditorRules;
import dev.nstut.questweft.api.Metrics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.MainMenuScreen;
import net.minecraft.item.*;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.registry.Registry;
import net.minecraft.world.*;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

/** Creates a disposable flat world on a development client. Never packaged. */
@Mod.EventBusSubscriber(modid = "questweft_refined_storage", value = Dist.CLIENT)
public final class LegacyFactoryTest {
    private static boolean launched;
    private static volatile boolean passed;
    private static int menuTicks;

    @SubscribeEvent
    public static void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (passed) {
            mc.stop();
            return;
        }
        if (!launched && mc.screen instanceof MainMenuScreen && ++menuTicks > 20) {
            launched = true;
            net.minecraft.util.registry.DynamicRegistries.Impl regs =
                    net.minecraft.util.registry.DynamicRegistries.builtin();
            Properties props = new Properties();
            props.setProperty("level-type", "flat");
            props.setProperty("generate-structures", "false");
            mc.createLevel(
                    "factory-" + System.currentTimeMillis(),
                    new WorldSettings(
                            "Factory",
                            GameType.CREATIVE,
                            false,
                            Difficulty.PEACEFUL,
                            true,
                            new GameRules(),
                            net.minecraft.util.datafix.codec.DatapackCodec.DEFAULT),
                    regs,
                    net.minecraft.world.gen.settings.DimensionGeneratorSettings.create(
                            regs, props));
        }
    }

    @SubscribeEvent
    public static void server(TickEvent.WorldTickEvent event) throws Exception {
        if (launched
                && !passed
                && event.world instanceof ServerWorld
                && event.phase == TickEvent.Phase.END
                && event.world.dimension() == World.OVERWORLD
                && !event.world.players().isEmpty()) run((ServerWorld) event.world);
    }

    static int tick;
    static ServerQuestFile file;
    static Chapter chapter;
    static Quest quest;
    static TeamData rs, unbound;
    static CrafterTile crafter;
    static int partial;
    static boolean retried, saved, restored;
    static int beforeRetry;
    static com.refinedmods.refinedstorage.api.autocrafting.task.ICraftingTask request;
    static TileEntity isolated;
    static Task job, work, intermediate;

    static void check(boolean ok, String msg) {
        if (!ok) throw new AssertionError(msg);
    }

    static TeamData bind(ServerWorld level, TileEntity machine) throws Exception {
        TeamData team = file.getData(new UUID(16, 3));
        Class<?> cl = Class.forName("dev.nstut.questweft.Bindings");
        java.lang.reflect.Method of =
                cl.getDeclaredMethod("of", net.minecraft.server.MinecraftServer.class);
        java.lang.reflect.Method bind = cl.getDeclaredMethod("bind", UUID.class, TileEntity.class);
        of.setAccessible(true);
        bind.setAccessible(true);
        check(
                (boolean) bind.invoke(of.invoke(null, level.getServer()), team.uuid, machine),
                "Cannot bind");
        return team;
    }

    static Task task(String id, String output) {
        Task task = TaskType.createTask(quest, id);
        task.id = file.newID();
        CompoundNBT config = new CompoundNBT();
        config.putLong("count", 128);
        config.putString("output", "minecraft:" + output);
        task.readData(config);
        task.onCreated();
        return task;
    }

    static TileEntity block(ServerWorld level, BlockPos pos, String id) {
        Block block = Registry.BLOCK.get(new ResourceLocation(id));
        check(block != net.minecraft.block.Blocks.AIR, "Unknown block " + id);
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        if (id.contains("storage_block"))
            block.setPlacedBy(level, pos, block.defaultBlockState(), null, new ItemStack(block));
        return level.getBlockEntity(pos);
    }

    static ItemStack pattern(Item input) {
        ItemStack stack =
                new ItemStack(Registry.ITEM.get(new ResourceLocation("refinedstorage:pattern")));
        PatternItem.setToCurrentVersion(stack);
        PatternItem.setProcessing(stack, false);
        PatternItem.setInputSlot(stack, 0, new ItemStack(input));
        return stack;
    }

    public static void run(ServerWorld level) throws Exception {
        if (++tick == 1) {
            file = ServerQuestFile.INSTANCE;
            chapter = new Chapter(file, file.defaultChapterGroup);
            chapter.id = file.newID();
            chapter.onCreated();
            quest = new Quest(chapter);
            quest.id = file.newID();
            quest.onCreated();
            BlockPos pos = level.players().get(0).blockPosition().above(6);
            System.out.println("Starting factory " + pos);
            BlockPos base = pos.south(3);
            block(level, base.west(), "refinedstorage:1k_storage_block");
            block(level, base, "refinedstorage:creative_controller");
            placeRsFaces(level, base);
            isolated = block(level, base.above(4), "refinedstorage:crafter");
            crafter = (CrafterTile) block(level, base.east(), "refinedstorage:crafter");
            crafter.getNode().getPatternInventory().setStackInSlot(0, pattern(Items.IRON_BLOCK));
            crafter.getNode().getPatternInventory().setStackInSlot(1, pattern(Items.IRON_INGOT));
            rs = bind(level, crafter);
            unbound = file.getData(new UUID(16, 4));
            job = task("questweft_refined_storage:completed_job", "iron_nugget");
            intermediate = task("questweft_refined_storage:completed_job", "iron_ingot");
            work = task("questweft_refined_storage:internal_craft", "iron_nugget");
            file.refreshIDMap();
        }
        checkRsFaces(level);
        if (tick == 80) {
            com.refinedmods.refinedstorage.api.network.INetwork network =
                    crafter.getNode().getNetwork();
            check(network != null, "network");
            check(EditorRules.isFlag(new ResourceLocation("questweft_refined_storage:online"))
                    && !EditorRules.isFlag(new ResourceLocation("questweft_refined_storage:disks")), "Boolean target constraints");
            EditorRules.Rule disk = EditorRules.forMetric(new ResourceLocation(LegacyMetrics.ID, "disks"));
            check(disk.problem("refinedstorage:1k_storage_disk").isEmpty()
                    && disk.problem("minecraft:iron_ingot").equals("questweft.editor.disk")
                    && !disk.problem("").isEmpty(), "Disk target filter");
            ResourceLocation online = new ResourceLocation(LegacyMetrics.ID, "online");
            Metrics.Result<Object> offline = Metrics.inspect(() -> Metrics.identity(online, isolated));
            check(offline.value() == null && offline.reason() == Metrics.Failure.NETWORK, "Missing offline reason");
            check(Metrics.identity(online, crafter) == network, "Connected network unavailable");
            check(
                    network.insertItem(new ItemStack(Items.IRON_BLOCK), 1, Action.PERFORM)
                            .isEmpty(),
                    "input rejected");
            check(
                    network.getCraftingManager()
                                    .request(crafter, new ItemStack(Items.IRON_NUGGET), 81)
                            != null,
                    "request rejected");
        }
        if (tick > 80 && tick < 420 && !retried) {
            com.refinedmods.refinedstorage.api.network.INetwork network =
                    crafter.getNode().getNetwork();
            com.refinedmods.refinedstorage.api.autocrafting.ICraftingManager manager =
                    network.getCraftingManager();
            if (partial == 0 && rs.getProgress(work) > 0) {
                partial = (int) rs.getProgress(work);
                check(partial < 9 && manager.getTasks().size() == 1, "Expected partial output");
                manager.cancel(manager.getTasks().iterator().next().getId());
            } else if (partial > 0 && manager.getTasks().isEmpty()) {
                check(rs.getProgress(job) == 0, "Canceled order counted");
                check(
                        network.insertItem(new ItemStack(Items.IRON_BLOCK), 1, Action.PERFORM)
                                .isEmpty(),
                        "Retry input rejected");
                beforeRetry = network.extractItem(new ItemStack(Items.IRON_NUGGET), 256, Action.SIMULATE).getCount();
                request = manager.request(crafter, new ItemStack(Items.IRON_NUGGET), 81);
                check(request != null, "Retry rejected");
                retried = true;
                System.out.println("QUESTWEFT_RS_16_RETRY partial=" + partial);
            }
        }
        if (retried && !restored && rs.getProgress(work) > partial) {
            com.refinedmods.refinedstorage.api.autocrafting.ICraftingManager manager =
                    crafter.getNode().getNetwork().getCraftingManager();
            if (!saved) {
                check(rs.getProgress(work) < partial + 9 && rs.getProgress(job) == 0,
                        "Expected a partial retry without order credit");
                manager.readFromNbt(manager.writeToNbt(new CompoundNBT()));
                saved = true;
            } else if (manager.getTask(request.getId()) != request) {
                check(manager.getTask(request.getId()) != null && manager.getTasks().size() == 1,
                        "Active order lost or duplicated on reload");
                restored = true;
                System.out.println("QUESTWEFT_RS_16_ACTIVE_ORDER_RESTORED");
            }
        }
        if (tick == 420) {
            com.refinedmods.refinedstorage.api.network.INetwork network = crafter.getNode().getNetwork();
            check(restored && network.getCraftingManager().getTasks().isEmpty(), "Incomplete order reload");
            check(network.extractItem(new ItemStack(Items.IRON_NUGGET), 256, Action.SIMULATE).getCount() == beforeRetry + 81,
                    "Wrong physical output after reload");
            check(
                    retried
                            && rs.getProgress(work) == 9 + partial
                            && rs.getProgress(job) == 1
                            && rs.getProgress(intermediate) == 0,
                    "RS counts");
            check(
                    unbound.getProgress(work) == 0 && unbound.getProgress(job) == 0,
                    "Other team credited");
            System.out.println("QUESTWEFT_REFINED_STORAGE_16_OK");
            passed = true;
        }
    }

    static com.refinedmods.refinedstorage.tile.ImporterTile ingest;
    static com.refinedmods.refinedstorage.tile.ExporterTile eject;
    static net.minecraft.inventory.IInventory inputBarrel, outputBarrel;

    static void placeRsFaces(ServerWorld level, BlockPos center) {
        for (String id : java.util.Arrays.asList("importer", "exporter")) {
            BlockPos pos = id.equals("importer") ? center.north() : center.south();
            block(level, pos.above(), "minecraft:barrel");
            level.setBlockAndUpdate(
                    pos,
                    Registry.BLOCK
                            .get(new ResourceLocation("refinedstorage:" + id))
                            .defaultBlockState()
                            .setValue(
                                    com.refinedmods.refinedstorage.block.BlockDirection.ANY
                                            .getProperty(),
                                    net.minecraft.util.Direction.UP));
        }
        ingest =
                (com.refinedmods.refinedstorage.tile.ImporterTile)
                        level.getBlockEntity(center.north());
        eject =
                (com.refinedmods.refinedstorage.tile.ExporterTile)
                        level.getBlockEntity(center.south());
        inputBarrel =
                (net.minecraft.inventory.IInventory) level.getBlockEntity(center.north().above());
        outputBarrel =
                (net.minecraft.inventory.IInventory) level.getBlockEntity(center.south().above());
        eject.getNode().getItemFilters().setStackInSlot(0, new ItemStack(Items.DIAMOND));
    }

    static void checkRsFaces(ServerWorld level) throws Exception {
        if (tick == 200) {
            check(ingest.getNode().isActive() && eject.getNode().isActive(), "Inactive RS faces");
            for (int slot = 0; slot < outputBarrel.getContainerSize(); slot++)
                outputBarrel.setItem(slot, new ItemStack(Items.STONE, 64));
            inputBarrel.setItem(0, new ItemStack(Items.DIAMOND, 2));
            for (int j = 0; j < 128; j++) ingest.getNode().update();
            check(inputBarrel.isEmpty(), "RS import");
            Runnable send =
                    () -> {
                        for (int j = 0; j < 64; j++) eject.getNode().update();
                    };
            send.run();
            outputBarrel.setItem(0, new ItemStack(Items.DIAMOND, 63));
            send.run();
            check(outputBarrel.getItem(0).getCount() == 64, "RS partial");
            outputBarrel.setItem(0, ItemStack.EMPTY);
            send.run();
            check(outputBarrel.getItem(0).getCount() == 1, "RS retry");
            inputBarrel.setItem(0, outputBarrel.removeItem(0, 1));
            for (int j = 0; j < 128; j++) ingest.getNode().update();
            send.run();
            check(outputBarrel.getItem(0).getCount() == 1, "RS circulation");
        }
        if (tick == 202 || tick == 205) {
            long expected = tick == 202 ? 3 : 0;
            com.refinedmods.refinedstorage.api.network.INetwork network =
                    crafter.getNode().getNetwork();
            check(
                    Traffic.read(network, true) == expected
                            && Traffic.read(network, false) == expected,
                    "RS traffic " + tick);
            if (tick == 202) {
                level.removeBlock(ingest.getBlockPos(), false);
                level.removeBlock(eject.getBlockPos(), false);
            } else System.out.println("QUESTWEFT_RS_FACE_16_OK");
        }
    }
}
