package dev.nstut.questweft.refined_storage;

import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTException;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTUtil;

/** Optional 1.12 SNBT suffix. A malformed suffix is never a zero-count filter. */
final class MediumFilter {
    final String id;
    private final NBTTagCompound required;

    private MediumFilter(String id, NBTTagCompound required) {
        this.id = id;
        this.required = required;
    }

    static MediumFilter parse(String selector) {
        if (selector.length() > 512) return null;
        int start = selector.indexOf('{');
        if (start < 0) return new MediumFilter(selector, null);
        if (start == 0) return null;
        try {
            return new MediumFilter(selector.substring(0, start), JsonToNBT.getTagFromJson(selector.substring(start)));
        } catch (NBTException invalid) {
            return null;
        }
    }

    boolean matches(NBTTagCompound actual) {
        return required == null || NBTUtil.areNBTEquals(required, actual, true);
    }
}
