package dev.nstut.questweft.refined_storage;

import dev.nstut.questweft.api.StockIdentity;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.LongSupplier;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.items.CapabilityItemHandler;

/** The native network cache sums visible storage interfaces, including mirrors. */
final class ExternalViews {
    private final Map<Object, LongSupplier> views = new IdentityHashMap<>();
    private final Map<Object, Object> faces = new IdentityHashMap<>();
    private final Map<Object, Long> shared = new IdentityHashMap<>();
    private long repeats, verified;

    static TileEntity target(World world, BlockPos pos) {
        return world != null && world.isBlockLoaded(pos, false) ? world.getTileEntity(pos) : null;
    }

    void add(TileEntity tile, EnumFacing face, boolean fluid, LongSupplier amount) {
        if (tile == null || tile.isInvalid()) {
            repeats = -1;
            return;
        }
        if (!fluid && tile.getClass() == TileEntityChest.class) {
            observe(tile, tile, amount);
            return;
        }
        Object view = fluid ? tile.getCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, face)
                : tile.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, face);
        Object source = view == null ? null : StockIdentity.resolve(tile, view);
        if (source instanceof TileEntity && source != tile) {
            TileEntity backing = (TileEntity)source;
            if (backing.isInvalid() || target(backing.getWorld(), backing.getPos()) != backing) source = null;
        }
        observe(tile, source, amount);
    }

    // Never enumerate individual inventories for a backing seen only once.
    void observe(Object target, Object source, LongSupplier amount) {
        if (repeats < 0) return;
        Object last = faces.put(target, source);
        if (source == null || last != null && last != source) {
            repeats = -1;
            return;
        }
        LongSupplier first = views.putIfAbsent(source, amount);
        if (first == null) return;
        Long known = shared.get(source);
        if (known == null) {
            known = first.getAsLong();
            if (known < 0 || known > Long.MAX_VALUE - verified) {
                repeats = -1;
                return;
            }
            shared.put(source, known);
            verified += known;
        }
        long extra = amount.getAsLong();
        if (known != extra || extra > Long.MAX_VALUE - repeats) {
            repeats = -1;
            return;
        }
        repeats += extra;
    }

    long stock(long reported) {
        return repeats < 0 || reported < repeats || reported - repeats < verified ? -1 : reported - repeats;
    }
}
