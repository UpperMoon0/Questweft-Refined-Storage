package dev.nstut.questweft.refined_storage.mixin;

import com.refinedmods.refinedstorage.api.autocrafting.Pattern;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "com.refinedmods.refinedstorage.api.autocrafting.task.AbstractTaskPattern", remap = false)
public interface PatternAccess {
    @Accessor("pattern") Pattern questweft$pattern();
}
