package dev.nstut.questweft.refined_storage;

import com.refinedmods.refinedstorage.api.autocrafting.task.TaskImpl;
import com.refinedmods.refinedstorage.common.support.resource.FluidResource;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * RS drops a completed external stage from TaskSnapshot while it may still need to
 * drain internal storage. Persist the evidence on the same autocrafter as the job.
 * Never insert a stage back into RS or modify what it stores, moves or returns.
 */
public final class PendingExternal {
    private static final String KEY = "questweft_refined_storage:pending_external";
    private PendingExternal() {}

    private static String terms(TaskImpl task) {
        if (task.getResource() instanceof ItemResource item)
            return task.getAmount() + "/item/" + BuiltInRegistries.ITEM.getKey(item.item());
        if (task.getResource() instanceof FluidResource fluid)
            return task.getAmount() + "/fluid/" + BuiltInRegistries.FLUID.getKey(fluid.fluid());
        return "";
    }

    public static void remember(BlockEntity source, TaskImpl task) {
        var data = source.getPersistentData();
        var pending = data.getCompoundOrEmpty(KEY);
        var id = task.getId().id().toString();
        var terms = terms(task);
        if (terms.isEmpty() || pending.contains(id) || pending.size() >= 1024) return;
        pending.putString(id, terms);
        data.put(KEY, pending);
        source.setChanged();
    }

    /** Consume even on cancellation or mismatch. A second replay cannot use this receipt. */
    public static boolean take(BlockEntity source, TaskImpl task) {
        var data = source.getPersistentData();
        if (!data.contains(KEY)) return false;
        var pending = data.getCompoundOrEmpty(KEY);
        var id = task.getId().id().toString();
        if (!pending.contains(id)) return false;
        String expected = pending.getStringOr(id, "");
        pending.remove(id);
        if (pending.isEmpty()) data.remove(KEY);
        source.setChanged();
        return !expected.isEmpty() && expected.equals(terms(task));
    }
}
