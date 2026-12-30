package dev.nstut.questweft.refined_storage;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.fml.common.Mod;

/** A real Forge tank on each barrel face in the disposable fixture. */
@Mod.EventBusSubscriber(modid = "questweft_refined_storage")
public final class TestTanks {
    // Two distinct test endpoints expose independent wrappers over one real inventory.
    static final net.minecraft.world.SimpleContainer SHARED = new net.minecraft.world.SimpleContainer(9);

    @SubscribeEvent
    public static void attach(AttachCapabilitiesEvent<BlockEntity> event) {
        if (event.getObject() instanceof net.minecraft.world.level.block.entity.BeaconBlockEntity) {
            var items = LazyOptional.of(() -> new net.minecraftforge.items.wrapper.InvWrapper(SHARED));
            event.addCapability(ResourceLocation.parse("questweft_refined_storage:proxy"), new ICapabilityProvider() {
                public <T> LazyOptional<T> getCapability(Capability<T> cap, net.minecraft.core.Direction side) {
                    return cap == ForgeCapabilities.ITEM_HANDLER ? items.cast() : LazyOptional.empty();
                }
            });
            event.addListener(items::invalidate);
        }
        if (!(event.getObject() instanceof BarrelBlockEntity)) return;
        var tank = LazyOptional.of(() -> new FluidTank(1000));
        event.addCapability(ResourceLocation.parse("questweft_refined_storage:test_tank"), new ICapabilityProvider() {
            public <T> LazyOptional<T> getCapability(Capability<T> cap, net.minecraft.core.Direction side) {
                return cap == ForgeCapabilities.FLUID_HANDLER ? tank.cast() : LazyOptional.empty();
            }
        });
        event.addListener(tank::invalidate);
    }

    static FluidTank of(Object barrel) {
        return (FluidTank)((BlockEntity)barrel).getCapability(ForgeCapabilities.FLUID_HANDLER).orElseThrow(AssertionError::new);
    }
}
