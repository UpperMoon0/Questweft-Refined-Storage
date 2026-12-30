package dev.nstut.questweft.refined_storage;

import net.minecraft.util.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ExternalBackingTest {
    @Test void rejectMultiblockAndProxyEndpointsWithoutLoadingOptionalMods() {
        for (String block : new String[] {
                "create:fluid_tank", "create:creative_fluid_tank",
                "create:portable_storage_interface", "create:portable_fluid_interface",
                "mekanism:dynamic_valve", "mekanism:boiler_valve", "mekanism:thermal_evaporation_valve",
                "mekanism:quantum_entangloporter", "mekanismgenerators:turbine_vent",
                "mekanismgenerators:fission_reactor_port", "mekanismgenerators:fusion_reactor_port",
                "appliedenergistics2:cable_bus", "appliedenergistics2:interface",
                "appliedenergistics2:fluid_interface", "refinedstorage:external_storage",
                "refinedstorage:interface", "refinedstorage:fluid_interface"})
            assertTrue(ExternalBacking.bridge(new ResourceLocation(block)), block);
        for (String tier : new String[] {"basic", "advanced", "elite", "ultimate"})
            assertTrue(ExternalBacking.bridge(new ResourceLocation("mekanism", tier + "_mechanical_pipe")));
        assertTrue(ExternalBacking.bridge(null));
    }

    @Test void leaveLocalStorageAndUnrelatedNamespacesAlone() {
        for (String block : new String[] {"minecraft:barrel", "minecraft:chest",
                "mekanism:basic_fluid_tank", "mekanism:creative_fluid_tank", "example:interface",
                "example:fluid_tank", "example:dynamic_valve", "example:ultimate_mechanical_pipe"})
            assertFalse(ExternalBacking.bridge(new ResourceLocation(block)), block);
    }
}
