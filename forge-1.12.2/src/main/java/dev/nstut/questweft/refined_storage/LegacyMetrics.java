package dev.nstut.questweft.refined_storage;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fluids.FluidRegistry;
import dev.nstut.questweft.api.Metrics;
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
        shared(event, "online", n -> 1);
        shared(event, "devices", n -> n.getNodeGraph().all().size());
        shared(event, "power", n -> n.getEnergy().getStored());
        shared(event, "power_capacity", n -> n.getEnergy().getCapacity());
        shared(event, "demand", INetwork::getEnergyUsage);
        shared(event, "patterns", n -> n.getCraftingManager().getPatterns().size());
        shared(event, "jobs", n -> n.getCraftingManager().getTasks().size());
    }

    private static INetwork network(TileEntity tile) {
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

    private static void shared(RegistryEvent.Register<TaskType> event, String name, java.util.function.ToLongFunction<INetwork> probe) {
        Metrics.register(event, ID + ":" + name, "minecraft:items/redstone_dust", (tile, filter) -> {
            INetwork net = network(tile);
            return filter.isEmpty() && net != null ? probe.applyAsLong(net) : -1;
        }, LegacyMetrics::network);
    }
}
