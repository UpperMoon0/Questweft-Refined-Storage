package dev.nstut.questweft.refined_storage;

import com.raoulvdberge.refinedstorage.api.network.node.INetworkNode;
import com.raoulvdberge.refinedstorage.api.network.INetwork;
import com.raoulvdberge.refinedstorage.apiimpl.network.node.NetworkNodeImporter;
import com.raoulvdberge.refinedstorage.apiimpl.network.node.NetworkNodeExporter;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import com.raoulvdberge.refinedstorage.api.energy.IEnergy;
import com.raoulvdberge.refinedstorage.api.util.Action;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.Map;
import java.util.WeakHashMap;

/** One bounded history per moving device. Active graph membership determines attribution. */
public final class Traffic {
    private static final Map<INetworkNode, TransferWindow> WINDOWS = new WeakHashMap<>();
    private static final Map<INetworkNode, TransferWindow> FLUIDS = new WeakHashMap<>();
    private static final Map<INetwork, TransferWindow> ENERGY = new WeakHashMap<>();
    private Traffic() {}

    public static int debit(IEnergy store, int requested, Action action, INetwork network) {
        if (action != Action.PERFORM) return store.extract(requested, action);
        int before = store.getStored();
        int result = store.extract(requested, action);
        long paid = (long) before - store.getStored();
        if (paid > 0) ENERGY.computeIfAbsent(network, key -> new TransferWindow())
                .add(network, network.world().getTotalWorldTime(), paid);
        return result;
    }

    static long energy(INetwork network) {
        TransferWindow history = ENERGY.get(network);
        return history == null ? 0 : history.read(network, network.world().getTotalWorldTime());
    }

    public static FluidStack acceptFluid(INetwork network, FluidStack stack, int size, INetworkNode node) {
        FluidStack remainder = network.insertFluidTracked(stack, size);
        record(node, size, size - (remainder == null ? 0 : remainder.amount), FLUIDS);
        return remainder;
    }

    public static int deliverFluid(IFluidHandler destination, FluidStack stack, boolean commit, INetworkNode node) {
        int offered = stack.amount;
        int accepted = destination.fill(stack, commit);
        if (commit) record(node, offered, accepted, FLUIDS);
        return accepted;
    }

    public static ItemStack accept(INetwork network, ItemStack stack, int size, INetworkNode node) {
        ItemStack remainder = network.insertItemTracked(stack, size);
        record(node, size, remainder);
        return remainder;
    }

    public static ItemStack deliver(IItemHandler destination, ItemStack stack, boolean simulate, INetworkNode node) {
        int size = stack.getCount();
        ItemStack remainder = ItemHandlerHelper.insertItem(destination, stack, simulate);
        if (!simulate) record(node, size, remainder);
        return remainder;
    }

    private static void record(INetworkNode node, int size, ItemStack remainder) {
        record(node, size, size - (remainder == null ? 0 : remainder.getCount()), WINDOWS);
    }

    private static void record(INetworkNode node, int size, int accepted, Map<INetworkNode, TransferWindow> history) {
        if (accepted <= 0 || accepted > size || node.getNetwork() == null || !node.canUpdate()) return;
        history.computeIfAbsent(node, key -> new TransferWindow()).add(node.getNetwork(), node.getWorld().getTotalWorldTime(), accepted);
    }

    static long read(INetwork network, boolean inbound) {
        return read(network, inbound, false);
    }

    static long read(INetwork network, boolean inbound, boolean fluid) {
        long total = 0;
        for (INetworkNode node : network.getNodeGraph().all()) {
            if (node.getNetwork() != network || !node.canUpdate()
                    || !(inbound ? node instanceof NetworkNodeImporter : node instanceof NetworkNodeExporter)) continue;
            TransferWindow history = (fluid ? FLUIDS : WINDOWS).get(node);
            if (history == null) continue;
            long count = history.read(network, node.getWorld().getTotalWorldTime());
            if (count < 0 || count > Long.MAX_VALUE - total) return -1;
            total += count;
        }
        return total;
    }
}
