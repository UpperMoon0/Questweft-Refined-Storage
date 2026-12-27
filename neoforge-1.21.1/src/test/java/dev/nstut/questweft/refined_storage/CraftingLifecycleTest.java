package dev.nstut.questweft.refined_storage;

import com.refinedmods.refinedstorage.api.autocrafting.Ingredient;
import com.refinedmods.refinedstorage.api.autocrafting.Pattern;
import com.refinedmods.refinedstorage.api.autocrafting.PatternLayout;
import com.refinedmods.refinedstorage.api.autocrafting.task.*;
import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.StorageImpl;
import com.refinedmods.refinedstorage.api.storage.Storage;
import com.refinedmods.refinedstorage.api.storage.limited.LimitedStorageImpl;
import com.refinedmods.refinedstorage.api.storage.root.RootStorageImpl;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CraftingLifecycleTest {
    private enum Material implements ResourceKey { BLANK, PLATE, FRAME }

    private final RootStorageImpl storage = new RootStorageImpl();

    private TaskImpl prepare() {
        return prepare(new StorageImpl());
    }

    private TaskImpl prepare(Storage source) {
        storage.addSource(source);
        var pattern = new Pattern(UUID.randomUUID(), PatternLayout.internal(
                List.of(new Ingredient(1, List.of(Material.BLANK))),
                List.of(new ResourceAmount(Material.PLATE, 2)), List.of()));
        var plan = new TaskPlan.PatternPlan(true, 1, Map.of(0, Map.of(Material.BLANK, 1L)));
        return new TaskImpl(new TaskPlan(Material.PLATE, 2, pattern, Map.of(pattern, plan),
                List.of(new ResourceAmount(Material.BLANK, 1))), Actor.EMPTY, true);
    }

    private void step(TaskImpl task) {
        task.step(storage, pattern -> List.of(), StepBehavior.DEFAULT, TaskListener.EMPTY);
    }

    @Test void cancellationAlsoReachesCompletedWithoutCrafting() {
        var task = prepare();
        storage.insert(Material.BLANK, 1, Action.EXECUTE, Actor.EMPTY);
        step(task);
        assertEquals(TaskState.RUNNING, task.getState());
        task.cancel();
        step(task);
        assertEquals(TaskState.COMPLETED, task.getState());
        assertTrue(task.createSnapshot().cancelled());
        assertEquals(1, storage.get(Material.BLANK));
        assertEquals(0, storage.get(Material.PLATE));
    }

    @Test void externalStockCannotReplaceTheRequiredCraftingStep() {
        var task = prepare();
        storage.insert(Material.PLATE, 100, Action.EXECUTE, Actor.EMPTY);
        step(task);
        assertEquals(TaskState.EXTRACTING_INITIAL_RESOURCES, task.getState());
        var listed = List.of(task.getStatus());
        assertEquals(2, listed.get(0).info().amount());
        assertEquals(1, JobRequests.count(listed, Material.PLATE, status -> status.info().resource()));
        assertEquals(0, JobRequests.count(listed, Material.BLANK, status -> status.info().resource()));
        storage.insert(Material.BLANK, 1, Action.EXECUTE, Actor.EMPTY);
        step(task);
        assertEquals(100, storage.get(Material.PLATE));
        step(task);
        assertEquals(TaskState.COMPLETED, task.getState());
        assertFalse(task.createSnapshot().cancelled());
        assertEquals(102, storage.get(Material.PLATE));
        step(task);
        assertEquals(102, storage.get(Material.PLATE));
    }

    private TaskImpl startLimitedCraft() {
        var task = prepare(new LimitedStorageImpl(1));
        assertEquals(1, storage.insert(Material.BLANK, 1, Action.EXECUTE, Actor.EMPTY));
        step(task);
        assertEquals(TaskState.RUNNING, task.getState());
        assertEquals(0, storage.get(Material.BLANK));
        return task;
    }

    @Test void partialDeliveryRetriesNeverRepeatAnIteration() {
        var task = startLimitedCraft();
        step(task);
        assertEquals(TaskState.RETURNING_INTERNAL_STORAGE, task.getState());
        assertEquals(1, storage.get(Material.PLATE));
        assertEquals(1, task.createSnapshot().internalStorage().get(Material.PLATE));
        for (int i = 0; i < 100; i++) step(task);
        var snapshot = task.createSnapshot();
        assertEquals(1, snapshot.completedPatterns().size());
        assertTrue(snapshot.patterns().isEmpty());
        assertEquals(1, snapshot.internalStorage().get(Material.PLATE));
        assertEquals(1, storage.get(Material.PLATE));
        storage.addSource(new StorageImpl());
        step(task);
        step(task);
        assertEquals(TaskState.COMPLETED, task.getState());
        assertEquals(2, storage.get(Material.PLATE));
    }

    @Test void fullDestinationAfterExtractionDefersAllOutputs() {
        var task = startLimitedCraft();
        assertEquals(1, storage.insert(Material.BLANK, 1, Action.EXECUTE, Actor.EMPTY));
        step(task);
        assertEquals(TaskState.RETURNING_INTERNAL_STORAGE, task.getState());
        assertEquals(0, storage.get(Material.PLATE));
        assertEquals(2, task.createSnapshot().internalStorage().get(Material.PLATE));
        assertEquals(1, task.createSnapshot().completedPatterns().size());
        assertEquals(1, storage.get(Material.BLANK));
    }

    @Test void restoredSnapshotReturnsOnlyTheOutstandingAmount() {
        var task = startLimitedCraft();
        step(task);
        var restored = new TaskImpl(task.createSnapshot());
        assertEquals(task.getId(), restored.getId());
        assertEquals(TaskState.RETURNING_INTERNAL_STORAGE, restored.getState());
        step(restored);
        assertEquals(1, storage.get(Material.PLATE));
        storage.addSource(new StorageImpl());
        step(restored);
        assertEquals(2, storage.get(Material.PLATE));
        assertEquals(TaskState.COMPLETED, restored.getState());
        assertEquals(1, restored.createSnapshot().completedPatterns().size());
        assertTrue(restored.createSnapshot().internalStorage().isEmpty());
    }

    @Test void cancellationSurvivesRestoreWithoutManufacturingAnOutput() {
        var task = startLimitedCraft();
        task.cancel();
        var restored = new TaskImpl(task.createSnapshot());
        step(restored);
        assertEquals(TaskState.COMPLETED, restored.getState());
        assertTrue(restored.createSnapshot().cancelled());
        assertTrue(restored.createSnapshot().completedPatterns().isEmpty());
        assertFalse(restored.shouldNotify());
        assertEquals(1, storage.get(Material.BLANK));
        assertEquals(0, storage.get(Material.PLATE));
    }

    @Test void importerReturnsOnlyTheActualAcceptanceAfterAPartialCommit() {
        StorageImpl source = new StorageImpl();
        source.insert(Material.PLATE, 32, Action.EXECUTE, Actor.EMPTY);
        long moved = com.refinedmods.refinedstorage.api.storage.TransferHelper.transfer(
                Material.PLATE, 32, Actor.EMPTY, source,
                (key, amount, action, actor) -> action == Action.SIMULATE ? amount : 7L, source);
        assertEquals(7, moved);
        assertEquals(25, source.extract(Material.PLATE, 32, Action.SIMULATE, Actor.EMPTY));
        assertEquals(0, com.refinedmods.refinedstorage.api.storage.TransferHelper.transfer(
                Material.PLATE, 25, Actor.EMPTY, source, (key, amount, action, actor) -> 0L, source));
        assertEquals(25, source.extract(Material.PLATE, 32, Action.SIMULATE, Actor.EMPTY));
    }

    @Test void restoredTwoStageJobKeepsNestedOutputSeparateFromTheFinalRequest() {
        storage.addSource(new StorageImpl());
        storage.insert(Material.BLANK, 1, Action.EXECUTE, Actor.EMPTY);
        Pattern press = new Pattern(UUID.randomUUID(), PatternLayout.internal(
                List.of(new Ingredient(1, List.of(Material.BLANK))),
                List.of(new ResourceAmount(Material.PLATE, 2)), List.of()));
        Pattern join = new Pattern(UUID.randomUUID(), PatternLayout.internal(
                List.of(new Ingredient(2, List.of(Material.PLATE))),
                List.of(new ResourceAmount(Material.FRAME, 1)), List.of()));
        var plan = new TaskPlan(Material.FRAME, 1, join, Map.of(
                press, new TaskPlan.PatternPlan(false, 1, Map.of(0, Map.of(Material.BLANK, 1L))),
                join, new TaskPlan.PatternPlan(true, 1, Map.of(0, Map.of(Material.PLATE, 2L)))),
                List.of(new ResourceAmount(Material.BLANK, 1)));
        TaskImpl task = new TaskImpl(plan, Actor.EMPTY, true);
        step(task);
        task.step(storage, pattern -> List.of(), new StepBehavior() {
            @Override public boolean canStep(Pattern pattern) { return pattern.equals(press); }
        }, TaskListener.EMPTY);
        var midway = task.createSnapshot();
        assertEquals(1, midway.completedPatterns().size());
        assertEquals(2, midway.internalStorage().get(Material.PLATE));
        assertEquals(0, storage.get(Material.PLATE));
        TaskImpl resumed = new TaskImpl(midway);
        var listed = List.of(resumed.getStatus());
        assertEquals(0, JobRequests.count(listed, Material.PLATE, status -> status.info().resource()));
        assertEquals(1, JobRequests.count(listed, Material.FRAME, status -> status.info().resource()));
        int credits = 0;
        for (int tick = 0; tick < 10; tick++) if (finish(resumed)) credits++;
        assertEquals(1, credits);
        assertEquals(TaskState.COMPLETED, resumed.getState());
        assertEquals(2, resumed.createSnapshot().completedPatterns().size());
        assertEquals(0, storage.get(Material.PLATE));
        assertEquals(1, storage.get(Material.FRAME));
    }

    private boolean finish(TaskImpl task) {
        boolean changed = task.step(storage, pattern -> List.of(), StepBehavior.DEFAULT, TaskListener.EMPTY);
        return CompletedOrder.committed(task, changed);
    }

    @Test void onlyFinalDeliveryEarnsOrderCreditAfterSnapshotRestore() {
        TaskImpl task = startLimitedCraft();
        assertFalse(finish(task));
        for (int tick = 0; tick < 100; tick++) assertFalse(finish(task));
        TaskImpl restored = new TaskImpl(task.createSnapshot());
        assertFalse(finish(restored));
        storage.addSource(new StorageImpl());
        assertTrue(finish(restored));
        assertFalse(finish(restored));
        assertFalse(finish(new TaskImpl(restored.createSnapshot())));
        assertEquals(2, storage.get(Material.PLATE));
    }

    @Test void cancellationAfterPartialDeliveryCannotEarnOrderCreditOnReturn() {
        TaskImpl task = startLimitedCraft();
        assertFalse(finish(task));
        assertEquals(1, storage.get(Material.PLATE));
        task.cancel();
        TaskImpl restored = new TaskImpl(task.createSnapshot());
        storage.addSource(new StorageImpl());
        assertFalse(finish(restored));
        assertEquals(TaskState.COMPLETED, restored.getState());
        assertEquals(2, storage.get(Material.PLATE));
        assertTrue(restored.createSnapshot().cancelled());
    }

    @Test void nestedCompletionAloneCannotCertifyTheRequestedProduct() {
        storage.addSource(new StorageImpl());
        storage.insert(Material.BLANK, 1, Action.EXECUTE, Actor.EMPTY);
        Pattern press = new Pattern(UUID.randomUUID(), PatternLayout.internal(
                List.of(new Ingredient(1, List.of(Material.BLANK))),
                List.of(new ResourceAmount(Material.PLATE, 2)), List.of()));
        var nested = new TaskPlan.PatternPlan(false, 1, Map.of(0, Map.of(Material.BLANK, 1L)));
        TaskImpl task = new TaskImpl(new TaskPlan(Material.PLATE, 2, press, Map.of(press, nested),
                List.of(new ResourceAmount(Material.BLANK, 1))), Actor.EMPTY, false);
        for (int i = 0; i < 5; i++) assertFalse(finish(task));
        assertEquals(TaskState.COMPLETED, task.getState());
    }
}
