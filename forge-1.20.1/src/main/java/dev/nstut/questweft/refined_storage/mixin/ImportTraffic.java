package dev.nstut.questweft.refined_storage.mixin;

import dev.nstut.questweft.refined_storage.Traffic;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import com.refinedmods.refinedstorage.api.network.node.INetworkNode;
import net.minecraft.world.item.ItemStack;
import com.refinedmods.refinedstorage.apiimpl.network.node.ImporterNetworkNode;
import com.refinedmods.refinedstorage.api.network.INetwork;

@Mixin(value = ImporterNetworkNode.class, remap = false)
abstract class ImportTraffic {
    @Redirect(method = "update", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lcom/refinedmods/refinedstorage/api/network/INetwork;insertItemTracked(Lnet/minecraft/world/item/ItemStack;I)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack questweft$import(INetwork network, ItemStack stack, int size) {
        return Traffic.accept(network, stack, size, (INetworkNode)(Object)this);
    }

    @Redirect(method = "update", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lcom/refinedmods/refinedstorage/api/network/INetwork;insertFluidTracked(Lnet/minecraftforge/fluids/FluidStack;I)Lnet/minecraftforge/fluids/FluidStack;"))
    private FluidStack questweft$importFluid(INetwork network, FluidStack stack, int size) {
        var rest = network.insertFluidTracked(stack, size);
        Traffic.record((INetworkNode)(Object)this, size, size - rest.getAmount(), true);
        return rest;
    }
}
