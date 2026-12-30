package dev.nstut.questweft.refined_storage.mixin;

import com.refinedmods.refinedstorage.api.autocrafting.ICraftingPatternContainer;
import com.refinedmods.refinedstorage.api.network.INetwork;
import com.refinedmods.refinedstorage.api.network.node.INetworkNode;
import com.refinedmods.refinedstorage.api.storage.disk.IStorageDisk;
import com.refinedmods.refinedstorage.apiimpl.autocrafting.task.v6.node.*;
import dev.nstut.questweft.api.Processing;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

import java.util.Iterator;
import java.util.List;

@Mixin(value = CraftingNode.class, remap = false)
abstract class InternalCraft {
    // RS 1.12.4 reaches this notification after consuming the inputs, inserting the result
    // and byproducts and advancing the operation counter. Processing patterns use another class.
    @Inject(method = "update", locals = LocalCapture.CAPTURE_FAILHARD, require = 1, allow = 1,
            at = @At(value = "INVOKE", target = "Lcom/refinedmods/refinedstorage/apiimpl/autocrafting/task/v6/node/NodeListener;onSingleDone(Lcom/refinedmods/refinedstorage/apiimpl/autocrafting/task/v6/node/Node;)V"))
    private void questweft$committed(INetwork network, int ticks, NodeList nodes, IStorageDisk<ItemStack> items,
                                      IStorageDisk<FluidStack> fluids, NodeListener listener, CallbackInfo info,
                                      Iterator<?> containers, ICraftingPatternContainer container, int interval,
                                      int index, List<ItemStack> simulated, List<ItemStack> consumed, ItemStack output) {
        if (output.isEmpty() || !(container instanceof INetworkNode source) || source.getNetwork() != network
                || !(source.getLevel() instanceof ServerLevel level)) return;
        var pos = source.getPos();
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return;
        var machine = chunk.getBlockEntity(pos);
        if (machine == null || com.refinedmods.refinedstorage.apiimpl.API.instance()
                .getNetworkNodeManager(level).getNode(pos) != source) return;
        for (var input : consumed) {
            if (!input.isEmpty()) {
                Object token = new Object();
                var key = dev.nstut.questweft.refined_storage.PatternKey.of(((CraftingNode)(Object)this).getPattern().getStack());
                Processing.record(machine, "questweft_refined_storage:internal_craft", token, key, input, output);
                Processing.recordUnits(machine, "questweft_refined_storage:internal_units", token, key, input, output);
                return;
            }
        }
    }
}
