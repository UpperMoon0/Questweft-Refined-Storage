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
        if (id == null) return null;
        var item = BuiltInRegistries.ITEM.get(id);
        if (!(item instanceof IStorageDiskProvider)) return null;
        try {
            return new MediumFilter(item, start < 0 ? null : TagParser.parseTag(text.substring(start)));
        } catch (CommandSyntaxException invalid) {
            return null;
        }
    }

    boolean matches(ItemStack stack) {
        return stack.is(item) && (tag == null || NbtUtils.compareNbt(tag, stack.getTag(), true));
    }
}
