package dev.nstut.questweft.refined_storage.mixin;

import dev.nstut.questweft.refined_storage.Traffic;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = com.refinedmods.refinedstorage.apiimpl.network.node.ImporterNetworkNode.class, remap = false)
abstract class FluidImport {
    @Redirect(method = "update", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/fluids/capability/IFluidHandler;drain(Lnet/minecraftforge/fluids/FluidStack;Lnet/minecraftforge/fluids/capability/IFluidHandler$FluidAction;)Lnet/minecraftforge/fluids/FluidStack;"))
    private FluidStack questweft$move(IFluidHandler tank, FluidStack stack, IFluidHandler.FluidAction mode) {
        int offered = stack.getAmount();
        FluidStack result = tank.drain(stack, mode);
        if (mode.execute()) Traffic.fluid((com.refinedmods.refinedstorage.api.network.node.INetworkNode)(Object)this, offered, result.getAmount());
        return result;
    }
}
