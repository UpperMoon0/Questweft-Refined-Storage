package dev.nstut.questweft.refined_storage;

import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.impl.node.AbstractNetworkNode;
import com.refinedmods.refinedstorage.api.network.node.GraphNetworkComponent;

final class Demand {
    private Demand() {}

    static long idleDemand(Network network) {
        long demand = 0;
        for (var c : network.getComponent(GraphNetworkComponent.class).getContainers()) {
            if (c.getNode() instanceof AbstractNetworkNode node && node.isActive()) {
                long usage = node.getEnergyUsage();
                if (usage < 0 || usage > Long.MAX_VALUE - demand) return -1;
                demand += usage;
            }
        }
        return demand;
    }
}
