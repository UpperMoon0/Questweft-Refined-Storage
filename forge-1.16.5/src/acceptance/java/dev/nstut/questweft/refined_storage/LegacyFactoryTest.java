package dev.nstut.questweft.refined_storage;

import com.refinedmods.refinedstorage.api.util.Action;
import com.refinedmods.refinedstorage.item.PatternItem;
import com.refinedmods.refinedstorage.tile.CrafterTile;

import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.*;

import net.minecraft.block.Block;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraft.fluid.Fluids;
import net.minecraft.util.Direction;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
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

    static net.minecraftforge.common.util.FakePlayer owner;
    static com.refinedmods.refinedstorage.api.autocrafting.task.ICraftingTask beforeFluidReload;

    // Use Forge's EntityPlaceEvent path, as an actual player placement does.
    static TileEntity place(ServerWorld level, BlockPos target, String path, net.minecraft.util.Direction face) {
        ItemStack held = new ItemStack(Registry.ITEM.get(new ResourceLocation("refinedstorage", path)));
        owner.setItemInHand(net.minecraft.util.Hand.MAIN_HAND, held);
        BlockPos support = target.relative(face.getOpposite());
        net.minecraft.util.math.BlockRayTraceResult hit = new net.minecraft.util.math.BlockRayTraceResult(
                net.minecraft.util.math.vector.Vector3d.atCenterOf(support), face, support, false);
        check(held.useOn(new net.minecraft.item.ItemUseContext(owner, net.minecraft.util.Hand.MAIN_HAND, hit))
                .consumesAction() && !level.isEmptyBlock(target), "Failed placement " + path);
        return level.getBlockEntity(target);
    }

    static TileEntity oldDrive;
    static ItemStack savedDisk;
    static Task keyJob, keyWork, keyGlass, wrongGlass, keyFluid;
    static Task task(String id, String output) {
        return task(id,output,null);
    }

    static Task task(String id, String output, ResourceLocation key) {
        Task task = TaskType.createTask(quest, id);
        task.id = file.newID();
        CompoundNBT config = new CompoundNBT();
        config.putLong("count", 128);
        if (key != null) config.putString("recipe",key.toString());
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


    private static final TileEntity[] chestNetworks = new TileEntity[3];
    private static final TileEntity[] interfaces = new TileEntity[2];

    private static final TileEntity[] createViews = new TileEntity[2];

    static void largeInventory(ServerWorld level) throws Exception {
        // Keep the ordinary two-adapter run independent of optional mods.
        BlockPos tankBase = level.getSharedSpawnPos().above(136).north(9);
        if (net.minecraftforge.fml.ModList.get().isLoaded("create")) {
            if (tick == 1) {
                block(level, tankBase, "create:fluid_tank");
                block(level, tankBase.above(), "create:fluid_tank");
                createViews[0] = connect(level, tankBase.west(), Direction.EAST, true);
                createViews[1] = connect(level, tankBase.above().east(), Direction.WEST, true);
            } else if (tick == 310) {
                net.minecraftforge.fluids.capability.IFluidHandler lower = level.getBlockEntity(tankBase)
                        .getCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, Direction.WEST).orElseThrow(AssertionError::new);
                net.minecraftforge.fluids.capability.IFluidHandler upper = level.getBlockEntity(tankBase.above())
                        .getCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, Direction.EAST).orElseThrow(AssertionError::new);
                check(lower.fill(new FluidStack(Fluids.WATER, 500), FluidAction.EXECUTE) == 500
                        && upper.getFluidInTank(0).getAmount() == 500, "Create shared tank");
            }
        }
        if (tick == 1) {
            BlockPos origin = level.getSharedSpawnPos().above(100).east(5);
            net.minecraft.block.BlockState chest = net.minecraft.block.Blocks.CHEST.defaultBlockState()
                    .setValue(net.minecraft.block.ChestBlock.FACING, Direction.NORTH);
            net.minecraft.block.BlockState left = chest.setValue(net.minecraft.block.ChestBlock.TYPE,
                    net.minecraft.state.properties.ChestType.LEFT);
            Direction side = net.minecraft.block.ChestBlock.getConnectedDirection(left);
            for (int i = 0; i < 2; i++) {
                BlockPos start = origin.above(i * 5);
                level.setBlockAndUpdate(start, left);
                level.setBlockAndUpdate(start.relative(side), chest.setValue(net.minecraft.block.ChestBlock.TYPE,
                        net.minecraft.state.properties.ChestType.RIGHT));
                ((net.minecraft.inventory.IInventory)level.getBlockEntity(start)).setItem(0, new ItemStack(Items.BREAD,32));
                chestNetworks[2*i] = connect(level, start.relative(side.getOpposite()), side, false);
                if (i == 0) chestNetworks[1] = connect(level, start.relative(side,2), side.getOpposite(), false);
            }
            for (int i = 0; i < 2; i++) {
                BlockPos pos = origin.above(10).east(i*5);
                block(level,pos,i == 0 ? "appliedenergistics2:interface" : "refinedstorage:interface");
                interfaces[i] = connect(level, pos.west(), Direction.EAST, false);
            }
        }
        if (tick != 310 && tick != 320) return;
        Class<?> links = Class.forName("dev.nstut.questweft.Bindings");
        java.lang.reflect.Method of = links.getDeclaredMethod("of", net.minecraft.server.MinecraftServer.class);
        java.lang.reflect.Method bind = links.getDeclaredMethod("bind", UUID.class, TileEntity.class);
        java.lang.reflect.Method add = links.getDeclaredMethod("add", UUID.class, TileEntity.class);
        of.setAccessible(true);
        bind.setAccessible(true);
        add.setAccessible(true);
        Object registry = of.invoke(null, level.getServer());
        TeamData linked = file.getData(new UUID(16, 71));
        int index = tick == 310 ? 1 : 2;
        check((boolean)bind.invoke(registry, linked.uuid, chestNetworks[0])
                && (boolean)add.invoke(registry, linked.uuid, chestNetworks[index]), "Double chest links");
        measure.invoke(stocks[0], linked, level.getServer());
        measure.invoke(targets, linked, level.getServer());
        java.lang.reflect.Field field = Class.forName("dev.nstut.questweft.MeasurementTask").getDeclaredField("probe");
        field.setAccessible(true);
        Metrics.Probe stock = (Metrics.Probe)field.get(stocks[0]);
        long left = stock.read(chestNetworks[0], "minecraft:bread");
        long right = stock.read(chestNetworks[index], "minecraft:bread");
        System.out.println("RS_CHEST tick=" + tick + " left=" + left + " right=" + right
                + " sum=" + linked.getProgress(stocks[0]) + " targets=" + linked.getProgress(targets));
        check(left == 32 && right == 32 && linked.getProgress(stocks[0]) == (index == 1 ? 0 : 64)
                && linked.getProgress(targets) == index, "Double chest overlap");
        if (tick == 320) {
            if (createViews[0] != null) {
                Metrics.Probe fluid = (Metrics.Probe)field.get(stocks[1]);
                for (TileEntity endpoint : createViews) {
                    Metrics.Result<Long> result = Metrics.inspect(() -> fluid.read(endpoint, "minecraft:water"));
                    check(result.value() < 0 && result.reason() == Metrics.Failure.STRUCTURE, "Shared tank stock");
                }
                System.out.println("RS_CREATE_TANK inserted=500 upper=500 lowerBus=unavailable upperBus=unavailable");
            }
            for (TileEntity endpoint : interfaces) {
                Metrics.Result<Long> result = Metrics.inspect(() -> stock.read(endpoint, "minecraft:bread"));
                check(result.value() < 0 && result.reason() == Metrics.Failure.STRUCTURE, "Network bridge stock");
            }
            System.out.println("RS_BRIDGE ae=unavailable rs=unavailable");
        }
    }

    private static final TileEntity[][] sources = new TileEntity[2][3];
    private static final Task[] stocks = new Task[2];
    private static final TeamData[] stockTeams = new TeamData[2];
    private static Task targets;

    static TileEntity connect(ServerWorld level, BlockPos pos, Direction face, boolean fluid) {
        TileEntity power = block(level, pos.below(2), "refinedstorage:creative_controller");
        block(level, pos.below(), "refinedstorage:cable");
        level.setBlockAndUpdate(pos, Registry.BLOCK.get(new ResourceLocation("refinedstorage:external_storage"))
                .defaultBlockState().setValue(com.refinedmods.refinedstorage.block.BlockDirection.ANY.getProperty(), face));
        if (fluid) ((com.refinedmods.refinedstorage.tile.ExternalStorageTile)level.getBlockEntity(pos)).getNode()
                .setType(com.refinedmods.refinedstorage.tile.config.IType.FLUIDS);
        return power;
    }

    // Two independent networks see opposite faces of one barrel. A third sees an identical private barrel.
    static void linkedSums(ServerWorld level) throws Exception {
        BlockPos shared = level.getSharedSpawnPos().above(64).east(5);
        if (tick == 1) {
            for (int k = 0; k < 2; k++) {
                BlockPos common = shared.above(k * 6);
                BlockPos separate = common.east(6);
                for (BlockPos pos : new BlockPos[]{common, separate}) {
                    if (k == 0) ((net.minecraft.inventory.IInventory)block(level, pos, "minecraft:barrel"))
                            .setItem(0, new ItemStack(Items.BREAD, 32));
                    else tank(level, pos).fill(new FluidStack(Fluids.WATER, 500), FluidAction.EXECUTE);
                }
                sources[k][0] = connect(level, common.west(), Direction.EAST, k == 1);
                sources[k][1] = connect(level, common.east(), Direction.WEST, k == 1);
                sources[k][2] = connect(level, separate.west(), Direction.EAST, k == 1);
                stockTeams[k] = file.getData(new UUID(16, 62 + k));
                stocks[k] = sumTask(k == 0 ? "item_stock" : "fluid_stock", k == 0 ? "minecraft:bread" : "minecraft:water");
            }
            targets = sumTask("external_targets", "");
            file.refreshIDMap();
        }
        if (tick == 330) level.removeBlock(shared.west().below(), false);
        if (tick == 410) place(level, shared.west().below(), "cable", Direction.UP);
        if (tick != 240 && tick != 260 && tick != 280 && tick != 300 && tick != 390 && tick != 500) return;
        Class<?> links = Class.forName("dev.nstut.questweft.Bindings");
        java.lang.reflect.Method of = links.getDeclaredMethod("of", net.minecraft.server.MinecraftServer.class);
        java.lang.reflect.Method bind = links.getDeclaredMethod("bind", UUID.class, TileEntity.class);
        java.lang.reflect.Method add = links.getDeclaredMethod("add", UUID.class, TileEntity.class);
        of.setAccessible(true);
        bind.setAccessible(true);
        add.setAccessible(true);
        Object registry = of.invoke(null, level.getServer());
        for (int k = 0; k < 2; k++) {
            if (tick >= 390 && k == 1) continue;
            TileEntity[] group = sources[k];
            TeamData ownerTeam = stockTeams[k];
            if (tick <= 300) {
                int first = tick == 280 ? 1 : 0;
                int second = tick == 260 ? 2 : 1 - first;
                check((boolean)bind.invoke(registry, ownerTeam.uuid, group[first])
                        && (boolean)add.invoke(registry, ownerTeam.uuid, group[second])
                        && !(boolean)add.invoke(registry, rival.uuid, group[first]), "Link pair");
            }
            measure.invoke(stocks[k], ownerTeam, level.getServer());
            measure.invoke(stocks[k], rival, level.getServer());
            measure.invoke(targets, ownerTeam, level.getServer());
            java.lang.reflect.Field field = Class.forName("dev.nstut.questweft.MeasurementTask").getDeclaredField("probe");
            field.setAccessible(true);
            Metrics.MultiProbe probe = (Metrics.MultiProbe)field.get(stocks[k]);
            String filter = k == 0 ? "minecraft:bread" : "minecraft:water";
            long left = probe.read(group[0], filter), right = probe.read(group[1], filter);
            long sum = ownerTeam.getProgress(stocks[k]);
            long unique = ownerTeam.getProgress(targets);
            System.out.println("RS_SUM tick=" + tick + " filter=" + filter + " left=" + left + " right=" + right
                    + " sum=" + sum + " targets=" + unique + " rival=" + rival.getProgress(stocks[k]));
            long unit = k == 0 ? 32 : 500;
            if (tick == 390) {
                check(left == 0 && right == unit && sum == unit && unique == 1, "Disconnected bus");
            } else {
                check(left == unit && right == unit && sum == (tick == 260 ? unit * 2 : 0)
                        && unique == (tick == 260 ? 2 : 1), "Shared storage alias");
            }
            check(rival.getProgress(stocks[k]) == 0, "Rival stock");
        }
    }

    static Task sumTask(String kind, String filter) {
        Task task = TaskType.createTask(quest, "questweft_refined_storage:" + kind);
        task.id = file.newID();
        CompoundNBT tag = new CompoundNBT();
        tag.putString("filter", filter);
        tag.putString("scope", "LINKED");
        tag.putString("aggregation", "SUM");
        tag.putLong("threshold", 2048);
        task.readData(tag);
        task.onCreated();
        return task;
    }

    private static Task availability;
    private static TileEntity original;

    static void observeChunk(ServerWorld level) throws Exception {
        final int chunk = 110;
        BlockPos pos = new BlockPos(chunk * 16 + 6, 24, chunk * 16 + 6);
        if (tick == 250 || tick == 570) {
            level.setChunkForced(chunk, chunk, true);
            level.getChunk(chunk, chunk);
        }
        if (tick == 280) {
            original = block(level, pos, "refinedstorage:creative_controller");
            block(level, pos.east(), "refinedstorage:cable");
            Class<?> links = Class.forName("dev.nstut.questweft.Bindings");
            java.lang.reflect.Method of = links.getDeclaredMethod("of", net.minecraft.server.MinecraftServer.class);
            java.lang.reflect.Method bind = links.getDeclaredMethod("bind", UUID.class, TileEntity.class);
            of.setAccessible(true);
            bind.setAccessible(true);
            check((boolean)bind.invoke(of.invoke(null, level.getServer()), observer.uuid, original), "Remote link");
            availability = TaskType.createTask(quest, "questweft_refined_storage:online");
            availability.id = file.newID();
            CompoundNBT tag = new CompoundNBT();
            tag.putLong("threshold", 1);
            tag.putInt("duration", 300);
            tag.putString("scope", "LINKED");
            availability.readData(tag);
            availability.onCreated();
            file.refreshIDMap();
        }
        if (tick >= 340 && tick <= 710) {
            measure.invoke(availability, observer, level.getServer());
            measure.invoke(availability, rival, level.getServer());
        }
        if (tick == 399 || tick == 560 || tick == 710) {
            boolean loaded = level.getChunkSource().getChunkNow(chunk, chunk) != null;
            long progress = observer.getProgress(availability);
            System.out.println("RS_CHUNK tick=" + tick + " loaded=" + loaded + " progress=" + progress
                    + " rival=" + rival.getProgress(availability));
            check(loaded == (tick != 560) && rival.getProgress(availability) == 0, "Chunk load state");
            check(tick == 560 ? progress == 0 : progress >= 40, "Chunk uptime");
            if (tick != 399) check(Metrics.identity(new ResourceLocation("questweft_refined_storage:online"), original) == null,
                    "Loaded a stale endpoint");
            if (tick == 710) check(level.getBlockEntity(pos) != original, "Expected newly loaded tile");
        }
        if (tick == 400 || tick == 710) level.setChunkForced(chunk, chunk, false);
    }

    private static BlockPos sharedTarget;
    private static TeamData observer, rival;
    private static Task uptime;
    private static java.lang.reflect.Method measure;

    // Exercise real Core sampling on every server tick for two deterministic teams.
    static void observeSharedTarget(ServerWorld level) throws Exception {
        if (tick == 100) {
            observer = file.getData(new UUID(16, 51));
            rival = file.getData(new UUID(16, 52));
            Class<?> links = Class.forName("dev.nstut.questweft.Bindings");
            java.lang.reflect.Method of = links.getDeclaredMethod("of", net.minecraft.server.MinecraftServer.class);
            java.lang.reflect.Method bind = links.getDeclaredMethod("bind", UUID.class, TileEntity.class);
            of.setAccessible(true);
            bind.setAccessible(true);
            Object registry = of.invoke(null, level.getServer());
            check((boolean)bind.invoke(registry, observer.uuid, extControl)
                    && !(boolean)bind.invoke(registry, rival.uuid, extControl), "External link ownership");
            uptime = TaskType.createTask(quest, "questweft_refined_storage:external_targets");
            uptime.id = file.newID();
            CompoundNBT tag = new CompoundNBT();
            tag.putLong("threshold", 1);
            tag.putInt("duration", 200);
            tag.putString("scope", "LINKED");
            uptime.readData(tag);
            uptime.onCreated();
            file.refreshIDMap();
            measure = uptime.getClass().getDeclaredMethod("measure", TeamData.class, net.minecraft.server.MinecraftServer.class);
            measure.setAccessible(true);
        }
        if (tick < 100 || tick > 225) return;
        measure.invoke(uptime, observer, level.getServer());
        measure.invoke(uptime, rival, level.getServer());
        if (tick == 139 || tick == 160 || tick == 225) {
            System.out.println("RS_UPTIME tick=" + tick + " progress=" + observer.getProgress(uptime)
                    + " rival=" + rival.getProgress(uptime));
            check(observer.getProgress(uptime) == (tick == 160 ? 0 : 40) && rival.getProgress(uptime) == 0,
                    "External uptime");
        }
    }

    // Both dedicated fixtures address the same barrel from different pairs of faces.
    static void externalTargets(ServerWorld level) throws Exception {
        if (tick == 1) {
            sharedTarget = level.getSharedSpawnPos().above(24).east(5);
            block(level, sharedTarget, "minecraft:barrel");
            extControl = (com.refinedmods.refinedstorage.tile.ControllerTile)
                    block(level,sharedTarget.below(),"refinedstorage:creative_controller");
            for (net.minecraft.util.Direction side : new net.minecraft.util.Direction[]{
                    net.minecraft.util.Direction.NORTH,net.minecraft.util.Direction.SOUTH}) {
                BlockPos pos = sharedTarget.relative(side);
                block(level,pos.below(),"refinedstorage:cable");
                level.setBlockAndUpdate(pos, Registry.BLOCK.get(new ResourceLocation("refinedstorage:external_storage"))
                        .defaultBlockState().setValue(com.refinedmods.refinedstorage.block.BlockDirection.ANY.getProperty(),
                                side.getOpposite()));
            }
        }
        if (tick == 100 || tick == 160 || tick == 210) {
            com.refinedmods.refinedstorage.api.network.INetwork net = extControl.getNetwork();
            long buses = net.getNodeGraph().all().stream().map(entry -> entry.getNode()).filter(node ->
                    node.isActive() && node instanceof com.refinedmods.refinedstorage.apiimpl.network.node.ExternalStorageNetworkNode).count();
            long targets = LegacyMetrics.externalTargets(net);
            System.out.println("RS_TARGETS tick="+tick+" buses="+buses+" targets="+targets);
            if (tick == 100 || tick == 210) {
                java.lang.reflect.Field field = Class.forName("dev.nstut.questweft.MeasurementTask").getDeclaredField("probe");
                field.setAccessible(true);
                Metrics.Probe stock = (Metrics.Probe)field.get(TaskType.createTask(quest,"questweft_refined_storage:item_stock"));
                Metrics.Result<Long> result = Metrics.inspect(() -> stock.read(extControl,"minecraft:diamond"));
                check(result.value() < 0 && result.reason() == Metrics.Failure.STRUCTURE, "Aliased stock reading");
                System.out.println("RS_AMBIGUOUS tick="+tick+" item_stock=unavailable");
            }
            check(buses == 2 && targets == (tick == 160 ? 0 : 1), "RS alias");
        }
    }
    static com.refinedmods.refinedstorage.tile.ControllerTile extControl;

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
            origin = base;
            com.refinedmods.refinedstorage.tile.ControllerTile controller =
                    (com.refinedmods.refinedstorage.tile.ControllerTile) block(level, base, "refinedstorage:controller");
            controller.getNetwork().getEnergyStorage().receiveEnergy(100000, false);
            block(level, base.below(), "refinedstorage:64k_fluid_storage_block");
            block(level, base.west(2), "refinedstorage:cable");
            installDisk(level, base.west(4), 7);
            installDisk(level, base.west(3), 8);
            placeRsFaces(level, base);
            isolated = block(level, base.above(4), "refinedstorage:crafter");
            crafter = (CrafterTile) block(level, base.east(), "refinedstorage:crafter");
            crafter.getNode().getPatternInventory().setStackInSlot(0, pattern(Items.IRON_BLOCK));
            crafter.getNode().getPatternInventory().setStackInSlot(1, pattern(Items.IRON_INGOT));
            BlockPos destination = crafter.getBlockPos().relative(crafter.getNode().getDirection());
            check(level.isEmptyBlock(destination), "Crafter needs an empty output face");
            external = (net.minecraft.inventory.IInventory) block(level, destination, "minecraft:barrel");
            for (int i = 0; i < 2; i++) {
                ItemStack pattern = pattern(i == 0 ? Items.SAND : Items.COBBLESTONE);
                PatternItem.setProcessing(pattern, true);
                if (i == 0) PatternItem.setOutputSlot(pattern, 0, new ItemStack(Items.GLASS));
                else PatternItem.setFluidOutputSlot(pattern, 0, new FluidStack(Fluids.LAVA, 1000));
                crafter.getNode().getPatternInventory().setStackInSlot(2 + i, pattern);
            }
            ResourceLocation mapped = PatternKey.of(crafter.getNode().getPatternInventory().getStackInSlot(1));
            ResourceLocation glass = PatternKey.of(crafter.getNode().getPatternInventory().getStackInSlot(2));
            ResourceLocation lava = PatternKey.of(crafter.getNode().getPatternInventory().getStackInSlot(3));
            check(mapped != null && glass != null && lava != null && !glass.equals(lava), "Pattern keys");
            keyJob = task("questweft_refined_storage:completed_job","iron_nugget",mapped);
            keyWork = task("questweft_refined_storage:internal_craft","iron_nugget",mapped);
            keyGlass = task("questweft_refined_storage:processing_job","glass",glass);
            wrongGlass = task("questweft_refined_storage:processing_job","glass",lava);
            keyFluid = task("questweft_refined_storage:fluid_job","lava",lava);
            owner = new net.minecraftforge.common.util.FakePlayer(level,
                    new com.mojang.authlib.GameProfile(UUID.nameUUIDFromBytes(
                            "OfflinePlayer:PatternAuthor".getBytes(java.nio.charset.StandardCharsets.UTF_8)), "PatternAuthor"));
            check(level.getServer().getCommands().performCommand(owner.createCommandSourceStack(),
                    "questweft pattern")==0, "Empty hand pattern key");
            owner.setItemInHand(net.minecraft.util.Hand.MAIN_HAND, crafter.getNode().getPatternInventory().getStackInSlot(2).copy());
            check(level.getServer().getCommands().performCommand(owner.createCommandSourceStack(),
                    "questweft pattern")==1 && glass.equals(PatternKey.of(owner.getMainHandItem())), "Pattern command");
            System.out.println("RS_PATTERN_COMMAND empty=0 encoded=1");
            System.out.println("RS_KEYS nugget="+mapped+" glass="+glass+" lava="+lava);
            externalJob = task("questweft_refined_storage:processing_job", "glass");
            fluidJob = task("questweft_refined_storage:fluid_job", "lava");
            glassInternal = task("questweft_refined_storage:internal_craft", "glass");
            rs = bind(level, crafter);
            unbound = file.getData(new UUID(16, 4));
            job = task("questweft_refined_storage:completed_job", "iron_nugget");
            intermediate = task("questweft_refined_storage:completed_job", "iron_ingot");
            work = task("questweft_refined_storage:internal_craft", "iron_nugget");
            file.refreshIDMap();
        }
        if (Boolean.getBoolean("questweft.verifyExample")) {
            externalTargets(level);
            observeSharedTarget(level);
            observeChunk(level);
            linkedSums(level);
            largeInventory(level);
        }
        checkRsFaces(level);
        if (tick == 120 || tick == 140 || tick == 155 || tick == 175) {
            com.refinedmods.refinedstorage.api.network.INetwork net = crafter.getNode().getNetwork();
            if (tick == 120) energy = net.getEnergyStorage().getEnergyStored();
            if (tick == 140) {
                long use = Traffic.energyRead(net);
                System.out.println("RS_ENERGY actual=" + use + " controller=" + (energy - net.getEnergyStorage().getEnergyStored()));
                check(use > 0 && use == energy - net.getEnergyStorage().getEnergyStored(), "Energy usage");
                level.removeBlock(origin.west(2), false);
            } else {
                String filter = "refinedstorage:1k_storage_disk";
                long drives = LegacyMetrics.networkDisks(net, filter, "disks");
                System.out.println("RS_DISKS tick=" + tick + " connected=" + drives);
                check(drives == (tick == 155 ? 0 : 2), "Disk topology");
                if (tick == 120) {
                    com.refinedmods.refinedstorage.tile.DiskDriveTile drive =
                            (com.refinedmods.refinedstorage.tile.DiskDriveTile)level.getBlockEntity(origin.west(4));
                    net.minecraftforge.items.IItemHandler slots = drive.getNode().getDisks();
                    check(slots.insertItem(1, slots.getStackInSlot(0).copy(), false).isEmpty(), "Copied disk");
                    check(LegacyMetrics.networkDisks(net,filter,"disks")==2
                            && LegacyMetrics.networkDisks(net,filter,"disk_capacity")==2000, "Duplicate UUID counted");
                    check(LegacyMetrics.networkDisks(net, filter+"{tier:7}", "disks")==1
                            && LegacyMetrics.networkDisks(net, filter+"{tier:9}", "disks")==0, "NBT");
                    for (String bad : new String[]{"minecraft:stone","questweft:missing","BAD:ITEM",filter+"{tier:"}) {
                        Metrics.Result<Long> result = Metrics.inspect(() -> LegacyMetrics.networkDisks(net,bad,"disks"));
                        check(result.value() < 0 && result.reason()==Metrics.Failure.FILTER, "Disk filter "+bad);
                    }
                    java.lang.reflect.Field field = Class.forName("dev.nstut.questweft.MeasurementTask").getDeclaredField("probe");
                    field.setAccessible(true);
                    Metrics.Probe stock = (Metrics.Probe)field.get(TaskType.createTask(quest,"questweft_refined_storage:item_stock"));
                    Metrics.Result<Long> ambiguous = Metrics.inspect(() -> stock.read(crafter,"minecraft:diamond"));
                    check(ambiguous.value() < 0 && ambiguous.reason()==Metrics.Failure.STRUCTURE, "Duplicate disk stock");
                    check(!slots.extractItem(1,1,false).isEmpty(), "Duplicate removal");
                    System.out.println("RS_ALIAS slots=3 unique=2 capacity=2000 matched=1 mismatch=0 invalid=4");
                }
                if (tick == 155) {
                    place(level, origin.west(2), "cable", Direction.WEST);
                    System.out.println("RS_PLACE cable=useOn");
                }
            }
        }
        if (tick == 350) {
            oldDrive = level.getBlockEntity(origin.west(4));
            savedDisk = ((com.refinedmods.refinedstorage.tile.DiskDriveTile)oldDrive).getNode()
                    .getDisks().extractItem(0,1,false);
            check(!savedDisk.isEmpty(), "Missing disk");
            level.removeBlock(origin.west(4),false);
        }
        if (tick == 385) {
            com.refinedmods.refinedstorage.tile.DiskDriveTile replacement =
                    (com.refinedmods.refinedstorage.tile.DiskDriveTile)place(level,origin.west(4),"disk_drive",net.minecraft.util.Direction.WEST);
            check(replacement.getNode().getDisks().insertItem(0,savedDisk,false).isEmpty(), "Reinsert disk");

        }
        if (tick == 379 || tick == 415) {
            ResourceLocation online = new ResourceLocation("questweft_refined_storage:online");
            check(Metrics.identity(online,oldDrive)==null, "Detached drive resolves to new node");
            long total = LegacyMetrics.networkDisks(crafter.getNode().getNetwork(),"refinedstorage:1k_storage_disk","disks");
            check(total == (tick == 379 ? 1 : 2), "Drive replacement "+total);
            System.out.println("RS_REPLACE tick="+tick+" disks="+total+" detached=unavailable");
        }
        if (tick == 220) {
            placeRsFaces(level, origin);
            sourceTank = tank(level, origin.north().above());
            sinkTank = tank(level, origin.south().above());
            ingest.getNode().setType(com.refinedmods.refinedstorage.tile.config.IType.FLUIDS);
            eject.getNode().setType(com.refinedmods.refinedstorage.tile.config.IType.FLUIDS);
            crafter.getNode().getNetwork().getNodeGraph().invalidate(Action.PERFORM, level, origin);
            eject.getNode().getFluidFilters().setFluid(0, new FluidStack(Fluids.WATER, 1000));
        }
        if (tick == 290) moveFluid(
                () -> { for (int i = 0; i < 128; i++) ingest.getNode().update(); },
                () -> { for (int i = 0; i < 128; i++) eject.getNode().update(); });
        if (tick == 292 || tick == 312) {
            com.refinedmods.refinedstorage.api.network.INetwork net = crafter.getNode().getNetwork();
            long in = Traffic.fluidRead(net, true), out = Traffic.fluidRead(net, false);
            System.out.println("RS_FLUID tick=" + tick + " input=" + in + " output=" + out);
            check(in == (tick == 292 ? 1300 : 0) && in == out && Traffic.read(net, true) == 0, "Fluid totals");
        }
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
        }
        if (tick >= 425 && tick <= 600) {
            com.refinedmods.refinedstorage.api.network.INetwork net = crafter.getNode().getNetwork();
            com.refinedmods.refinedstorage.api.autocrafting.ICraftingManager manager = net.getCraftingManager();
            if (tick == 425) {
                check(net.insertItem(new ItemStack(Items.SAND), 1, Action.PERFORM).isEmpty(), "Sand rejected");
                check(manager.request(crafter, new ItemStack(Items.GLASS), 1) != null, "External job rejected");
            }
            if (!glassSent && external.getItem(0).getItem() == Items.SAND) {
                check(rs.getProgress(externalJob) == 0, "Order credited at dispatch");
                external.removeItem(0, 1);
                check(net.insertItemTracked(new ItemStack(Items.GLASS), 1).isEmpty(), "Glass rejected");
                glassSent = true;
            }
            if (tick == 505) {
                check(glassSent && rs.getProgress(externalJob) == 1 && rs.getProgress(glassInternal) == 0,
                        "External pattern attribution");
                System.out.println("RS_EXTERNAL supplied=1 job=1 manufactured=0");
                check(net.insertItem(new ItemStack(Items.COBBLESTONE), 1, Action.PERFORM).isEmpty(), "Stone rejected");
                check(manager.request(crafter, new FluidStack(Fluids.LAVA, 1000), 1000) != null, "Fluid job rejected");
            }
            if (!lavaSent && external.getItem(0).getItem() == Items.COBBLESTONE) {
                external.removeItem(0, 1);
                check(net.insertFluidTracked(new FluidStack(Fluids.LAVA, 400), 400).isEmpty(), "Partial lava rejected");
                lavaSent = true;
                beforeFluidReload = manager.getTasks().iterator().next();
                manager.readFromNbt(manager.writeToNbt(new CompoundNBT()));
                finishLava = tick + 20;
            }
            if (tick == finishLava) {
                check(manager.getTasks().size() == 1 && manager.getTask(beforeFluidReload.getId()) != null
                        && manager.getTask(beforeFluidReload.getId()) != beforeFluidReload, "Waiting fluid task restore");
                check(rs.getProgress(fluidJob) == 0, "Partial fluid credited");
                System.out.println("RS_FLUID_RELOAD partial=400 jobs=0 restored=1");
                check(net.insertFluidTracked(new FluidStack(Fluids.LAVA, 600), 600).isEmpty(), "Lava retry rejected");
            }
        }
        if (tick == 600) {
            com.refinedmods.refinedstorage.api.network.INetwork net = crafter.getNode().getNetwork();
            check(net.insertItem(new ItemStack(Items.SAND), 1, Action.PERFORM).isEmpty(), "Replacement sand");
            check(net.getCraftingManager().request(crafter, new ItemStack(Items.GLASS), 1) != null, "Replacement request");
        }
        if (tick == 660) {
            check(external.getItem(0).getItem() == Items.SAND
                    && !crafter.getNode().getNetwork().getCraftingManager().getTasks().isEmpty(), "No waiting request");
            level.removeBlock(crafter.getBlockPos(), false);
            place(level, crafter.getBlockPos(), "crafter", net.minecraft.util.Direction.EAST);
        }
        if (tick == 690) {
            CrafterTile replacement = (CrafterTile)level.getBlockEntity(crafter.getBlockPos());
            check(replacement.getNode().getNetwork() != null, "Replacement crafter did not join network");
            check(replacement.getNode().getNetwork().insertItemTracked(new ItemStack(Items.GLASS), 1).isEmpty(),
                    "Late glass rejected");
            System.out.println("RS_LATE_GLASS inserted=1 network=active");
        }
        if (tick == 725) {
            ResourceLocation online = new ResourceLocation("questweft_refined_storage:online");
            check(Metrics.identity(online, crafter) == null
                    && Metrics.identity(online, level.getBlockEntity(crafter.getBlockPos())) != null,
                    "Replacement endpoint identity");
            System.out.println("RS_CRAFTER dispatched=1 detached=unavailable additionalJobs="
                    + (rs.getProgress(externalJob) - 1));
            check(lavaSent && rs.getProgress(fluidJob) == 1 && rs.getProgress(externalJob) == 1
                    && unbound.getProgress(externalJob) == 0 && unbound.getProgress(fluidJob) == 0,
                    "External or fluid credit");
            System.out.println("RS_FLUID_JOB supplied=400+600 job=1 other=0");
            System.out.println("RS_MATCHED job="+rs.getProgress(keyJob)+" work="+rs.getProgress(keyWork)
                    +" glass="+rs.getProgress(keyGlass)+" wrong="+rs.getProgress(wrongGlass)+" lava="+rs.getProgress(keyFluid));
            check(rs.getProgress(keyJob)==1 && rs.getProgress(keyWork)==9+partial && rs.getProgress(keyGlass)==1
                    && rs.getProgress(wrongGlass)==0 && rs.getProgress(keyFluid)==1, "Pattern attribution");
            System.out.println("QUESTWEFT_REFINED_STORAGE_16_OK");
            if (Boolean.getBoolean("questweft.verifyExample")) {
                verifyExample(0x0000000000B21611L, "internal_craft", 9, rs, unbound);
                verifyExample(0x0000000000B21612L, "completed_job", 1, rs, unbound);
                verifyExample(0x0000000000B21613L, "processing_job", 1, rs, unbound);
                verifyExample(0x0000000000B21614L, "fluid_job", 1, rs, unbound);
            }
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

    static void verifyExample(long id, String type, int count, TeamData owner, TeamData other) {
        Task loaded = file.getTask(id);
        check(loaded != null && loaded.getType().id.equals(new ResourceLocation(LegacyMetrics.ID, type)),
                "Missing imported task " + type);
        check(owner.getProgress(loaded) == count && owner.isCompleted(loaded)
                && other.getProgress(loaded) == 0, "Imported task credit " + type + " " + owner.getProgress(loaded));
        System.out.println("EXAMPLE " + loaded.getCodeString() + " " + type + " progress=" + count + " other=0");
    }

    static final class Tank extends net.minecraft.tileentity.BarrelTileEntity {
        final FluidTank fluid = new FluidTank(1000);
        final LazyOptional<FluidTank> access = LazyOptional.of(() -> fluid);

        @Override public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction face) {
            if (cap == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY) return access.cast();
            return super.getCapability(cap, face);
        }
    }

    static FluidTank sourceTank, sinkTank;
    static FluidTank tank(ServerWorld level, BlockPos pos) {
        block(level, pos, "minecraft:barrel");
        level.removeBlockEntity(pos);
        Tank holder = new Tank();
        level.setBlockEntity(pos, holder);
        return holder.fluid;
    }

    static void moveFluid(Runnable pull, Runnable send) {
        sourceTank.fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE);
        sinkTank.fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE);
        pull.run();
        check(sourceTank.isEmpty(), "Fluid import " + sourceTank.getFluidAmount());
        send.run();
        check(sinkTank.getFluidAmount() == 1000, "Full destination");
        sinkTank.drain(200, FluidAction.EXECUTE);
        send.run();
        check(sinkTank.getFluidAmount() == 1000, "Partial fluid export " + sinkTank.getFluidAmount());
        sinkTank.drain(1000, FluidAction.EXECUTE);
        send.run();
        check(sinkTank.getFluidAmount() == 800, "Retry fluid export " + sinkTank.getFluidAmount());
        sourceTank.fill(sinkTank.drain(300, FluidAction.EXECUTE), FluidAction.EXECUTE);
        pull.run();
        send.run();
        check(sinkTank.getFluidAmount() == 800 && sourceTank.isEmpty(), "Fluid circulation");
    }

    static Task externalJob, fluidJob, glassInternal;
    static net.minecraft.inventory.IInventory external;
    static boolean glassSent, lavaSent;
    static int finishLava;
    static BlockPos origin;
    static int energy;
    static void installDisk(ServerWorld level, BlockPos pos, int index) {
        com.refinedmods.refinedstorage.tile.DiskDriveTile drive =
                (com.refinedmods.refinedstorage.tile.DiskDriveTile) block(level, pos, "refinedstorage:disk_drive");
        ItemStack stack = new ItemStack(Registry.ITEM.get(new ResourceLocation("refinedstorage:1k_storage_disk")));
        com.refinedmods.refinedstorage.item.StorageDiskItem item = (com.refinedmods.refinedstorage.item.StorageDiskItem) stack.getItem();
        com.refinedmods.refinedstorage.api.IRSAPI api = com.refinedmods.refinedstorage.apiimpl.API.instance();
        UUID id = new UUID(16, index);
        api.getStorageDiskManager(level).set(id, api.createDefaultItemDisk(level, item.getCapacity(stack), null));
        item.setId(stack, id);
        stack.getOrCreateTag().putInt("tier",index);
        check(drive.getNode().getDisks().insertItem(0, stack, false).isEmpty(), "Disk rejected");
    }
}
