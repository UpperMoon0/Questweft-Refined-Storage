package dev.nstut.questweft.refined_storage;

import dev.nstut.questweft.api.Processing;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import com.raoulvdberge.refinedstorage.api.autocrafting.ICraftingPattern;
import com.raoulvdberge.refinedstorage.api.network.INetwork;
import com.raoulvdberge.refinedstorage.api.network.node.INetworkNode;
import com.raoulvdberge.refinedstorage.api.network.node.INetworkNodeProxy;
import net.minecraft.util.NonNullList;
import net.minecraft.world.WorldServer;

public final class CraftCredit {
    private CraftCredit() {}

    public static void finish(INetwork network, ICraftingPattern pattern, NonNullList<ItemStack> inputs,
                              ItemStack output, Object operation) {
        if (output.isEmpty() || !(pattern.getContainer() instanceof INetworkNode)) return;
        INetworkNode source = (INetworkNode)pattern.getContainer();
        if (source.getNetwork() != network || !(source.getWorld() instanceof WorldServer)) return;
        WorldServer world = (WorldServer)source.getWorld();
        if (!world.isBlockLoaded(source.getPos())) return;
        TileEntity tile = world.getTileEntity(source.getPos());
        if (!(tile instanceof INetworkNodeProxy) || ((INetworkNodeProxy<?>)tile).getNode() != source) return;
        for (ItemStack input : inputs) {
            if (input.isEmpty()) continue;
            Processing.record(tile, "questweft_refined_storage:internal_craft", operation, null, input, output);
            return;
        }
    }

    public static void order(boolean drained, com.raoulvdberge.refinedstorage.api.autocrafting.task.ICraftingTask task,
                             INetwork network) {
        // update() also returns true when required resources are missing.
        if (!drained || task.hasMissing() || task.getCompletionPercentage() != 100 || task.getQuantity() <= 0) return;
        ICraftingPattern pattern = task.getPattern();
        ItemStack output = task.getRequested().getItem();
        if (output == null || output.isEmpty() || pattern == null || pattern.isProcessing()
                || !(pattern.getContainer() instanceof INetworkNode)) return;
        INetworkNode source = (INetworkNode)pattern.getContainer();
        if (!source.canUpdate() || source.getNetwork() != network || !(source.getWorld() instanceof WorldServer)) return;
        WorldServer world = (WorldServer)source.getWorld();
        if (!world.isBlockLoaded(source.getPos())) return;
        TileEntity tile = world.getTileEntity(source.getPos());
        if (!(tile instanceof INetworkNodeProxy) || ((INetworkNodeProxy<?>)tile).getNode() != source) return;
        Processing.record(tile, "questweft_refined_storage:completed_job", task, null, ItemStack.EMPTY, output);
    }
}
