package dev.nstut.questweft.refined_storage;

import com.refinedmods.refinedstorage.api.autocrafting.task.TaskImpl;
import com.refinedmods.refinedstorage.api.autocrafting.task.TaskState;

/** Only inspect a snapshot when this call actually finished an order. */
public final class CompletedOrder {
    private CompletedOrder() {}

    public static boolean committed(TaskImpl task, boolean changed) {
        if (!changed || task.getState() != TaskState.COMPLETED) return false;
        var snapshot = task.createSnapshot();
        if (snapshot.cancelled() || snapshot.amount() <= 0 || !snapshot.patterns().isEmpty()
                || !snapshot.initialRequirements().isEmpty() || !snapshot.internalStorage().isEmpty()) return false;
        // RS serializes completed internal patterns only. A completed subcraft cannot prove a root craft.
        for (var stage : snapshot.completedPatterns()) {
            var progress = stage.internalPattern();
            if (!stage.root() || progress == null || progress.iterationsRemaining() != 0
                    || progress.originalIterationsRemaining() <= 0) continue;
            for (var output : stage.pattern().layout().outputs()) {
                if (output.amount() > 0 && output.resource().equals(snapshot.resource())) return true;
            }
        }
        return false;
    }
}
