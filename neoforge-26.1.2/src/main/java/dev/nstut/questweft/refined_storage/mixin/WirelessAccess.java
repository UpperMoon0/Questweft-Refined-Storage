package dev.nstut.questweft.refined_storage.mixin;

import com.refinedmods.refinedstorage.common.api.support.network.item.NetworkItemContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "com.refinedmods.refinedstorage.common.grid.WirelessGrid", remap = false)
public interface WirelessAccess {
    @Accessor("context") NetworkItemContext questweft$context();
}
