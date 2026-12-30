package dev.nstut.questweft.refined_storage.mixin;

import com.refinedmods.refinedstorage.api.autocrafting.task.*;
import com.refinedmods.refinedstorage.api.network.impl.node.patternprovider.PatternProviderNetworkNode;
import com.refinedmods.refinedstorage.api.storage.root.RootStorage;
import com.refinedmods.refinedstorage.common.autocrafting.autocrafter.AutocrafterBlockEntity;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import dev.nstut.questweft.api.Processing;
import dev.nstut.questweft.refined_storage.CompletedOrder;
import dev.nstut.questweft.refined_storage.PendingExternal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TaskImpl.class, remap = false)
abstract class OrderCompletion implements dev.nstut.questweft.refined_storage.OrderReceipt {
    @org.spongepowered.asm.mixin.Shadow @org.spongepowered.asm.mixin.Final
    private java.util.List<?> completedPatterns;

    @org.spongepowered.asm.mixin.Unique private boolean questweft$reported;

    @Override public boolean questweft$reportedOrder() {
        return questweft$reported;
    }

    @Inject(method = "step", require = 1, allow = 1, at = @At("RETURN"))
    private void questweft$finish(RootStorage storage, ExternalPatternSinkProvider sinks, StepBehavior behavior,
                                   TaskListener listener, CallbackInfoReturnable<Boolean> result) {
        TaskImpl task = (TaskImpl)(Object)this;
        if (questweft$reported || !result.getReturnValueZ()
                || !(listener instanceof PatternProviderNetworkNode owner) || owner.getNetwork() == null
                || !owner.isActive() || !(behavior instanceof AutocrafterBlockEntity machine)
                || ((ProviderAccess)owner).questweft$machine() != machine
                || task.getAmount() <= 0) return;
        if (task.getState() == TaskState.RETURNING_INTERNAL_STORAGE) {
            for (Object stage : completedPatterns) {
                if (stage instanceof ExternalReceipt receipt && CompletedOrder.external(task, receipt.questweft$receipt())) {
                    PendingExternal.remember(machine, task);
                    break;
                }
            }
            return;
        }
        if (task.getState() != TaskState.COMPLETED) return;
        boolean restored = PendingExternal.take(machine, task);
        if (task.getResource() instanceof ItemResource item && CompletedOrder.committed(task, true)) {
            questweft$reported = true;
            Object operation = task;
            for (Object stage : completedPatterns) {
                if (!(stage instanceof dev.nstut.questweft.refined_storage.IterationReceipt receipt)
                        || !(stage instanceof PatternAccess access) || !access.questweft$root()
                        || receipt.questweft$lastIteration() == null) continue;
                if (access.questweft$pattern().layout().outputs().stream().anyMatch(o -> item.equals(o.resource())))
                    operation = receipt.questweft$lastIteration();
            }
            Processing.recordQuantity(machine, "questweft_refined_storage:completed_job", operation,
                    item.toItemStack(), 1);
            return;
        }
        var finalState = task.createSnapshot();
        if (finalState.cancelled() || !finalState.patterns().isEmpty()
                || !finalState.initialRequirements().isEmpty() || !finalState.internalStorage().isEmpty()) return;
        boolean verified = restored;
        for (Object stage : completedPatterns) {
            if (stage instanceof ExternalReceipt receipt && CompletedOrder.external(task, receipt.questweft$receipt())) {
                verified = true;
                break;
            }
        }
        if (!verified) return;
        questweft$reported = true;
        if (task.getResource() instanceof ItemResource item) {
            Processing.recordQuantity(machine, "questweft_refined_storage:completed_external_job",
                    task, item.toItemStack(), 1);
        } else if (task.getResource() instanceof com.refinedmods.refinedstorage.common.support.resource.FluidResource fluid) {
            Processing.recordFluid(machine, "questweft_refined_storage:completed_fluid_job", task,
                    net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(fluid.fluid()).toString(), 1);
        }
    }
}
