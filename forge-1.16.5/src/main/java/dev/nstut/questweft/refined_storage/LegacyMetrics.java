package dev.nstut.questweft.refined_storage;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;
import dev.nstut.questweft.api.Metrics;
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
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(LegacyMetrics::register);
    }

    private static void register() {
        Metrics.register(ID + ":item_stock", "minecraft:item/iron_ingot", (tile, filter) -> {
            INetwork net = network(tile);
            if (net == null || !StockFilter.item(filter)) return -1;
            Item item = ForgeRegistries.ITEMS.containsKey(new ResourceLocation(filter))
                    ? ForgeRegistries.ITEMS.getValue(new ResourceLocation(filter)) : null;
            if (item == null) return -1;
            ItemStack query = new ItemStack(item);
            return net.getItemStorageCache().getList().getCount(query);
        }, LegacyMetrics::network);
        Metrics.register(ID + ":fluid_stock", "minecraft:item/water_bucket", (tile, filter) -> {
            INetwork net = network(tile);
            if (net == null || !StockFilter.fluid(filter)) return -1;
            net.minecraft.fluid.Fluid fluid = ForgeRegistries.FLUIDS.containsKey(new ResourceLocation(filter))
                    ? ForgeRegistries.FLUIDS.getValue(new ResourceLocation(filter)) : null;
            if (fluid == null) return -1;
            FluidStack query = new FluidStack(fluid, 1);
            return net.getFluidStorageCache().getList().getCount(query);
        }, LegacyMetrics::network);
        shared("online", n -> 1);
        shared("devices", n -> n.getNodeGraph().all().size());
        shared("power", n -> n.getEnergyStorage().getEnergyStored());
        shared("power_capacity", n -> n.getEnergyStorage().getMaxEnergyStored());
        shared("demand", INetwork::getEnergyUsage);
        shared("patterns", n -> n.getCraftingManager().getPatterns().size());
        shared("jobs", n -> n.getCraftingManager().getTasks().size());
    }

    private static INetwork network(TileEntity tile) {
        if (!(tile.getLevel() instanceof ServerWorld) || !(tile instanceof INetworkNodeProxy)) return null;
        ServerWorld world = (ServerWorld)tile.getLevel();
        INetwork net = API.instance().getNetworkManager(world).getNetwork(tile.getBlockPos());
        if (net == null) {
            INetworkNode node = API.instance().getNetworkNodeManager(world).getNode(tile.getBlockPos());
            if (node == null || !node.isActive()) return null;
            net = node.getNetwork();
        }
        return net != null && net.canRun() ? net : null;
    }

    private static void shared(String name, java.util.function.ToLongFunction<INetwork> probe) {
        Metrics.register(ID + ":" + name, "minecraft:item/redstone", (tile, filter) -> {
            INetwork net = network(tile);
            return filter.isEmpty() && net != null ? probe.applyAsLong(net) : -1;
        }, LegacyMetrics::network);
    }
}
