package dev.nstut.questweft.refined_storage.mixin;

import dev.nstut.questweft.refined_storage.Traffic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import com.refinedmods.refinedstorage.api.network.impl.node.exporter.ExporterTransferStrategyImpl;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.*;

@Mixin(value = ExporterTransferStrategyImpl.class, remap = false)
abstract class ExportTraffic {
    @Redirect(method = "transfer", require = 1, allow = 1, at = @At(value = "INVOKE", ordinal = 1,
            target = "Lcom/refinedmods/refinedstorage/api/storage/InsertableStorage;insert(Lcom/refinedmods/refinedstorage/api/resource/ResourceKey;JLcom/refinedmods/refinedstorage/api/core/Action;Lcom/refinedmods/refinedstorage/api/storage/Actor;)J"))
    private long questweft$export(InsertableStorage destination, ResourceKey key, long amount,
                                  com.refinedmods.refinedstorage.api.core.Action action, Actor actor) {
        long accepted = destination.insert(key, amount, action, actor);
        if (action == com.refinedmods.refinedstorage.api.core.Action.EXECUTE) Traffic.record(actor, key, accepted, false);
        return accepted;
    }
}
