package dev.nstut.questweft.refined_storage.mixin;

import com.refinedmods.refinedstorage.api.autocrafting.task.*;
import com.refinedmods.refinedstorage.api.network.impl.node.patternprovider.PatternProviderNetworkNode;
import com.refinedmods.refinedstorage.api.storage.root.RootStorage;
import com.refinedmods.refinedstorage.common.autocrafting.autocrafter.AutocrafterBlockEntity;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import dev.nstut.questweft.api.Processing;
import dev.nstut.questweft.refined_storage.CompletedOrder;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TaskImpl.class, remap = false)
abstract class OrderCompletion implements dev.nstut.questweft.refined_storage.OrderReceipt {
    @org.spongepowered.asm.mixin.Unique private boolean questweft$reported;

    @Override public boolean questweft$reportedOrder() {
        return questweft$reported;
    }

    @Inject(method = "step", require = 1, allow = 1, at = @At("RETURN"))
    private void questweft$finish(RootStorage storage, ExternalPatternSinkProvider sinks, StepBehavior behavior,
                                   TaskListener listener, CallbackInfoReturnable<Boolean> result) {
        TaskImpl task = (TaskImpl)(Object)this;
        if (questweft$reported || !result.getReturnValueZ() || task.getState() != TaskState.COMPLETED
                || !(listener instanceof PatternProviderNetworkNode owner) || owner.getNetwork() == null
                || !owner.isActive() || !(behavior instanceof AutocrafterBlockEntity machine)
                || ((ProviderAccess)owner).questweft$machine() != machine
                || !(task.getResource() instanceof ItemResource item) || !CompletedOrder.committed(task, true)) return;
        questweft$reported = true;
        Processing.record(machine, "questweft_refined_storage:completed_job", task, null,
                ItemStack.EMPTY, item.toItemStack());
    }
}
