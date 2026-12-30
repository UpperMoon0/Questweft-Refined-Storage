package dev.nstut.questweft.refined_storage;

import dev.nstut.questweft.api.EditorRules;
import net.minecraft.core.registries.BuiltInRegistries;

final class ProviderRules {
    private ProviderRules() {}

    static void register() {
        EditorRules.flag("questweft_refined_storage:online");
        for (var metric : new String[]{"online", "power", "power_capacity", "imported_items", "exported_items",
                "imported_fluid", "exported_fluid", "consumed_energy", "wireless_clients", "external_targets",
                "wireless", "devices", "controller", "external", "crafters", "importers", "exporters", "demand"})
            EditorRules.noFilter("questweft_refined_storage:" + metric);
        for (var metric : new String[]{"item_stock", "patterns", "jobs"})
            EditorRules.register("questweft_refined_storage:" + metric, EditorRules.Kind.ITEM, metric.equals("jobs"), false,
                    "questweft.editor.item", id -> true);
        EditorRules.register("questweft_refined_storage:fluid_stock", EditorRules.Kind.FLUID, false, false,
                "questweft.editor.fluid_required", id -> true);
        for (var metric : new String[]{"network_disks", "network_disk_used", "network_disk_capacity", "network_disk_percent"}) {
            EditorRules.register("questweft_refined_storage:" + metric, EditorRules.Kind.TEXT, false, false,
                    "questweft.editor.disk", id -> true);
            EditorRules.choices("questweft_refined_storage:" + metric, () -> BuiltInRegistries.ITEM.stream()
                    .filter(com.refinedmods.refinedstorage.api.storage.disk.IStorageDiskProvider.class::isInstance)
                    .map(item -> BuiltInRegistries.ITEM.getKey(item).toString()).toList());
        }
        for (var metric : new String[]{"disks", "disk_used", "disk_capacity", "disk_percent"})
            EditorRules.register("questweft_refined_storage:" + metric, EditorRules.Kind.ITEM, false, false,
                    "questweft.editor.disk", id -> BuiltInRegistries.ITEM.get(id) instanceof
                            com.refinedmods.refinedstorage.api.storage.disk.IStorageDiskProvider);
    }
}
