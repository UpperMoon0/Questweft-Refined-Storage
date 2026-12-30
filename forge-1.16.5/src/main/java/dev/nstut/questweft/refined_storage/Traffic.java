package dev.nstut.questweft.refined_storage;

import com.refinedmods.refinedstorage.api.network.node.INetworkNode;
import com.refinedmods.refinedstorage.api.network.INetwork;
import com.refinedmods.refinedstorage.apiimpl.network.node.ImporterNetworkNode;
import com.refinedmods.refinedstorage.apiimpl.network.node.ExporterNetworkNode;
import net.minecraft.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.Map;
import java.util.WeakHashMap;

/** One bounded history per moving device. Active graph membership determines attribution. */
public final class Traffic {
    private static final Map<INetworkNode, TransferWindow> WINDOWS = new WeakHashMap<>();
    private static final Map<INetworkNode, TransferWindow> FLUIDS = new WeakHashMap<>();
    private static final Map<INetwork, TransferWindow> ENERGY = new WeakHashMap<>();

    public static void energy(INetwork network, int delta) {
        if (delta > 0) ENERGY.computeIfAbsent(network, n -> new TransferWindow())
                .add(network, network.getWorld().getGameTime(), delta);
    }

    static long energyRead(INetwork network) {
        TransferWindow history = ENERGY.get(network);
        return history == null ? 0 : history.read(network, network.getWorld().getGameTime());
    }

    public static void fluid(INetworkNode node, int offered, int moved) {
        if (moved <= 0 || moved > offered || node.getNetwork() == null || !node.isActive()) return;
        FLUIDS.computeIfAbsent(node, key -> new TransferWindow())
                .add(node.getNetwork(), node.getWorld().getGameTime(), moved);
    }

    private Traffic() {}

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
        int accepted = size - (remainder == null ? 0 : remainder.getCount());
        if (accepted <= 0 || accepted > size || node.getNetwork() == null || !node.isActive()) return;
        WINDOWS.computeIfAbsent(node, key -> new TransferWindow()).add(node.getNetwork(), node.getWorld().getGameTime(), accepted);
    }

    static long read(INetwork network, boolean inbound) {
        return total(network, inbound, WINDOWS);
    }

    static long fluidRead(INetwork network, boolean inbound) {
        return total(network, inbound, FLUIDS);
    }

    private static long total(INetwork network, boolean inbound, Map<INetworkNode, TransferWindow> windows) {
        long total = 0;
        for (com.refinedmods.refinedstorage.api.network.INetworkNodeGraphEntry entry : network.getNodeGraph().all()) {
            INetworkNode node = entry.getNode();
            if (node.getNetwork() != network || !node.isActive()
                    || !(inbound ? node instanceof ImporterNetworkNode : node instanceof ExporterNetworkNode)) continue;
            TransferWindow history = windows.get(node);
            if (history == null) continue;
            long count = history.read(network, node.getWorld().getGameTime());
            if (count < 0 || count > Long.MAX_VALUE - total) return -1;
            total += count;
        }
        return total;
    }
}
