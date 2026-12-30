package dev.nstut.questweft.refined_storage.mixin;

import com.refinedmods.refinedstorage.api.network.INetwork;
import com.refinedmods.refinedstorage.api.network.node.INetworkNode;
import com.refinedmods.refinedstorage.api.autocrafting.ICraftingPatternContainer;
import com.refinedmods.refinedstorage.apiimpl.autocrafting.task.v6.CraftingTask;
import dev.nstut.questweft.api.Processing;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CraftingTask.class, remap = false)
abstract class OrderCompletion {
    @Shadow @Final private INetwork network;
    @Shadow private int currentStep;
    @Shadow private int totalSteps;
    @Unique private boolean questweft$closed;

    @Inject(method = "onCancelled", at = @At("HEAD"), require = 1)
    private void questweft$cancel(org.spongepowered.asm.mixin.injection.callback.CallbackInfo info) {
        questweft$closed = true;
    }

    @Inject(method = "update", at = @At("RETURN"), require = 2, allow = 2)
    private void questweft$finish(CallbackInfoReturnable<Boolean> result) {
        // A true return follows both internal buffers draining. The manager removes the task immediately.
        if (!result.getReturnValueZ() || questweft$closed || totalSteps <= 0 || currentStep != totalSteps) return;
        questweft$closed = true;
        CraftingTask task = (CraftingTask)(Object)this;
        ItemStack output = task.getRequested().getItem();
        if (task.getQuantity() <= 0 || task.getPattern() == null || !task.getPattern().isValid()) return;
        ICraftingPatternContainer container = task.getPattern().getContainer();
        if (!(container instanceof INetworkNode source) || source.getNetwork() != network
                || !(source.getLevel() instanceof ServerLevel level)) return;
        var pos = source.getPos();
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return;
        var machine = chunk.getBlockEntity(pos);
        if (machine == null || com.refinedmods.refinedstorage.apiimpl.API.instance()
                .getNetworkNodeManager(level).getNode(pos) != source) return;
        if (!source.isActive()) return;
        var pattern = dev.nstut.questweft.refined_storage.PatternKey.of(task.getPattern().getStack());
        if (output != null && !output.isEmpty()) {
            String metric = task.getPattern().isProcessing() ? "processing_order" : "completed_job";
            Processing.record(machine, "questweft_refined_storage:" + metric, task, pattern, ItemStack.EMPTY, output);
        } else {
            var fluid = task.getRequested().getFluid();
            if (fluid == null || fluid.isEmpty()) return;
            var key = net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(fluid.getFluid());
            Processing.recordFluid(machine, "questweft_refined_storage:fluid_jobs", task, pattern, key.toString(), 1L);
            Processing.recordFluid(machine, "questweft_refined_storage:fluid_order", task, pattern,
                    key.toString(), task.getQuantity());
        }
    }
}
