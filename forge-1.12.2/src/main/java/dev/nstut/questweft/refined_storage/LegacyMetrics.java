package dev.nstut.questweft.refined_storage;

import com.raoulvdberge.refinedstorage.apiimpl.network.node.diskdrive.NetworkNodeDiskDrive;
import com.raoulvdberge.refinedstorage.api.storage.disk.IStorageDisk;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fluids.FluidRegistry;
import dev.nstut.questweft.api.Metrics;
import dev.nstut.questweft.api.Objective;
import dev.nstut.questweft.api.Objective.Picker;
import dev.nstut.questweft.api.Objective.Problem;
import net.minecraft.tileentity.TileEntity;
import com.raoulvdberge.refinedstorage.api.network.INetwork;
import com.raoulvdberge.refinedstorage.api.network.node.INetworkNode;
import com.raoulvdberge.refinedstorage.api.network.node.INetworkNodeProxy;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.event.RegistryEvent;
import com.feed_the_beast.ftbquests.quest.task.TaskType;

@Mod(modid = LegacyMetrics.ID, name = "Questweft Refined Storage", useMetadata = true,
        acceptedMinecraftVersions = "[1.12.2]", dependencies = "required-after:questweft@[0.0.1,);required-after:refinedstorage")
@Mod.EventBusSubscriber(modid = LegacyMetrics.ID)
public final class LegacyMetrics {
    static final String ID = "questweft_refined_storage";

    @SubscribeEvent
    public static void register(RegistryEvent.Register<TaskType> event) {
        dev.nstut.questweft.api.Processing.register(event, ID + ":internal_craft", "minecraft:items/quartz");
        dev.nstut.questweft.api.Processing.register(event, ID + ":completed_job", "minecraft:items/quartz");
        Objective.register(ID + ":item_stock", Picker.ITEM, "items", LegacyMetrics::status);
        Objective.register(ID + ":patterns", Picker.ITEM, "patterns", LegacyMetrics::status);
        Objective.register(ID + ":fluid_stock", Picker.TEXT, "mB", LegacyMetrics::status);
        Metrics.register(event, ID + ":item_stock", "minecraft:items/iron_ingot", (tile, filter) -> {
            INetwork net = network(tile);
            if (net == null || !StockFilter.item(filter)) return -1;
            Item item = ForgeRegistries.ITEMS.containsKey(new ResourceLocation(filter))
                    ? ForgeRegistries.ITEMS.getValue(new ResourceLocation(filter)) : null;
            if (item == null) return -1;
            ItemStack query = new ItemStack(item);
            ItemStack result = net.getItemStorageCache().getList().get(query);
            return result == null ? 0L : result.getCount();
        }, LegacyMetrics::network);
        Metrics.register(event, ID + ":fluid_stock", "minecraft:items/bucket_water", (tile, filter) -> {
            INetwork net = network(tile);
            if (net == null || !StockFilter.fluid(filter)) return -1;
            FluidStack query = FluidRegistry.getFluidStack(filter, 1);
            if (query == null) return -1;
            FluidStack result = net.getFluidStorageCache().getList().get(query);
            return result == null ? 0L : result.amount;
        }, LegacyMetrics::network);
        shared(event, "controller", n -> 1);
        shared(event, "wireless", n -> count(n, "wireless_transmitter"));
        shared(event, "importers", n -> count(n, "importer"));
        shared(event, "exporters", n -> count(n, "exporter"));
        shared(event, "external", n -> count(n, "external_storage"));
        shared(event, "crafters", n -> count(n, "crafter"));
        for (String metric : new String[] {"disks", "disk_capacity", "disk_used", "disk_percent"}) {
            String unit = metric.equals("disks") ? "disks"
                    : metric.equals("disk_percent") ? "%" : "items or mB";
            Objective.disk(ID + ":network_" + metric, unit, LegacyMetrics::status, StockFilter::disk);
            Metrics.register(event, ID + ":network_" + metric, "minecraft:items/quartz", (tile, filter) -> {
                INetwork net = network(tile);
                if (net == null || !StockFilter.disk(filter)) return -1;
                return SAMPLES.get(net, tile.getWorld().getTotalWorldTime(), metric + "/" + filter,
                        () -> networkDisks(net, filter, metric));
            }, LegacyMetrics::network);
            Objective.disk(ID + ":" + metric, unit, LegacyMetrics::status, StockFilter::disk);
            Metrics.register(event, ID + ":" + metric, "minecraft:items/quartz",
                    (tile, filter) -> disks(tile, filter, metric), tile -> tile);
        }
        Metrics.register(event, ID + ":patterns", "minecraft:items/quartz", (tile, filter) -> {
            INetwork net = network(tile);
            if (net == null) return -1;
            if (filter.isEmpty()) return net.getCraftingManager().getPatterns().size();
            if (!StockFilter.item(filter)) return -1;
            ResourceLocation id = new ResourceLocation(filter);
            if (!ForgeRegistries.ITEMS.containsKey(id)) return -1;
            Item item = ForgeRegistries.ITEMS.getValue(id);
            return net.getCraftingManager().getPatterns().stream()
                    .filter(pattern -> pattern.getOutputs().stream().anyMatch(stack -> stack.getItem() == item)).count();
        }, LegacyMetrics::network);
        shared(event, "imported_items", n -> Traffic.read(n, true));
        shared(event, "exported_items", n -> Traffic.read(n, false));
        shared(event, "online", n -> 1);
        Objective.flag(ID + ":online");
        shared(event, "devices", n -> count(n, null));
        shared(event, "power", n -> n.getEnergy().getStored());
        shared(event, "power_capacity", n -> n.getEnergy().getCapacity());
        shared(event, "demand", INetwork::getEnergyUsage);
        Metrics.register(event, ID + ":jobs", "minecraft:items/redstone_dust", (tile, filter) -> {
            INetwork net = network(tile);
            if (net == null) return -1;
            if (!filter.isEmpty() && (!StockFilter.item(filter)
                    || !ForgeRegistries.ITEMS.containsKey(new ResourceLocation(filter)))) return -1;
            Item item = filter.isEmpty() ? null : ForgeRegistries.ITEMS.getValue(new ResourceLocation(filter));
            if (!filter.isEmpty() && item == null) return -1;
            return SAMPLES.get(net, tile.getWorld().getTotalWorldTime(), "jobs/" + filter,
                    () -> JobRequests.count(net.getCraftingManager().getTasks(), item, task -> {
                        ItemStack stack = task.getRequested().getItem();
                        return stack == null ? null : stack.getItem();
                    }));
        }, LegacyMetrics::network);
    }

    private static long count(INetwork net, String path) {
        return net.getNodeGraph().all().stream()
                .filter(node -> node.getNetwork() == net && node.canUpdate())
                .filter(node -> path == null || path.equals(node.getId())).count();
    }

    private static long networkDisks(INetwork net, String filter, String metric) {
        int tier = StockFilter.metadata(filter);
        Item type = ForgeRegistries.ITEMS.getValue(new ResourceLocation(filter.split("@", -1)[0]));
        if (!(type instanceof com.raoulvdberge.refinedstorage.api.storage.disk.IStorageDiskProvider)) return -1;
        com.raoulvdberge.refinedstorage.api.storage.disk.IStorageDiskProvider provider =
                (com.raoulvdberge.refinedstorage.api.storage.disk.IStorageDiskProvider)type;
        DiskTotals totals = new DiskTotals();
        for (INetworkNode node : net.getNodeGraph().all()) {
            if (!(node instanceof NetworkNodeDiskDrive) || node.getNetwork() != net || !node.canUpdate()) continue;
            NetworkNodeDiskDrive drive = (NetworkNodeDiskDrive)node;
            for (int i = 0; i < drive.getDisks().getSlots(); i++) {
                ItemStack stack = drive.getDisks().getStackInSlot(i);
                if (stack.isEmpty() || stack.getItem() != type || stack.getMetadata() != tier) continue;
                IStorageDisk<?> disk = drive.getItemDisks()[i];
                if (disk == null) disk = drive.getFluidDisks()[i];
                if (disk == null || !provider.isValid(stack)) return -1;
                totals.add(provider.getId(stack), disk.getStored(), disk.getCapacity());
            }
        }
        return totals.read(metric);
    }

    private static long disks(TileEntity tile, String filter, String metric) {
        // Malformed filters must never satisfy EXACT 0 or MAXIMUM goals.
        if (!StockFilter.disk(filter) || network(tile) == null || !(tile instanceof INetworkNodeProxy)) return -1;
        INetworkNode node = ((INetworkNodeProxy<?>)tile).getNode();
        if (!(node instanceof NetworkNodeDiskDrive)) return -1;
        NetworkNodeDiskDrive drive = (NetworkNodeDiskDrive)node;
        int metadata = StockFilter.metadata(filter);
        filter = filter.split("@", -1)[0];
        ResourceLocation id = new ResourceLocation(filter);
        if (!ForgeRegistries.ITEMS.containsKey(id)) return -1;
        Item type = ForgeRegistries.ITEMS.getValue(id);
        long installed = 0, used = 0, capacity = 0;
        for (int slot = 0; slot < drive.getDisks().getSlots(); slot++) {
            ItemStack stack = drive.getDisks().getStackInSlot(slot);
            if (stack.isEmpty() || stack.getItem() != type || stack.getMetadata() != metadata) continue;
            IStorageDisk<?> disk = drive.getItemDisks()[slot];
            if (disk == null) disk = drive.getFluidDisks()[slot];
            if (disk == null) return -1;
            installed++;
            used = TickSamples.add(used, disk.getStored());
            capacity = TickSamples.add(capacity, disk.getCapacity());
        }
        if ("disks".equals(metric)) return installed;
        if ("disk_capacity".equals(metric)) return capacity;
        if ("disk_used".equals(metric)) return used;
        return TickSamples.percent(used, capacity);
    }

    private static INetwork network(TileEntity tile) {
        // Retained TileNode references can resolve the replacement's live network.
        if (tile == null || tile.isInvalid() || tile.getWorld() == null
                || !tile.getWorld().isBlockLoaded(tile.getPos(), false)
                || tile.getWorld().getTileEntity(tile.getPos()) != tile) return null;
        // TileController.canUpdate() always returns false in 1.6.16.
        if (tile instanceof INetwork) {
            INetwork controller = (INetwork) tile;
            return controller.canRun() ? controller : null;
        }
        if (!(tile instanceof INetworkNodeProxy)) return null;
        INetworkNode node = ((INetworkNodeProxy<?>)tile).getNode();
        if (node == null || !node.canUpdate()) return null;
        INetwork net = node.getNetwork();
        return net != null && net.canRun() ? net : null;
    }

    private static Problem status(TileEntity tile) {
        return (tile instanceof INetwork || tile instanceof INetworkNodeProxy) && network(tile) == null ? Problem.OFFLINE : Problem.FILTER;
    }

    @SubscribeEvent
    public static void endTick(net.minecraftforge.fml.common.gameevent.TickEvent.ServerTickEvent event) {
        if (event.phase == net.minecraftforge.fml.common.gameevent.TickEvent.Phase.END) SAMPLES.clear();
    }

    private static final TickSamples<INetwork> SAMPLES = new TickSamples<>();

    private static void shared(RegistryEvent.Register<TaskType> event, String name, java.util.function.ToLongFunction<INetwork> probe) {
        Objective.register(ID + ":" + name, Picker.NONE, name.equals("online") ? "online" : "",
                LegacyMetrics::status);
        Metrics.register(event, ID + ":" + name, "minecraft:items/redstone_dust", (tile, filter) -> {
            INetwork net = network(tile);
            return filter.isEmpty() && net != null
                    ? SAMPLES.get(net, tile.getWorld().getTotalWorldTime(), name, () -> probe.applyAsLong(net)) : -1;
        }, LegacyMetrics::network);
    }
}
