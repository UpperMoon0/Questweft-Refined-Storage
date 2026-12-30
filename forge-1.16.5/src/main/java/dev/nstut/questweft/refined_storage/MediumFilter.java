package dev.nstut.questweft.refined_storage;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

/** In 1.16.5, stack attributes are NBT. Match a subset without requiring volatile counters. */
final class MediumFilter {
    final Item item;
    private final CompoundNBT tag;

    private MediumFilter(Item item, CompoundNBT tag) {
        this.item = item;
        this.tag = tag;
    }

    static MediumFilter parse(String text) {
        if (text.isEmpty() || text.length() > 512) return null;
        int start = text.indexOf('{');
        String id = start < 0 ? text : text.substring(0, start);
        if (!StockFilter.item(id)) return null;
        ResourceLocation key = new ResourceLocation(id);
        if (!ForgeRegistries.ITEMS.containsKey(key)) return null;
        Item item = ForgeRegistries.ITEMS.getValue(key);
        if (item == null) return null;
        try {
            return new MediumFilter(item, start < 0 ? null : JsonToNBT.parseTag(text.substring(start)));
        } catch (CommandSyntaxException invalid) {
            return null;
        }
    }

    boolean matches(ItemStack stack) {
        return stack.getItem() == item && (tag == null || NBTUtil.compareNbt(tag, stack.getTag(), true));
    }
}
