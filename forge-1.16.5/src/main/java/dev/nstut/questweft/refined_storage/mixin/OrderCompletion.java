package dev.nstut.questweft.refined_storage.mixin;

import com.refinedmods.refinedstorage.api.network.INetwork;
import com.refinedmods.refinedstorage.api.network.node.INetworkNode;
import com.refinedmods.refinedstorage.api.autocrafting.ICraftingPatternContainer;
import com.refinedmods.refinedstorage.apiimpl.autocrafting.task.v6.CraftingTask;
import dev.nstut.questweft.api.Processing;
import dev.nstut.questweft.refined_storage.PatternKey;
import net.minecraft.item.ItemStack;
import net.minecraft.world.server.ServerWorld;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CraftingTask.class, remap = false)
abstract class OrderCompletion {
    @Shadow @Final private INetwork network;
    @Shadow private int currentStep;
    @Shadow private int totalSteps;
    @Unique private boolean questweft$closed;

    @Inject(method = "onCancelled", at = @At("HEAD"), require = 1)
    private void questweft$cancel(org.spongepowered.asm.mixin.injection.callback.CallbackInfo info) {
        questweft$closed = true;
    }

    @Inject(method = "update", at = @At("RETURN"), require = 2, allow = 2)
    private void questweft$finish(CallbackInfoReturnable<Boolean> result) {
        // A true return follows both internal buffers draining. The manager removes the task immediately.
        if (!result.getReturnValueZ() || questweft$closed || totalSteps <= 0 || currentStep != totalSteps) return;
        questweft$closed = true;
        CraftingTask task = (CraftingTask)(Object)this;
        ItemStack output = task.getRequested().getItem();
        if (task.getQuantity() <= 0 || task.getPattern() == null) return;
        ICraftingPatternContainer container = task.getPattern().getContainer();
        if (!(container instanceof INetworkNode)) return;
        INetworkNode source = (INetworkNode)container;
        if (source.getNetwork() != network || !(source.getWorld() instanceof ServerWorld)) return;
        ServerWorld level = (ServerWorld)source.getWorld();
        net.minecraft.util.math.BlockPos pos = source.getPos();
        net.minecraft.world.chunk.Chunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return;
        net.minecraft.tileentity.TileEntity machine = chunk.getBlockEntity(pos);
        if (machine == null || com.refinedmods.refinedstorage.apiimpl.API.instance()
                .getNetworkNodeManager(level).getNode(pos) != source) return;
        if (!source.isActive()) return;
        if (output != null && !output.isEmpty()) {
            String id = task.getPattern().isProcessing() ? "processing_job" : "completed_job";
            Processing.record(machine, "questweft_refined_storage:" + id, task, PatternKey.of(task.getPattern().getStack()), ItemStack.EMPTY, output);
        } else {
            net.minecraftforge.fluids.FluidStack fluid = task.getRequested().getFluid();
            if (fluid == null || fluid.isEmpty()) return;
            net.minecraft.util.ResourceLocation key = net.minecraftforge.registries.ForgeRegistries.FLUIDS.getKey(fluid.getFluid());
            if (key != null) dev.nstut.questweft.ProcessingTask.quantity(machine,
                    new net.minecraft.util.ResourceLocation("questweft_refined_storage:fluid_job"),
                    task, PatternKey.of(task.getPattern().getStack()), ItemStack.EMPTY, ItemStack.EMPTY, key.toString(), 1);
        }
    }
}
