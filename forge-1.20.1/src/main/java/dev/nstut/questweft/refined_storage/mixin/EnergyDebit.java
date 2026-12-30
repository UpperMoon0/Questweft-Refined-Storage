package dev.nstut.questweft.refined_storage.mixin;

import com.refinedmods.refinedstorage.apiimpl.network.Network;
import com.refinedmods.refinedstorage.energy.BaseEnergyStorage;
import dev.nstut.questweft.refined_storage.Traffic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = Network.class, remap = false)
abstract class EnergyDebit {
    @Redirect(method = "update", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lcom/refinedmods/refinedstorage/energy/BaseEnergyStorage;extractEnergyBypassCanExtract(IZ)V"))
    private void questweft$debit(BaseEnergyStorage energy, int requested, boolean simulate) {
        int before = energy.getEnergyStored();
        energy.extractEnergyBypassCanExtract(requested, simulate);
        if (!simulate) Traffic.debit((Network)(Object)this, before - energy.getEnergyStored());
    }
}
