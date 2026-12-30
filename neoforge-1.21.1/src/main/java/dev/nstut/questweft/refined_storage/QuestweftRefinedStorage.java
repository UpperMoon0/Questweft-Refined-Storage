package dev.nstut.questweft.refined_storage;

import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.autocrafting.AutocraftingNetworkComponent;
import com.refinedmods.refinedstorage.api.network.energy.EnergyNetworkComponent;
import com.refinedmods.refinedstorage.api.network.impl.node.AbstractNetworkNode;
import com.refinedmods.refinedstorage.api.network.impl.node.controller.ControllerNetworkNode;
import com.refinedmods.refinedstorage.api.network.impl.node.exporter.ExporterNetworkNode;
import com.refinedmods.refinedstorage.api.network.impl.node.externalstorage.ExternalStorageNetworkNode;
import com.refinedmods.refinedstorage.api.network.impl.node.importer.ImporterNetworkNode;
import com.refinedmods.refinedstorage.api.network.impl.node.patternprovider.PatternProviderNetworkNode;
import com.refinedmods.refinedstorage.api.network.node.GraphNetworkComponent;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.common.api.RefinedStorageApi;
import com.refinedmods.refinedstorage.common.api.storage.StorageContainerItem;
import com.refinedmods.refinedstorage.common.api.support.network.AbstractNetworkNodeContainerBlockEntity;
import com.refinedmods.refinedstorage.common.api.support.network.InWorldNetworkNodeContainer;
import com.refinedmods.refinedstorage.common.networking.WirelessTransmitterBlock;
import com.refinedmods.refinedstorage.common.storage.diskdrive.AbstractDiskDriveBlockEntity;
import com.refinedmods.refinedstorage.common.support.resource.FluidResource;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import dev.nstut.questweft.api.Metrics;
import dev.nstut.questweft.api.StackFilter;
import dev.nstut.questweft.api.Metrics.Failure;
import dev.nstut.questweft.api.Processing;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

import java.util.function.ToLongFunction;

@Mod("questweft_refined_storage")
public final class QuestweftRefinedStorage {
    private static final String PREFIX = "questweft_refined_storage:";
    private final TickSamples<Network> samples = new TickSamples<>();

    public QuestweftRefinedStorage(IEventBus bus) {
        bus.addListener(this::setup);
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ProviderRules.register();
            Processing.registerWithoutRecipe(PREFIX + "internal_craft", "minecraft:item/redstone");
            Processing.registerOutput(PREFIX + "completed_job", "minecraft:item/redstone", false, true);
            Processing.registerOutput(PREFIX + "completed_external_job", "minecraft:item/hopper", false, true);
            Processing.registerOutput(PREFIX + "completed_fluid_job", "minecraft:item/water_bucket", true, true);
            grid("imported_items", "hopper", n -> Traffic.read(n, true));
            grid("exported_items", "hopper", n -> Traffic.read(n, false));
            grid("imported_fluid", "water_bucket", n -> Traffic.fluid(n, true));
            grid("exported_fluid", "bucket", n -> Traffic.fluid(n, false));
            grid("consumption", "redstone", Traffic::consumption);
            grid("online", "redstone", n -> 1);
            Metrics.register(PREFIX + "processing_patterns", "minecraft:item/paper", (target, filter) -> {
                var network = resolve(target);
                if (network == null) return -1;
                return processingPatterns(network, filter);
            }, QuestweftRefinedStorage::resolve);
            grid("power", "redstone", n -> n.getComponent(EnergyNetworkComponent.class).getStored());
            grid("power_capacity", "redstone", n -> n.getComponent(EnergyNetworkComponent.class).getCapacity());
            Metrics.register(PREFIX + "jobs", "minecraft:item/clock_00", (target, filter) -> {
                var network = resolve(target);
                if (network == null) return -1;
                var id = filter.isEmpty() ? null : ResourceLocation.tryParse(filter);
                var item = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
                if (!filter.isEmpty() && (item == null || item == net.minecraft.world.item.Items.AIR)) return Metrics.unavailable(Failure.FILTER);
                return samples.get(network, target.getLevel().getGameTime(), "jobs/" + filter,
                        () -> JobRequests.count(network.getComponent(AutocraftingNetworkComponent.class).getStatuses(), item,
                                status -> status.info().resource() instanceof ItemResource output ? output.item() : null));
            }, QuestweftRefinedStorage::resolve);
            grid("wireless_users", "ender_eye", QuestweftRefinedStorage::wirelessUsers);
            grid("wireless", "ender_pearl", n -> n.getComponent(GraphNetworkComponent.class).getContainers()
                    .stream().filter(c -> c instanceof InWorldNetworkNodeContainer world && !world.isRemoved()
                            && c.getNode() instanceof AbstractNetworkNode node && node.isActive()
                            && world.getBlockState().getBlock() instanceof WirelessTransmitterBlock).count());
            nodes("devices", "redstone", AbstractNetworkNode.class);
            nodes("controller", "comparator", ControllerNetworkNode.class);
            nodes("external", "chest_minecart", ExternalStorageNetworkNode.class);
            nodes("crafters", "paper", PatternProviderNetworkNode.class);
            nodes("importers", "hopper", ImporterNetworkNode.class);
            nodes("exporters", "hopper", ExporterNetworkNode.class);
            grid("demand", "redstone", Demand::idleDemand);

            Metrics.externalTargets((target, filter, seen) -> stock(target, null, false, seen));
            for (boolean fluid : new boolean[]{false, true}) {
                String name = fluid ? "fluid_stock" : "item_stock";
                Metrics.register("questweft_refined_storage:" + name, fluid ? "minecraft:item/water_bucket" : "minecraft:item/iron_ingot",
                        (Metrics.MultiProbe)(target, filter, seen) -> stock(target, filter, fluid, seen), QuestweftRefinedStorage::resolve);
            }
            filtered("patterns", "paper", (n, id) -> BuiltInRegistries.ITEM.getOptional(id).filter(value -> value != net.minecraft.world.item.Items.AIR)
                    .map(i -> (long) n.getComponent(AutocraftingNetworkComponent.class)
                            .getPatternsByOutput(new ItemResource(i)).size()).orElse(-1L));
            for (var metric : new String[]{"disks", "disk_used", "disk_capacity", "disk_percent"})
                Metrics.register(PREFIX + metric, "minecraft:item/iron_nugget",
                        (Metrics.MultiProbe)(target, filter, seen) -> disks(target, filter, metric, seen), target -> target);
            for (var metric : new String[]{"disks", "disk_used", "disk_capacity", "disk_percent"}) {
                String name = "network_" + metric;
                Metrics.register(PREFIX + name, "minecraft:item/iron_nugget", (Metrics.MultiProbe)(target, filter, seen) -> {
                    var network = resolve(target);
                    if (network == null) return -1;
                    var requested = StackFilter.parse(filter);
                    if (requested == null || !(requested.item() instanceof StorageContainerItem))
                        return Metrics.unavailable(Failure.FILTER);
                    return networkDisks((ServerLevel)target.getLevel(), network, requested, metric, seen);
                }, QuestweftRefinedStorage::resolve);
            }
        });
    }

    static boolean patternSyntax(String filter) {
        try {
            return filter.isEmpty() || java.util.UUID.fromString(filter).toString().equalsIgnoreCase(filter);
        } catch (IllegalArgumentException malformed) {
            return false;
        }
    }

    static long processingPatterns(Network network, String filter) {
        if (!patternSyntax(filter)) return Metrics.unavailable(Failure.FILTER);
        var requested = filter.isEmpty() ? null : java.util.UUID.fromString(filter);
        return network.getComponent(AutocraftingNetworkComponent.class).getPatterns().stream()
                .filter(pattern -> pattern.layout().type() == com.refinedmods.refinedstorage.api.autocrafting.PatternType.EXTERNAL)
                .map(pattern -> pattern.id()).filter(id -> requested == null || requested.equals(id)).distinct().count();
    }

    private static Network resolve(BlockEntity target) {
        if (!(target instanceof AbstractNetworkNodeContainerBlockEntity<?> device)
                || !(target.getLevel() instanceof ServerLevel level) || target.isRemoved()
                || level.getChunkSource().getChunkNow(target.getBlockPos().getX() >> 4,
                        target.getBlockPos().getZ() >> 4) == null) return null;
        Network network = null;
        for (var container : device.getContainerProvider().getContainers()) {
            if (container.isRemoved() || !(container.getNode() instanceof AbstractNetworkNode node)
                    || !node.isActive() || node.getNetwork() == null) continue;
            if (network != null && network != node.getNetwork()) return null;
            network = node.getNetwork();
        }
        if (network == null) return Metrics.absent(Failure.NETWORK);
        if (RefinedStorageApi.INSTANCE.isEnergyRequired()
                && network.getComponent(EnergyNetworkComponent.class).getStored() <= 0) return Metrics.absent(Failure.NETWORK);
        return network;
    }

    private static long wirelessUsers(Network network) {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread()) return -1;
        long count = 0;
        for (var player : server.getPlayerList().getPlayers()) {
            if (!(player.containerMenu instanceof com.refinedmods.refinedstorage.common.grid.WirelessGridContainerMenu)) continue;
            var menu = (dev.nstut.questweft.refined_storage.mixin.MenuAccess)player.containerMenu;
            if (connected(menu.questweft$grid(), network)) count++;
        }
        return count;
    }

    static boolean connected(com.refinedmods.refinedstorage.common.api.grid.Grid grid, Network network) {
        if (!(grid instanceof dev.nstut.questweft.refined_storage.mixin.WirelessAccess terminal)) return false;
        var context = terminal.questweft$context();
        return context.isActive() && context.resolveNetwork(false).orElse(null) == network;
    }

    private void nodes(String name, String icon, Class<? extends AbstractNetworkNode> type) {
        grid(name, icon, n -> n.getComponent(GraphNetworkComponent.class).getContainers().stream()
                .filter(c -> type.isInstance(c.getNode()) && type.cast(c.getNode()).isActive()).count());
    }

    // A drive may contain disks with incompatible units. Require one exact disk item type.
    static long disks(BlockEntity target, String filter, String metric) {
        return disks(target, filter, metric, new java.util.HashSet<>());
    }

    static long disks(BlockEntity target, String filter, String metric, java.util.Set<Object> seen) {
        if (!(target instanceof AbstractDiskDriveBlockEntity drive) || resolve(target) == null) return -1;
        var requested = StackFilter.parse(filter);
        if (requested == null || !(requested.item() instanceof StorageContainerItem disk))
            return Metrics.unavailable(Failure.FILTER);
        var repository = RefinedStorageApi.INSTANCE.getStorageRepository(target.getLevel());
        var inventory = drive.getDiskInventory();
        // Publish identities only after a complete valid reading. An invalid slot
        // must not suppress another linked drive that can resolve the same disk.
        var unique = new java.util.HashSet<Object>();
        boolean duplicate = false;
        long count = 0, used = 0, capacity = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var stack = inventory.getItem(slot);
            if (!requested.matches(stack)) continue;
            var backing = disk.resolve(repository, stack).orElse(null);
            if (backing == null) return -1;
            if (seen.contains(backing)) {
                // An overlapping SUM of precomputed percentages has no order-independent meaning.
                if (metric.equals("disk_percent")) return -3;
                duplicate = true;
                continue;
            }
            if (!unique.add(backing)) continue;
            count++;
            if (metric.equals("disks")) continue;
            var info = disk.getInfo(repository, stack).orElse(null);
            if (info == null || info.stored() < 0 || info.stored() > Long.MAX_VALUE - used
                    || info.capacity() < 0 || info.capacity() > Long.MAX_VALUE - capacity
                    || (info.capacity() == 0 ? !metric.equals("disk_used") : info.stored() > info.capacity())) return -1;
            capacity += info.capacity();
            used += info.stored();
        }
        if (duplicate && count == 0) return -2;
        long reading = switch (metric) {
            case "disks" -> count;
            case "disk_used" -> used;
            case "disk_capacity" -> capacity;
            default -> TickSamples.percent(used, capacity);
        };
        if (reading >= 0) seen.addAll(unique);
        return reading;
    }

    // Resolve a mounted backing once, even when several slots reference the same disk.
    static long networkDisks(ServerLevel level, Network network, StackFilter requested, String metric) {
        if (requested == null || !(requested.item() instanceof StorageContainerItem disk)) return Metrics.unavailable(Failure.FILTER);
        return networkDisks(level, network, requested, metric, new java.util.HashSet<>());
    }

    static long networkDisks(ServerLevel level, Network network, StackFilter requested, String metric,
                             java.util.Set<Object> linked) {
        if (requested == null || !(requested.item() instanceof StorageContainerItem disk)) return Metrics.unavailable(Failure.FILTER);
        var seen = new java.util.HashSet<Object>();
        boolean duplicate = false;
        long used = 0, capacity = 0;
        for (var entry : network.getComponent(GraphNetworkComponent.class).getContainers()) {
            if (!(entry instanceof InWorldNetworkNodeContainer world) || world.isRemoved()
                    || !(world.getNode() instanceof AbstractNetworkNode node)
                    || node.getNetwork() != network || !node.isActive()
                    || !(world.getBlockState().getBlock() instanceof com.refinedmods.refinedstorage.common.storage.diskdrive.DiskDriveBlock))
                continue;
            var pos = world.getPosition();
            var dimension = level.getServer().getLevel(pos.dimension());
            if (dimension == null || dimension.getChunkSource().getChunkNow(pos.pos().getX() >> 4, pos.pos().getZ() >> 4) == null
                    || !(dimension.getBlockEntity(pos.pos()) instanceof AbstractDiskDriveBlockEntity drive)
                    || resolve(drive) != network) return -1;
            var repository = RefinedStorageApi.INSTANCE.getStorageRepository(dimension);
            var inventory = drive.getDiskInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                var stack = inventory.getItem(slot);
                if (!requested.matches(stack)) continue;
                var backing = disk.resolve(repository, stack).orElse(null);
                if (backing == null) return -1;
                if (linked.contains(backing)) {
                    if (metric.equals("disk_percent")) return -3;
                    duplicate = true;
                    continue;
                }
                if (!seen.add(backing) || metric.equals("disks")) continue;
                var info = disk.getInfo(repository, stack).orElse(null);
                if (info == null || info.stored() < 0 || info.stored() > Long.MAX_VALUE - used
                        || info.capacity() < 0 || info.capacity() > Long.MAX_VALUE - capacity
                        || (info.capacity() == 0 ? !metric.equals("disk_used") : info.stored() > info.capacity())) return -1;
                capacity += info.capacity();
                used += info.stored();
            }
        }
        if (duplicate && seen.isEmpty()) return -2;
        long reading = switch (metric) {
            case "disks" -> seen.size();
            case "disk_used" -> used;
            case "disk_capacity" -> capacity;
            case "disk_percent" -> TickSamples.percent(used, capacity);
            default -> -1;
        };
        if (reading >= 0) linked.addAll(seen);
        return reading;
    }

    private static long stock(BlockEntity target, String filter, boolean fluid, java.util.Set<Object> seen) {
        var network = resolve(target);
        if (network == null) return -1;
        var id = filter == null ? null : ResourceLocation.tryParse(filter);
        com.refinedmods.refinedstorage.api.resource.ResourceKey key = id == null ? null : fluid
                ? BuiltInRegistries.FLUID.getOptional(id).filter(f -> f != net.minecraft.world.level.material.Fluids.EMPTY)
                        .map(FluidResource::new).orElse(null)
                : BuiltInRegistries.ITEM.getOptional(id).filter(i -> i != net.minecraft.world.item.Items.AIR)
                        .map(ItemResource::new).orElse(null);
        if (filter != null && key == null) return Metrics.unavailable(Failure.FILTER);
        var scan = new dev.nstut.questweft.api.ExternalStock(target, seen);
        boolean external = false;
        var server = ((ServerLevel)target.getLevel()).getServer();
        for (var entry : network.getComponent(GraphNetworkComponent.class).getContainers()) {
            if (!(entry instanceof InWorldNetworkNodeContainer world) || world.isRemoved()
                    || !(entry.getNode() instanceof ExternalStorageNetworkNode node)
                    || node.getNetwork() != network || !node.isActive()) continue;
            var face = com.refinedmods.refinedstorage.common.support.AbstractDirectionalBlock.tryExtractDirection(world.getBlockState());
            if (face == null) return -3;
            external = true;
            var pos = world.getPosition();
            scan.mount(server.getLevel(pos.dimension()), pos.pos().relative(face), face.getOpposite(),
                    fluid, key == null ? null : () -> node.getStorage().getAll().stream()
                            .filter(stack -> key.equals(stack.resource())).mapToLong(stack -> stack.amount()).sum());
        }
        if (key == null) return scan.targets();
        boolean verify = external;
        return scan.stock(() -> {
            var storage = network.getComponent(StorageNetworkComponent.class);
            long amount = storage.get(key);
            if (amount <= 0 || !verify) return amount;
            // The external observer may not have polled a manual withdrawal yet.
            long available = storage.extract(key, amount, com.refinedmods.refinedstorage.api.core.Action.SIMULATE,
                    com.refinedmods.refinedstorage.api.storage.Actor.EMPTY);
            return available == amount ? amount : -1;
        });
    }

    private void grid(String name, String icon, ToLongFunction<Network> read) {
        Metrics.register(PREFIX + name, "minecraft:item/" + icon, (target, filter) -> {
            if (!filter.isEmpty()) return Metrics.unavailable(Failure.FILTER);
            var network = resolve(target);
            if (network == null) return -1;
            return samples.get(network, target.getLevel().getGameTime(), name, () -> read.applyAsLong(network));
        }, QuestweftRefinedStorage::resolve);
    }

    private interface Filtered {
        long read(Network network, ResourceLocation id);
    }

    private void filtered(String name, String icon, Filtered read) {
        Metrics.register(PREFIX + name, "minecraft:item/" + icon, (target, filter) -> {
            var id = ResourceLocation.tryParse(filter);
            var network = resolve(target);
            if (network == null) return -1;
            if (id == null) return Metrics.unavailable(Failure.FILTER);
            long value = samples.get(network, target.getLevel().getGameTime(), name + "/" + id, () -> read.read(network, id));
            return value < 0 ? Metrics.unavailable(Failure.FILTER) : value;
        }, QuestweftRefinedStorage::resolve);
    }
}
