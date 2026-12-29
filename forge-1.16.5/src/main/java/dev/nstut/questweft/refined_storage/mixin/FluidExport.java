package dev.nstut.questweft.refined_storage.mixin;

import dev.nstut.questweft.refined_storage.Traffic;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = com.refinedmods.refinedstorage.apiimpl.network.node.ExporterNetworkNode.class, remap = false)
abstract class FluidExport {
    @Redirect(method = "update", require = 2, allow = 2, at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/fluids/capability/IFluidHandler;fill(Lnet/minecraftforge/fluids/FluidStack;Lnet/minecraftforge/fluids/capability/IFluidHandler$FluidAction;)I"))
    private int questweft$move(IFluidHandler tank, FluidStack stack, IFluidHandler.FluidAction mode) {
        int offered = stack.getAmount();
        int result = tank.fill(stack, mode);
        if (mode.execute()) Traffic.fluid((com.refinedmods.refinedstorage.api.network.node.INetworkNode)(Object)this, offered, result);
        return result;
    }
}
