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
import com.refinedmods.refinedstorage.api.storage.root.RootStorageImpl;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CraftingLifecycleTest {
    private enum Material implements ResourceKey { BLANK, PLATE }

    private final RootStorageImpl storage = new RootStorageImpl();

    private TaskImpl prepare() {
        storage.addSource(new StorageImpl());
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
}
