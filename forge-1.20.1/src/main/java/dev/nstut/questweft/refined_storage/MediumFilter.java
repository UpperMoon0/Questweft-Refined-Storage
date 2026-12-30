package dev.nstut.questweft.refined_storage;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.refinedmods.refinedstorage.api.storage.disk.IStorageDiskProvider;

/** 1.20.1 stores per-stack components in NBT. An optional compound matches a subset. */
record MediumFilter(Item item, CompoundTag tag) {
    static MediumFilter parse(String text) {
        if (text.isEmpty() || text.length() > 512) return null;
        int start = text.indexOf('{');
        var id = ResourceLocation.tryParse(start < 0 ? text : text.substring(0, start));
        if (id == null || start >= 0 && !bounded(text, start)) return null;
        var item = BuiltInRegistries.ITEM.get(id);
        if (!(item instanceof IStorageDiskProvider)) return null;
        try {
            return new MediumFilter(item, start < 0 ? null : TagParser.parseTag(text.substring(start)));
        } catch (CommandSyntaxException invalid) {
            return null;
        }
    }

    // Bound parser recursion before TagParser sees user input. Brackets inside strings are data.
    private static boolean bounded(String text, int start) {
        int depth = 0;
        char quote = 0;
        for (int i = start; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quote != 0) {
                if (c == '\\') i++;
                else if (c == quote) quote = 0;
            } else if (c == '"' || c == '\'') quote = c;
            else if (c == '{' || c == '[') {
                if (++depth > 16) return false;
            } else if (c == '}' || c == ']') depth--;
        }
        return depth == 0 && quote == 0;
    }

    boolean matches(ItemStack stack) {
        return stack.is(item) && (tag == null || NbtUtils.compareNbt(tag, stack.getTag(), true));
    }
}
