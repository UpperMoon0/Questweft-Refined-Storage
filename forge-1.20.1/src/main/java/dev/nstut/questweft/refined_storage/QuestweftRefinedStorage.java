package dev.nstut.questweft.refined_storage;

import com.refinedmods.refinedstorage.api.network.INetwork;
import com.refinedmods.refinedstorage.api.network.INetworkNodeGraphEntry;
import com.refinedmods.refinedstorage.api.storage.disk.IStorageDiskProvider;
import com.refinedmods.refinedstorage.apiimpl.API;
import com.refinedmods.refinedstorage.apiimpl.network.node.diskdrive.DiskDriveNetworkNode;
import com.refinedmods.refinedstorage.blockentity.ControllerBlockEntity;
import com.refinedmods.refinedstorage.blockentity.NetworkNodeBlockEntity;
import dev.nstut.questweft.api.Metrics;
import dev.nstut.questweft.api.Metrics.Failure;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

import java.util.function.ToLongFunction;

@Mod("questweft_refined_storage")
public final class QuestweftRefinedStorage {
    private static final String PREFIX = "questweft_refined_storage:";
    private final TickSamples<INetwork> samples = new TickSamples<>();

    public QuestweftRefinedStorage(FMLJavaModLoadingContext context) {
        context.getModEventBus().addListener(this::setup);
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ProviderRules.register();
            dev.nstut.questweft.api.Processing.register(PREFIX + "internal_craft", "minecraft:item/quartz");
            dev.nstut.questweft.api.Processing.register(PREFIX + "completed_job", "minecraft:item/quartz");
            grid("imported_items", "hopper", n -> Traffic.read(n, true));
            grid("exported_items", "hopper", n -> Traffic.read(n, false));
            grid("online", "redstone", n -> 1);
            grid("controller", "comparator", n -> 1);
            grid("power", "redstone", n -> n.getEnergyStorage().getEnergyStored());
            grid("power_capacity", "redstone", n -> n.getEnergyStorage().getMaxEnergyStored());
            grid("demand", "redstone", INetwork::getEnergyUsage);
            Metrics.register(PREFIX + "jobs", "minecraft:item/clock_00", (target, filter) -> {
                var network = network(target);
                if (network == null) return -1;
                var id = filter.isEmpty() ? null : ResourceLocation.tryParse(filter);
                var item = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
                if (!filter.isEmpty() && (item == null || item == net.minecraft.world.item.Items.AIR)) return Metrics.unavailable(Failure.FILTER);
                return samples.get(network, target.getLevel().getGameTime(), "jobs/" + filter,
                        () -> JobRequests.count(network.getCraftingManager().getTasks(), item, task -> {
                            var stack = task.getRequested().getItem();
                            return stack == null ? null : stack.getItem();
                        }));
            }, QuestweftRefinedStorage::network);
            grid("devices", "redstone", n -> count(n, null));
            grid("importers", "hopper", n -> count(n, "importer"));
            grid("exporters", "hopper", n -> count(n, "exporter"));
            grid("external", "chest", n -> count(n, "external_storage"));
            grid("wireless", "ender_pearl", n -> count(n, "wireless_transmitter"));
            grid("crafters", "quartz", n -> count(n, "crafter"));
            filtered("item_stock", "iron_ingot", (n, id) -> BuiltInRegistries.ITEM.getOptional(id)
                    .map(ItemStack::new).filter(s -> !s.isEmpty())
                    .map(s -> n.getItemStorageCache().getList().getCount(s)).orElse(-1));
            filtered("fluid_stock", "water_bucket", (n, id) -> BuiltInRegistries.FLUID.getOptional(id)
                    .map(f -> new FluidStack(f, 1)).filter(s -> !s.isEmpty())
                    .map(s -> n.getFluidStorageCache().getList().getCount(s)).orElse(-1));
            filtered("patterns", "paper", (n, id) -> BuiltInRegistries.ITEM.getOptional(id)
                    .filter(i -> i != net.minecraft.world.item.Items.AIR)
                    .map(i -> n.getCraftingManager().getPatterns().stream()
                            .filter(p -> p.getOutputs().stream().anyMatch(s -> s.is(i))).count()).orElse(-1L));
            for (var metric : new String[]{"disks", "disk_used", "disk_capacity", "disk_percent"}) {
                Metrics.register(PREFIX + metric, "minecraft:item/amethyst_shard",
                        (target, filter) -> disks(target, filter, metric), target -> target);
            }
        });
    }

    // The block entity getters can create missing nodes. Read the managers directly.
    private static INetwork network(BlockEntity target) {
        if (!(target.getLevel() instanceof ServerLevel level) || target.isRemoved()) return null;
        var pos = target.getBlockPos();
        INetwork network;
        if (target instanceof ControllerBlockEntity) {
            network = API.instance().getNetworkManager(level).getNetwork(pos);
        } else if (target instanceof NetworkNodeBlockEntity<?>) {
            var node = API.instance().getNetworkNodeManager(level).getNode(pos);
            if (node == null || !node.isActive()) return Metrics.absent(Failure.NETWORK);
            network = node.getNetwork();
        } else return null;
        if (network == null || !network.canRun() || !(network.getLevel() instanceof ServerLevel owner)) return Metrics.absent(Failure.NETWORK);
        return API.instance().getNetworkManager(owner).getNetwork(network.getPosition()) == network ? network : Metrics.absent(Failure.NETWORK);
    }

    private static long count(INetwork network, String path) {
        var id = path == null ? null : ResourceLocation.fromNamespaceAndPath("refinedstorage", path);
        return network.getNodeGraph().all().stream().map(INetworkNodeGraphEntry::getNode)
                .filter(node -> node.getNetwork() == network && node.isActive())
                .filter(node -> id == null || id.equals(node.getId())).count();
    }

    private static long disks(BlockEntity target, String filter, String metric) {
        var id = ResourceLocation.tryParse(filter);
        if (id == null || !(BuiltInRegistries.ITEM.get(id) instanceof IStorageDiskProvider))
            return Metrics.unavailable(Failure.FILTER);
        if (network(target) == null) return -1;
        var node = API.instance().getNetworkNodeManager((ServerLevel) target.getLevel()).getNode(target.getBlockPos());
        if (!(node instanceof DiskDriveNetworkNode drive)) return -1;
        long count = 0, used = 0, capacity = 0;
        for (int i = 0; i < drive.getDisks().getSlots(); i++) {
            var stack = drive.getDisks().getStackInSlot(i);
            if (stack.isEmpty() || !stack.is(BuiltInRegistries.ITEM.get(id))) continue;
            var disk = drive.getItemDisks()[i];
            if (disk == null) disk = drive.getFluidDisks()[i];
            if (disk == null) return -1;
            count++;
            used += disk.getStored();
            if (disk.getCapacity() < 0 && !metric.equals("disks") && !metric.equals("disk_used")) return -1;
            capacity += disk.getCapacity();
        }
        return switch (metric) {
            case "disks" -> count;
            case "disk_used" -> used;
            case "disk_capacity" -> capacity;
            default -> TickSamples.percent(used, capacity);
        };
    }

    private interface Read { long read(INetwork network, ResourceLocation id); }

    private void grid(String name, String icon, ToLongFunction<INetwork> read) {
        register(name, icon, false, (n, id) -> read.applyAsLong(n));
    }

    private void filtered(String name, String icon, Read read) {
        register(name, icon, true, read);
    }

    private void register(String name, String icon, boolean filtered, Read read) {
        Metrics.register(PREFIX + name, "minecraft:item/" + icon, (target, filter) -> {
            var id = filtered ? ResourceLocation.tryParse(filter) : null;
            if (filtered ? id == null : !filter.isEmpty()) return Metrics.unavailable(Failure.FILTER);
            var n = network(target);
            if (n == null) return -1;
            long value = samples.get(n, n.getLevel().getGameTime(), name + "/" + id, () -> read.read(n, id));
            return filtered && value < 0 ? Metrics.unavailable(Failure.FILTER) : value;
        }, QuestweftRefinedStorage::network);
    }
}
