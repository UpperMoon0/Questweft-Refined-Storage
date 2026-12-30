package dev.nstut.questweft.refined_storage.mixin;

import com.refinedmods.refinedstorage.common.api.grid.Grid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "com.refinedmods.refinedstorage.common.grid.AbstractGridContainerMenu", remap = false)
public interface MenuAccess {
    @Accessor("grid") Grid questweft$grid();
}
