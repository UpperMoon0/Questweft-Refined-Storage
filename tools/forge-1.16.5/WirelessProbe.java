package dev.nstut.questweft.refined_storage;

import dev.ftb.mods.ftbquests.quest.*;
import dev.ftb.mods.ftbquests.quest.task.*;
import dev.nstut.questweft.api.Metrics;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.registry.Registry;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Disposable loopback server only. Requires an actual logged-in Forge client. */
@Mod.EventBusSubscriber(modid = "questweft_refined_storage", value = Dist.DEDICATED_SERVER)
public final class WirelessProbe {
    private static final int OPEN = 320;
    private static int tick;
    private static Metrics.Probe users;
    private static TileEntity active, other;

    private static TileEntity place(ServerWorld world, BlockPos pos, String path) {
        world.setBlockAndUpdate(pos, Registry.BLOCK.get(new ResourceLocation("refinedstorage", path)).defaultBlockState());
        return world.getBlockEntity(pos);
    }

    private static void expect(ServerPlayerEntity player, int expected) {
        long main = users.read(active, ""), rival = users.read(other, "");
        System.out.println("WIRELESS refined_storage tick=" + tick + " player=" + player.getUUID()
                + " menu=" + player.containerMenu.getClass().getSimpleName() + " active=" + main + " other=" + rival);
        if (main != expected || rival != 0) throw new AssertionError("refined_storage wireless count");
    }

    @SubscribeEvent public static void run(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END || !Boolean.getBoolean("questweft.wireless")) return;
        net.minecraft.server.MinecraftServer server = net.minecraftforge.fml.server.ServerLifecycleHooks.getCurrentServer();
        if (!server.isDedicatedServer() || server.usesAuthentication()) throw new AssertionError("Offline only");
        ServerPlayerEntity player = server.getPlayerList().getPlayerByName("WeftA");
        if (player == null) return;
        ServerWorld world = player.getLevel();
        if (++tick == 1) {
            ServerQuestFile file = ServerQuestFile.INSTANCE;
            Quest quest = new Quest(new Chapter(file, file.defaultChapterGroup));
            Task task = TaskType.createTask(quest, "questweft_refined_storage:wireless_users");
            java.lang.reflect.Field field = task.getClass().getDeclaredField("probe");
            field.setAccessible(true);
            users = (Metrics.Probe)field.get(task);
            BlockPos pos = player.blockPosition().west(3).above();
            active = place(world, pos, "creative_controller");
            place(world, pos.west(), "wireless_transmitter");
            other = place(world, pos.west(6), "creative_controller");
            place(world, pos.west(7), "wireless_transmitter");
        }
        if (tick == OPEN - 10) expect(player, 0);
        if (tick == OPEN) {
            ItemStack stack = new ItemStack(Registry.ITEM.get(new ResourceLocation("refinedstorage", "creative_wireless_grid")));
            player.setItemInHand(Hand.MAIN_HAND, stack);
            BlockPos pos = active.getBlockPos();
            stack.getItem().useOn(new net.minecraft.item.ItemUseContext(player, Hand.MAIN_HAND,
                    new net.minecraft.util.math.BlockRayTraceResult(net.minecraft.util.math.vector.Vector3d.atCenterOf(pos),
                            Direction.UP, pos, false)));
            player.inventoryMenu.broadcastChanges();
            stack.getItem().use(world, player, Hand.MAIN_HAND);
            System.out.println("WIRELESS refined_storage opened=" + player.containerMenu.getClass().getName());
        }
        if (tick == OPEN + 10 || tick == OPEN + 30) expect(player, 1);
        if (tick == OPEN + 40) player.closeContainer();
        if (tick == OPEN + 50) {
            expect(player, 0);
            System.out.println("WIRELESS refined_storage PASS");
        }
    }
}
