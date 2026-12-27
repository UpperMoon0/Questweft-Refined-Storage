package dev.nstut.questweft.refined_storage;

import com.refinedmods.refinedstorage.api.core.component.ComponentMapFactory;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.NetworkComponent;
import com.refinedmods.refinedstorage.api.network.impl.NetworkImpl;
import com.refinedmods.refinedstorage.api.network.impl.node.GraphNetworkComponentImpl;
import com.refinedmods.refinedstorage.api.network.impl.node.SimpleNetworkNode;
import com.refinedmods.refinedstorage.api.network.node.GraphNetworkComponent;
import com.refinedmods.refinedstorage.api.network.node.container.NetworkNodeContainer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DemandTest {
    @Test void activeNodesTrackGraphChangesWithoutOverflow() {
        var components = new ComponentMapFactory<NetworkComponent, Network>();
        components.addFactory(GraphNetworkComponent.class, GraphNetworkComponentImpl::new);
        var network = new NetworkImpl(components);
        var first = new SimpleNetworkNode(13);
        var second = new SimpleNetworkNode(23);
        NetworkNodeContainer a = () -> first;
        NetworkNodeContainer b = () -> second;
        network.addContainer(a);
        network.addContainer(b);
        assertEquals(0, Demand.idleDemand(network));
        first.setActive(true);
        second.setActive(true);
        assertEquals(36, Demand.idleDemand(network));
        second.setEnergyUsage(Long.MAX_VALUE);
        assertEquals(-1, Demand.idleDemand(network));
        network.removeContainer(b);
        assertEquals(13, Demand.idleDemand(network));
        first.setActive(false);
        assertEquals(0, Demand.idleDemand(network));
    }
}
