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

    // Do not query optional integrations or dereference their controllers here.
    // Different ports can expose one tank, contraption, frequency or pipe network.
    static boolean bridge(ResourceLocation block) {
        if (block == null) return true;
        switch (block.toString()) {
            case "appliedenergistics2:interface":
            case "appliedenergistics2:fluid_interface":
            case "appliedenergistics2:cable_bus":
            case "refinedstorage:interface":
            case "refinedstorage:fluid_interface":
            case "refinedstorage:external_storage":
            case "create:fluid_tank":
            case "create:creative_fluid_tank":
            case "create:portable_fluid_interface":
            case "create:portable_storage_interface":
            case "mekanism:dynamic_valve":
            case "mekanism:boiler_valve":
            case "mekanism:thermal_evaporation_valve":
            case "mekanism:quantum_entangloporter":
            case "mekanism:basic_mechanical_pipe":
            case "mekanism:advanced_mechanical_pipe":
            case "mekanism:elite_mechanical_pipe":
            case "mekanism:ultimate_mechanical_pipe":
            case "mekanismgenerators:fission_reactor_port":
            case "mekanismgenerators:fusion_reactor_port":
            case "mekanismgenerators:turbine_vent":
                return true;
            default:
                return false;
        }
    }
}
