package dev.nstut.questweft.refined_storage;

import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.impl.node.AbstractNetworkNode;
import com.refinedmods.refinedstorage.api.network.impl.node.exporter.ExporterNetworkNode;
import com.refinedmods.refinedstorage.api.network.impl.node.importer.ImporterNetworkNode;
import com.refinedmods.refinedstorage.api.network.node.GraphNetworkComponent;
import com.refinedmods.refinedstorage.api.network.node.NetworkNodeActor;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import com.refinedmods.refinedstorage.common.support.resource.FluidResource;
import com.refinedmods.refinedstorage.api.network.energy.EnergyNetworkComponent;
import com.refinedmods.refinedstorage.common.api.support.network.InWorldNetworkNodeContainer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import java.util.Map;
import java.util.WeakHashMap;

/** One bounded history per moving device. Active graph membership determines attribution. */
public final class Traffic {
    private static final Map<AbstractNetworkNode, TransferWindow> WINDOWS = new WeakHashMap<>();
    private static final Map<AbstractNetworkNode, TransferWindow> FLUIDS = new WeakHashMap<>();
    private static final Map<EnergyNetworkComponent, TransferWindow> ENERGY = new WeakHashMap<>();
    private Traffic() {}

    public static void extracted(EnergyNetworkComponent component, long amount) {
        if (amount <= 0) return;
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread() || server.overworld() == null) return;
        ENERGY.computeIfAbsent(component, key -> new TransferWindow())
                .add(component, server.overworld().getGameTime(), amount);
    }

    static long consumption(Network network) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread()) return -1;
        var component = network.getComponent(EnergyNetworkComponent.class);
        var history = ENERGY.get(component);
        return history == null ? 0 : history.read(component, server.overworld().getGameTime());
    }

    public static void record(Actor actor, ResourceKey resource, long accepted, boolean inbound) {
        if (accepted <= 0 || (!(resource instanceof ItemResource) && !(resource instanceof FluidResource))
                || !(actor instanceof NetworkNodeActor source)
                || !(source.networkNode() instanceof AbstractNetworkNode node) || !node.isActive()
                || !(inbound ? node instanceof ImporterNetworkNode : node instanceof ExporterNetworkNode)) return;
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread() || node.getNetwork() == null) return;
        (resource instanceof FluidResource ? FLUIDS : WINDOWS).computeIfAbsent(node, key -> new TransferWindow())
                .add(node.getNetwork(), server.overworld().getGameTime(), accepted);
    }

    static long read(Network network, boolean inbound) {
        return read(network, inbound, WINDOWS);
    }

    static long fluid(Network network, boolean inbound) {
        return read(network, inbound, FLUIDS);
    }

    private static long read(Network network, boolean inbound, Map<AbstractNetworkNode, TransferWindow> histories) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread()) return -1;
        long total = 0;
        for (var entry : network.getComponent(GraphNetworkComponent.class).getContainers()) {
            if (entry instanceof InWorldNetworkNodeContainer world && world.isRemoved()) continue;
            if (!(entry.getNode() instanceof AbstractNetworkNode node)) continue;
            if (node.getNetwork() != network || !node.isActive()
                    || !(inbound ? node instanceof ImporterNetworkNode : node instanceof ExporterNetworkNode)) continue;
            TransferWindow history = histories.get(node);
            if (history == null) continue;
            long count = history.read(network, server.overworld().getGameTime());
            if (count < 0 || count > Long.MAX_VALUE - total) return -1;
            total += count;
        }
        return total;
    }
}
