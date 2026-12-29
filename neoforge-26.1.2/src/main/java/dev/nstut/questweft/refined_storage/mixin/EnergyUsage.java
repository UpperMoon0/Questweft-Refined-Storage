package dev.nstut.questweft.refined_storage.mixin;

import com.refinedmods.refinedstorage.api.network.energy.EnergyNetworkComponent;
import com.refinedmods.refinedstorage.api.network.impl.energy.EnergyNetworkComponentImpl;
import dev.nstut.questweft.refined_storage.Traffic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = EnergyNetworkComponentImpl.class, remap = false)
abstract class EnergyUsage {
    // RS returns the sum actually drawn from providers. No idle estimates or storage deltas.
    @Inject(method = "extract(J)J", at = @At("RETURN"), require = 1)
    private void questweft$draw(long requested, CallbackInfoReturnable<Long> result) {
        Traffic.extracted((EnergyNetworkComponent)(Object)this, result.getReturnValueJ());
    }
}
