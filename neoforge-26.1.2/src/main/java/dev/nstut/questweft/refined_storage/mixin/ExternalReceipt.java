package dev.nstut.questweft.refined_storage.mixin;

import com.refinedmods.refinedstorage.api.autocrafting.task.TaskSnapshot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(targets = "com.refinedmods.refinedstorage.api.autocrafting.task.ExternalTaskPattern", remap = false)
public interface ExternalReceipt {
    @Invoker("createSnapshot") TaskSnapshot.PatternSnapshot questweft$receipt();
}
