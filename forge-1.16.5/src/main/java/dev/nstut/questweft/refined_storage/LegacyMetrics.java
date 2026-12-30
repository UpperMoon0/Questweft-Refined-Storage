package dev.nstut.questweft.refined_storage;

import com.refinedmods.refinedstorage.apiimpl.network.node.diskdrive.DiskDriveNetworkNode;
import com.refinedmods.refinedstorage.api.storage.disk.IStorageDisk;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;
import dev.nstut.questweft.api.Metrics;
import dev.nstut.questweft.api.Metrics.Failure;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import com.refinedmods.refinedstorage.apiimpl.API;
import com.refinedmods.refinedstorage.api.network.INetwork;
import com.refinedmods.refinedstorage.api.network.node.INetworkNode;
import com.refinedmods.refinedstorage.api.network.node.INetworkNodeProxy;
import net.minecraft.world.server.ServerWorld;

@Mod(LegacyMetrics.ID)
public final class LegacyMetrics {
    static final String ID = "questweft_refined_storage";

    public LegacyMetrics() {
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::setup);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(PatternKey::commands);
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(LegacyMetrics::register);
    }

    private static void register() {
        ProviderRules.register();
        dev.nstut.questweft.api.Processing.register(ID + ":internal_craft", "minecraft:item/quartz");
        dev.nstut.questweft.api.Processing.register(ID + ":completed_job", "minecraft:item/quartz");
        dev.nstut.questweft.api.Processing.register(ID + ":processing_job", "minecraft:item/quartz");
        dev.nstut.questweft.api.Processing.register(ID + ":fluid_job", "minecraft:item/quartz");
        Metrics.register(ID + ":item_stock", "minecraft:item/iron_ingot", (Metrics.MultiProbe)(tile, filter, seen) -> {
            INetwork net = network(tile);
            if (net == null) return -1;
            if (!StockFilter.item(filter)) return Metrics.unavailable(Failure.FILTER);
            Item item = ForgeRegistries.ITEMS.containsKey(new ResourceLocation(filter))
                    ? ForgeRegistries.ITEMS.getValue(new ResourceLocation(filter)) : null;
            if (item == null) return Metrics.unavailable(Failure.FILTER);
            if (scanTargets(net, 0, seen) < 0) return Metrics.unavailable(Failure.STRUCTURE);
            ItemStack query = new ItemStack(item);
            return net.getItemStorageCache().getList().getCount(query);
        }, LegacyMetrics::network);
        Metrics.register(ID + ":fluid_stock", "minecraft:item/water_bucket", (Metrics.MultiProbe)(tile, filter, seen) -> {
            INetwork net = network(tile);
            if (net == null) return -1;
            if (!StockFilter.fluid(filter)) return Metrics.unavailable(Failure.FILTER);
            net.minecraft.fluid.Fluid fluid = ForgeRegistries.FLUIDS.containsKey(new ResourceLocation(filter))
                    ? ForgeRegistries.FLUIDS.getValue(new ResourceLocation(filter)) : null;
            if (fluid == null) return Metrics.unavailable(Failure.FILTER);
            if (scanTargets(net, 1, seen) < 0) return Metrics.unavailable(Failure.STRUCTURE);
            FluidStack query = new FluidStack(fluid, 1);
            return net.getFluidStorageCache().getList().getCount(query);
        }, LegacyMetrics::network);
        shared("controller", n -> 1);
        Metrics.register(ID + ":external_targets", "minecraft:item/redstone", (Metrics.MultiProbe)(tile, filter, seen) -> {
            if (!filter.isEmpty()) return Metrics.unavailable(Failure.FILTER);
            INetwork grid = network(tile);
            return grid == null ? -1 : scanTargets(grid, -1, seen);
        }, LegacyMetrics::network);
        shared("wireless_users", n -> n.getWorld().getServer().getPlayerList().getPlayers().stream()
                .filter(player -> n.getNetworkItemManager().getItem(player) != null).count());
        shared("wireless", n -> count(n, "wireless_transmitter"));
        shared("importers", n -> count(n, "importer"));
        shared("exporters", n -> count(n, "exporter"));
        shared("external", n -> count(n, "external_storage"));
        shared("crafters", n -> count(n, "crafter"));
        for (String metric : new String[] {"disks", "disk_capacity", "disk_used", "disk_percent"}) {
            Metrics.register(ID + ":" + metric, "minecraft:item/quartz",
                    (Metrics.MultiProbe)(tile, filter, seen) -> disks(tile, filter, metric, seen), tile -> tile);
            Metrics.register(ID + ":network_" + metric, "minecraft:item/quartz", (Metrics.MultiProbe)(tile, filter, seen) -> {
                INetwork net = network(tile);
                return net == null ? -1 : networkDisks(net, filter, metric, seen);
            }, LegacyMetrics::network);
        }
        Metrics.register(ID + ":patterns", "minecraft:item/quartz", (tile, filter) -> {
            INetwork net = network(tile);
            if (net == null) return -1;
            if (filter.isEmpty()) return net.getCraftingManager().getPatterns().size();
            if (!StockFilter.item(filter)) return Metrics.unavailable(Failure.FILTER);
            ResourceLocation id = new ResourceLocation(filter);
            if (!ForgeRegistries.ITEMS.containsKey(id)) return Metrics.unavailable(Failure.FILTER);
            Item item = ForgeRegistries.ITEMS.getValue(id);
            return net.getCraftingManager().getPatterns().stream()
                    .filter(pattern -> pattern.getOutputs().stream().anyMatch(stack -> stack.getItem() == item)).count();
        }, LegacyMetrics::network);
        shared("imported_items", n -> Traffic.read(n, true));
        shared("exported_items", n -> Traffic.read(n, false));
        shared("imported_fluids", n -> Traffic.fluidRead(n, true));
        shared("exported_fluids", n -> Traffic.fluidRead(n, false));
        shared("online", n -> 1);
        shared("devices", n -> count(n, null));
        shared("power", n -> n.getEnergyStorage().getEnergyStored());
        shared("power_capacity", n -> n.getEnergyStorage().getMaxEnergyStored());
        shared("consumption", Traffic::energyRead);
        shared("demand", INetwork::getEnergyUsage);
        Metrics.register(ID + ":jobs", "minecraft:item/redstone", (tile, filter) -> {
            INetwork net = network(tile);
            if (net == null) return -1;
            if (!filter.isEmpty() && (!StockFilter.item(filter)
                    || !ForgeRegistries.ITEMS.containsKey(new ResourceLocation(filter)))) return Metrics.unavailable(Failure.FILTER);
            Item item = filter.isEmpty() ? null : ForgeRegistries.ITEMS.getValue(new ResourceLocation(filter));
            if (!filter.isEmpty() && item == null) return Metrics.unavailable(Failure.FILTER);
            return SAMPLES.get(net, tile.getLevel().getGameTime(), "jobs/" + filter,
                    () -> JobRequests.count(net.getCraftingManager().getTasks(), item, task -> {
                        ItemStack stack = task.getRequested().getItem();
                        return stack == null ? null : stack.getItem();
                    }));
        }, LegacyMetrics::network);
    }

    // Identify loaded endpoints by the actual block entity. Wrappers and bus faces can differ.
    static long externalTargets(INetwork network) {
        return scanTargets(network, -1, new java.util.HashSet<>());
    }

    // The upstream stock list is already aggregated. Once two live views of the
    // same kind share a target, subtracting a guessed amount could also overcredit
    // maximum or exact goals. Mark that stock unavailable until the alias is gone.
    private static long scanTargets(INetwork network, int kind, java.util.Set<Object> seen) {
        // The set spans all contributing networks in one SUM. Include dimension so equal
        // coordinates in different worlds remain independent. Defer publication until valid.
        java.util.Set<Object> targets = new java.util.HashSet<>();
        for (com.refinedmods.refinedstorage.api.network.INetworkNodeGraphEntry entry : network.getNodeGraph().all()) {
            INetworkNode node = entry.getNode();
            if (kind >= 0 && node instanceof DiskDriveNetworkNode && node.getNetwork() == network && node.isActive()) {
                DiskDriveNetworkNode drive = (DiskDriveNetworkNode)node;
                for (int slot = 0; slot < drive.getDisks().getSlots(); slot++) {
                    IStorageDisk<?> disk = kind == 0 ? drive.getItemDisks()[slot] : drive.getFluidDisks()[slot];
                    if (disk == null) continue;
                    ItemStack stack = drive.getDisks().getStackInSlot(slot);
                    if (!(stack.getItem() instanceof com.refinedmods.refinedstorage.api.storage.disk.IStorageDiskProvider))
                        return -1;
                    java.util.UUID id = ((com.refinedmods.refinedstorage.api.storage.disk.IStorageDiskProvider)
                            stack.getItem()).getId(stack);
                    if (id == null || !targets.add(id) || seen.contains(id)) return -1;
                }
            }
            if (!(node instanceof com.refinedmods.refinedstorage.apiimpl.network.node.ExternalStorageNetworkNode)
                    || node.getNetwork() != network || !node.isActive() || !(node.getWorld() instanceof ServerWorld)) continue;
            ServerWorld world = (ServerWorld)node.getWorld();
            if (kind >= 0 && ((com.refinedmods.refinedstorage.apiimpl.network.node.ExternalStorageNetworkNode)
                    node).getType() != kind) continue;
            net.minecraft.util.Direction side =
                    ((com.refinedmods.refinedstorage.apiimpl.network.node.ExternalStorageNetworkNode)node).getDirection();
            if (side == null) continue;
            net.minecraft.util.math.BlockPos pos = node.getPos().relative(side);
            net.minecraft.world.chunk.Chunk chunk = world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) {
                if (kind >= 0) return -1;
                continue;
            }
            TileEntity target = chunk.getBlockEntity(pos);
            if (target == null || target.isRemoved()) continue;
            Object key = ExternalBacking.key(world, target, kind >= 0);
            if (key == null) return -1;
            if (kind >= 0 && (!targets.add(key) || seen.contains(key))) return -1;
            if (kind < 0) targets.add(key);
        }
        int before = seen.size();
        seen.addAll(targets);
        int distinct = seen.size() - before;
        return kind < 0 && !targets.isEmpty() && distinct == 0 ? -2 : distinct;
    }

    private static long count(INetwork net, String path) {
        return net.getNodeGraph().all().stream().map(entry -> entry.getNode())
                .filter(node -> node.getNetwork() == net && node.isActive())
                .filter(node -> path == null || new ResourceLocation("refinedstorage", path).equals(node.getId())).count();
    }

    private static long disks(TileEntity tile, String filter, String metric, java.util.Set<Object> seen) {
        if (network(tile) == null || !(tile instanceof INetworkNodeProxy)) return -1;
        INetworkNode node = API.instance().getNetworkNodeManager((ServerWorld)tile.getLevel()).getNode(tile.getBlockPos());
        if (!(node instanceof DiskDriveNetworkNode)) return -1;
        return diskTotals(java.util.Collections.singletonList((DiskDriveNetworkNode)node), filter, metric, seen);
    }

    static long networkDisks(INetwork network, String filter, String metric) {
        return networkDisks(network, filter, metric, new java.util.HashSet<>());
    }

    private static long networkDisks(INetwork network, String filter, String metric, java.util.Set<Object> seen) {
        java.util.Set<DiskDriveNetworkNode> drives = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (com.refinedmods.refinedstorage.api.network.INetworkNodeGraphEntry entry : network.getNodeGraph().all()) {
            INetworkNode node = entry.getNode();
            if (node instanceof DiskDriveNetworkNode && node.getNetwork() == network && node.isActive())
                drives.add((DiskDriveNetworkNode)node);
        }
        return diskTotals(drives, filter, metric, seen);
    }

    private static long diskTotals(Iterable<DiskDriveNetworkNode> drives, String filter, String metric,
                                   java.util.Set<Object> previous) {

        MediumFilter selector = MediumFilter.parse(filter);
        if (selector == null || !(selector.item instanceof com.refinedmods.refinedstorage.api.storage.disk.IStorageDiskProvider))
            return Metrics.unavailable(Failure.FILTER);
        java.util.Set<java.util.UUID> seen = new java.util.HashSet<>();
        long installed = 0, used = 0, capacity = 0;
        for (DiskDriveNetworkNode drive : drives) for (int slot = 0; slot < drive.getDisks().getSlots(); slot++) {
            ItemStack stack = drive.getDisks().getStackInSlot(slot);
            if (stack.isEmpty() || !selector.matches(stack)) continue;
            java.util.UUID diskId = ((com.refinedmods.refinedstorage.api.storage.disk.IStorageDiskProvider)
                    stack.getItem()).getId(stack);
            if (diskId == null) return -1;
            if (!seen.add(diskId) || previous.contains(diskId)) continue;
            IStorageDisk<?> disk = drive.getItemDisks()[slot];
            if (disk == null) disk = drive.getFluidDisks()[slot];
            if (disk == null) return -1;
            installed++;
            used = TickSamples.add(used, disk.getStored());
            capacity = TickSamples.add(capacity, disk.getCapacity());
        }
        // A percentage has no additive per-disk contribution. Removing only the
        // overlapping disks from a denominator would make SUM depend on link order.
        if ("disk_percent".equals(metric) && installed != seen.size()) return Metrics.unavailable(Failure.STRUCTURE);
        if (installed == 0 && !seen.isEmpty()) return -2;
        previous.addAll(seen);
        if ("disks".equals(metric)) return installed;
        if ("disk_capacity".equals(metric)) return capacity;
        if ("disk_used".equals(metric)) return used;
        return TickSamples.percent(used, capacity);
    }

    private static INetwork network(TileEntity tile) {
        if (!(tile instanceof INetworkNodeProxy) || tile.isRemoved() || !(tile.getLevel() instanceof ServerWorld)) return null;
        net.minecraft.util.math.BlockPos pos = tile.getBlockPos();
        net.minecraft.world.chunk.Chunk chunk = ((ServerWorld)tile.getLevel()).getChunkSource()
                .getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null || chunk.getBlockEntity(pos) != tile) return Metrics.absent(Failure.NETWORK);
        ServerWorld world = (ServerWorld)tile.getLevel();
        INetwork net = API.instance().getNetworkManager(world).getNetwork(tile.getBlockPos());
        if (net == null) {
            INetworkNode node = API.instance().getNetworkNodeManager(world).getNode(tile.getBlockPos());
            if (node == null || !node.isActive()) return Metrics.absent(Failure.NETWORK);
            net = node.getNetwork();
        }
        return net != null && net.canRun() ? net : Metrics.absent(Failure.NETWORK);
    }

    private static final TickSamples<INetwork> SAMPLES = new TickSamples<>();

    private static void shared(String name, java.util.function.ToLongFunction<INetwork> probe) {
        Metrics.register(ID + ":" + name, "minecraft:item/redstone", (tile, filter) -> {
            INetwork net = network(tile);
            if (!filter.isEmpty()) return Metrics.unavailable(Failure.FILTER);
            return net != null
                    ? SAMPLES.get(net, tile.getLevel().getGameTime(), name, () -> probe.applyAsLong(net)) : -1;
        }, LegacyMetrics::network);
    }
}
