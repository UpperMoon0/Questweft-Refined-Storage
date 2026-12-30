package dev.nstut.questweft.refined_storage;

import com.refinedmods.refinedstorage.api.network.node.INetworkNode;
import com.refinedmods.refinedstorage.api.network.INetwork;
import com.refinedmods.refinedstorage.apiimpl.network.node.ImporterNetworkNode;
import com.refinedmods.refinedstorage.apiimpl.network.node.ExporterNetworkNode;
import net.minecraft.world.item.ItemStack;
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
        record(node, size, accepted, false);
    }

    public static void record(INetworkNode node, int size, int accepted, boolean fluid) {
        if (accepted <= 0 || accepted > size || node.getNetwork() == null || !node.isActive()) return;
        (fluid ? FLUIDS : WINDOWS).computeIfAbsent(node, key -> new TransferWindow()).add(node.getNetwork(), node.getLevel().getGameTime(), accepted);
    }

    static long read(INetwork network, boolean inbound) {
        return read(network, inbound, false);
    }

    public static void debit(INetwork network, int amount) {
        if (amount > 0) ENERGY.computeIfAbsent(network, ignored -> new TransferWindow())
                .add(network, network.getLevel().getGameTime(), amount);
    }

    static long energy(INetwork network) {
        var window = ENERGY.get(network);
        return window == null ? 0 : window.read(network, network.getLevel().getGameTime());
    }

    static long read(INetwork network, boolean inbound, boolean fluid) {
        long total = 0;
        for (com.refinedmods.refinedstorage.api.network.INetworkNodeGraphEntry entry : network.getNodeGraph().all()) {
            INetworkNode node = entry.getNode();
            if (node.getNetwork() != network || !node.isActive()
                    || !(inbound ? node instanceof ImporterNetworkNode : node instanceof ExporterNetworkNode)) continue;
            TransferWindow history = (fluid ? FLUIDS : WINDOWS).get(node);
            if (history == null) continue;
            long count = history.read(network, node.getLevel().getGameTime());
            if (count < 0 || count > Long.MAX_VALUE - total) return -1;
            total += count;
        }
        return total;
    }
}
