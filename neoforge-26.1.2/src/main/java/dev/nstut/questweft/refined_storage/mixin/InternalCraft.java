package dev.nstut.questweft.refined_storage.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.refinedmods.refinedstorage.api.autocrafting.task.TaskListener;
import com.refinedmods.refinedstorage.api.network.autocrafting.AutocraftingNetworkComponent;
import com.refinedmods.refinedstorage.api.network.impl.node.patternprovider.PatternProviderNetworkNode;
import com.refinedmods.refinedstorage.api.resource.list.ResourceList;
import com.refinedmods.refinedstorage.common.autocrafting.autocrafter.AutocrafterBlockEntity;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import dev.nstut.questweft.api.Processing;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.refinedmods.refinedstorage.api.autocrafting.task.InternalTaskPattern", remap = false)
abstract class InternalCraft implements dev.nstut.questweft.refined_storage.IterationReceipt {
    @org.spongepowered.asm.mixin.Unique private Object questweft$iteration;

    @Override public Object questweft$lastIteration() {
        return questweft$iteration;
    }

    // The early IDLE return never reaches useIteration. Both outputs and byproducts are committed here.
    @Inject(method = "step", require = 1, allow = 1, at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lcom/refinedmods/refinedstorage/api/autocrafting/task/InternalTaskPattern;useIteration()Lcom/refinedmods/refinedstorage/api/autocrafting/task/PatternStepResult;"))
    private void questweft$craft(CallbackInfoReturnable<?> callback,
                                 @Local(argsOnly = true) TaskListener listener,
                                 @Local(ordinal = 1) ResourceList consumed) {
        questweft$iteration = new Object();
        if (!(listener instanceof PatternProviderNetworkNode owner) || owner.getNetwork() == null) return;
        var pattern = ((PatternAccess) this).questweft$pattern();
        // A nested pattern can execute on a different provider from the task owner.
        var provider = owner.getNetwork().getComponent(AutocraftingNetworkComponent.class).getProviderByPattern(pattern);
        if (!(provider instanceof PatternProviderNetworkNode node) || !node.isActive()
                || !(((ProviderAccess) node).questweft$machine() instanceof AutocrafterBlockEntity machine)) return;
        var output = pattern.layout().outputs().getFirst().resource();
        if (!(output instanceof ItemResource item)) return;
        var input = consumed.getAll().stream().filter(ItemResource.class::isInstance)
                .map(ItemResource.class::cast).findFirst().map(ItemResource::toItemStack).orElse(ItemStack.EMPTY);
        // RS stores the pattern UUID and layout, but no Minecraft recipe ID.
        Processing.record(machine, "questweft_refined_storage:internal_craft", questweft$iteration, null, input, item.toItemStack());
    }
}
