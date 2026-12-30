package dev.nstut.questweft.refined_storage;

import dev.nstut.questweft.api.EditorRules;
import net.minecraftforge.registries.ForgeRegistries;

final class ProviderRules {
    private ProviderRules() {}

    static void register() {
        EditorRules.flag("questweft_refined_storage:online");
        EditorRules.flag("questweft_refined_storage:controller");
        for (String metric : new String[]{"online", "power", "power_capacity", "imported_items", "exported_items",
                "wireless", "imported_fluids", "exported_fluids", "consumption", "wireless_users", "external_targets", "devices", "controller", "external", "crafters", "importers", "exporters", "demand"})
            EditorRules.noFilter("questweft_refined_storage:" + metric);
        for (String metric : new String[]{"item_stock", "patterns", "jobs"})
            EditorRules.register("questweft_refined_storage:" + metric, EditorRules.Kind.ITEM, !metric.equals("item_stock"), false,
                    "questweft.editor.item", id -> true);
        EditorRules.register("questweft_refined_storage:fluid_stock", EditorRules.Kind.FLUID, false, false,
                "questweft.editor.fluid_required", id -> true);
        for (String metric : new String[]{"disks", "disk_used", "disk_capacity", "disk_percent",
                "network_disks", "network_disk_used", "network_disk_capacity", "network_disk_percent"})
            EditorRules.register("questweft_refined_storage:" + metric, EditorRules.Kind.ITEM, false, false,
                    "questweft.editor.disk", id -> ForgeRegistries.ITEMS.getValue(id) instanceof
                            com.refinedmods.refinedstorage.api.storage.disk.IStorageDiskProvider);
    }
}
