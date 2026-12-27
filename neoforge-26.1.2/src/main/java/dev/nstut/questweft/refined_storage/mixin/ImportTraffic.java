package dev.nstut.questweft.refined_storage.mixin;

import dev.nstut.questweft.refined_storage.Traffic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import com.refinedmods.refinedstorage.api.network.impl.node.importer.ImporterTransferStrategyImpl;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.*;

@Mixin(value = ImporterTransferStrategyImpl.class, remap = false)
abstract class ImportTraffic {
    @Redirect(method = "transfer(Lcom/refinedmods/refinedstorage/api/storage/root/RootStorage;Lcom/refinedmods/refinedstorage/api/storage/Actor;JJLcom/refinedmods/refinedstorage/api/resource/ResourceKey;)J", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lcom/refinedmods/refinedstorage/api/storage/TransferHelper;transfer(Lcom/refinedmods/refinedstorage/api/resource/ResourceKey;JLcom/refinedmods/refinedstorage/api/storage/Actor;Lcom/refinedmods/refinedstorage/api/storage/ExtractableStorage;Lcom/refinedmods/refinedstorage/api/storage/InsertableStorage;Lcom/refinedmods/refinedstorage/api/storage/InsertableStorage;)J"))
    private long questweft$import(ResourceKey key, long amount, Actor actor, ExtractableStorage source,
                                  InsertableStorage destination, InsertableStorage fallback) {
        long accepted = TransferHelper.transfer(key, amount, actor, source, destination, fallback);
        Traffic.record(actor, key, accepted, true);
        return accepted;
    }
}
