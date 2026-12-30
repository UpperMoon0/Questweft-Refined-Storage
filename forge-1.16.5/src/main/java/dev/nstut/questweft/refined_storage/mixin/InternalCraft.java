package dev.nstut.questweft.refined_storage.mixin;

import com.refinedmods.refinedstorage.api.autocrafting.ICraftingPatternContainer;
import com.refinedmods.refinedstorage.api.network.INetwork;
import com.refinedmods.refinedstorage.api.network.node.INetworkNode;
import com.refinedmods.refinedstorage.api.storage.disk.IStorageDisk;
import com.refinedmods.refinedstorage.apiimpl.autocrafting.task.v6.node.*;
import dev.nstut.questweft.api.Processing;
import dev.nstut.questweft.refined_storage.PatternKey;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Redirect;
import com.refinedmods.refinedstorage.api.util.Action;
import com.refinedmods.refinedstorage.apiimpl.autocrafting.task.v6.IoUtil;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

import java.util.Iterator;
import java.util.List;

@Mixin(value = CraftingNode.class, remap = false)
abstract class InternalCraft {
    @Unique private List<ItemStack> questweft$consumed;

    // In 1.9.18 only the simulate call's return value is read. Preserve the result of
    // the actual extraction for attribution after the byproducts have been committed.
    @Redirect(method = "update", require = 1, allow = 1, at = @At(value = "INVOKE", ordinal = 1,
            target = "Lcom/refinedmods/refinedstorage/apiimpl/autocrafting/task/v6/IoUtil;extractFromInternalItemStorage(Ljava/util/List;Lcom/refinedmods/refinedstorage/api/storage/disk/IStorageDisk;Lcom/refinedmods/refinedstorage/api/util/Action;)Ljava/util/List;"))
    private List<ItemStack> questweft$extract(List<ItemStack> requested, IStorageDisk<ItemStack> disk, Action action) {
        List<ItemStack> actual = IoUtil.extractFromInternalItemStorage(requested, disk, action);
        questweft$consumed = action == Action.PERFORM ? actual : null;
        return actual;
    }

    @Inject(method = "update", locals = LocalCapture.CAPTURE_FAILHARD, require = 1, allow = 1,
            at = @At(value = "INVOKE", target = "Lcom/refinedmods/refinedstorage/apiimpl/autocrafting/task/v6/node/NodeListener;onSingleDone(Lcom/refinedmods/refinedstorage/apiimpl/autocrafting/task/v6/node/Node;)V"))
    private void questweft$committed(INetwork network, int ticks, NodeList nodes, IStorageDisk<ItemStack> items,
                                      IStorageDisk<FluidStack> fluids, NodeListener listener, CallbackInfo info,
                                      Iterator<?> containers, ICraftingPatternContainer container, int interval,
                                      int index, ItemStack output) {
        List<ItemStack> consumed = questweft$consumed;
        questweft$consumed = null;
        if (output.isEmpty() || consumed == null || !(container instanceof INetworkNode)) return;
        INetworkNode source = (INetworkNode)container;
        if (source.getNetwork() != network || !(source.getWorld() instanceof ServerWorld)) return;
        ServerWorld level = (ServerWorld)source.getWorld();
        net.minecraft.util.math.BlockPos pos = source.getPos();
        net.minecraft.world.chunk.Chunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return;
        net.minecraft.tileentity.TileEntity machine = chunk.getBlockEntity(pos);
        if (machine == null || com.refinedmods.refinedstorage.apiimpl.API.instance()
                .getNetworkNodeManager(level).getNode(pos) != source) return;
        for (ItemStack input : consumed) {
            if (!input.isEmpty()) {
                Processing.record(machine, "questweft_refined_storage:internal_craft",
                        consumed, PatternKey.of(((CraftingNode)(Object)this).getPattern().getStack()), input, output);
                return;
            }
        }
    }
}
