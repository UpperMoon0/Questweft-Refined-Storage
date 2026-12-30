package dev.nstut.questweft.refined_storage;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Stable encoded pattern identity. SNBT orders compound keys and retains slot order. */
public final class PatternKey {
    private PatternKey() {}

    public static ResourceLocation of(ItemStack pattern) {
        if (pattern.isEmpty() || !pattern.hasTag()) return null;
        var id = UUID.nameUUIDFromBytes(pattern.getTag().toString().getBytes(StandardCharsets.UTF_8));
        return ResourceLocation.fromNamespaceAndPath("questweft_refined_storage", "pattern/" + id);
    }
}
