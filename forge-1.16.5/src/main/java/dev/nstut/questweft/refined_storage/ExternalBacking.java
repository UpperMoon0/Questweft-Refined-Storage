package dev.nstut.questweft.refined_storage;

import dev.nstut.questweft.api.StockIdentity;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.state.properties.ChestType;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.registries.ForgeRegistries;

/** Never traverse a network bridge or load a neighboring chest chunk during an observation. */
final class ExternalBacking {
    private ExternalBacking() {}

    static Object key(ServerWorld world, TileEntity tile, boolean stock) {
        BlockState state = tile.getBlockState();
        if (stock && (StockIdentity.registered(tile) || bridge(ForgeRegistries.BLOCKS.getKey(state.getBlock()))))
            return null;

        BlockPos pos = tile.getBlockPos();
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            BlockPos other = pos.relative(ChestBlock.getConnectedDirection(state));
            Chunk chunk = world.getChunkSource().getChunkNow(other.getX() >> 4, other.getZ() >> 4);
            if (chunk == null) return null;
            TileEntity neighbor = chunk.getBlockEntity(other);
            if (neighbor == null || neighbor.isRemoved()) return null;
            BlockState peer = neighbor.getBlockState();
            if (peer.getBlock() != state.getBlock() || peer.getValue(ChestBlock.TYPE) == ChestType.SINGLE
                    || peer.getValue(ChestBlock.FACING) != state.getValue(ChestBlock.FACING)
                    || !other.relative(ChestBlock.getConnectedDirection(peer)).equals(pos)) return null;
            if (pos.compareTo(other) > 0) pos = other;
        }
        return new java.util.AbstractMap.SimpleImmutableEntry<>(world.dimension(), pos.immutable());
    }

    // The other storage mod is optional. An AE2 multipart cable may itself host an interface.
    private static boolean bridge(ResourceLocation block) {
        if (block == null) return true;
        boolean ae = block.getNamespace().equals("appliedenergistics2");
        boolean rs = block.getNamespace().equals("refinedstorage");
        String path = block.getPath();
        return (ae || rs) && (path.equals("interface") || path.equals("fluid_interface"))
                || ae && path.equals("cable_bus") || rs && path.equals("external_storage");
    }
}
