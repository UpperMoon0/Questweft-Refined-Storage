package dev.nstut.questweft.refined_storage.mixin;

import dev.nstut.questweft.refined_storage.Traffic;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import com.refinedmods.refinedstorage.api.network.node.INetworkNode;
import net.minecraft.world.item.ItemStack;
import com.refinedmods.refinedstorage.apiimpl.network.node.ExporterNetworkNode;
import net.minecraftforge.items.IItemHandler;

@Mixin(value = ExporterNetworkNode.class, remap = false)
abstract class ExportTraffic {
    @Redirect(method = "update", require = 1, allow = 1, at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraftforge/items/ItemHandlerHelper;insertItem(Lnet/minecraftforge/items/IItemHandler;Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack questweft$export(IItemHandler handler, ItemStack stack, boolean simulate) {
        return Traffic.deliver(handler, stack, simulate, (INetworkNode)(Object)this);
    }

    @Redirect(method = "update", require = 1, allow = 1, at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraftforge/fluids/capability/IFluidHandler;fill(Lnet/minecraftforge/fluids/FluidStack;Lnet/minecraftforge/fluids/capability/IFluidHandler$FluidAction;)I"))
    private int questweft$exportFluid(IFluidHandler handler, FluidStack stack, IFluidHandler.FluidAction action) {
        int size = stack.getAmount();
        int filled = handler.fill(stack, action);
        if (action.execute()) Traffic.record((INetworkNode)(Object)this, size, filled, true);
        return filled;
    }
}
