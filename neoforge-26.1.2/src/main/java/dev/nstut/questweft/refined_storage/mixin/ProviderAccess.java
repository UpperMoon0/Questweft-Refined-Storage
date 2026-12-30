package dev.nstut.questweft.refined_storage.mixin;

import com.refinedmods.refinedstorage.api.autocrafting.task.StepBehavior;
import com.refinedmods.refinedstorage.api.network.impl.node.patternprovider.PatternProviderNetworkNode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = PatternProviderNetworkNode.class, remap = false)
public interface ProviderAccess {
    @Accessor("stepBehavior") StepBehavior questweft$machine();
}
