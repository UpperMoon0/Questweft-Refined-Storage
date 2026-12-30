package dev.nstut.questweft.refined_storage.mixin;

import dev.nstut.questweft.refined_storage.Traffic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = com.refinedmods.refinedstorage.apiimpl.network.Network.class, remap = false)
abstract class EnergyUse {
    @Redirect(method = "update", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lcom/refinedmods/refinedstorage/energy/BaseEnergyStorage;extractEnergyBypassCanExtract(IZ)V"))
    private void questweft$consume(com.refinedmods.refinedstorage.energy.BaseEnergyStorage energy, int usage, boolean simulate) {
        int before = energy.getEnergyStored();
        energy.extractEnergyBypassCanExtract(usage, simulate);
        if (!simulate) Traffic.energy((com.refinedmods.refinedstorage.api.network.INetwork)(Object)this,
                before - energy.getEnergyStored());
    }
}
