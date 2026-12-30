package dev.nstut.questweft;

import java.nio.file.*;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = "questweft", value = Dist.CLIENT)
public final class Watch {
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) throws Exception {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.player.tickCount < 40) return;
        var root = Path.of(System.getProperty("questweft.radio"));
        if (!Files.exists(root.resolve("ready"))) Files.createFile(root.resolve("ready"));
        if (mc.screen == null) return;
        String menu = mc.player.containerMenu.getClass().getName();
        String type = menu.endsWith("WirelessGridContainerMenu") ? "rs" : null;
        if (type == null || Files.exists(root.resolve(type))) return;
        String report = menu + " " + mc.screen.getClass().getName();
        System.out.println("Radio screen " + report);
        Files.writeString(root.resolve(type), report);
    }
}
