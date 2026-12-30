package dev.nstut.questweft.acceptance;

import com.feed_the_beast.ftbquests.quest.*;
import com.feed_the_beast.ftbquests.quest.task.TaskType;
import dev.nstut.questweft.api.Metrics;
import java.util.HashMap;
import java.util.Map;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.fluids.*;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import com.mojang.authlib.GameProfile;
import com.raoulvdberge.refinedstorage.RSBlocks;
import com.raoulvdberge.refinedstorage.RSItems;
import com.raoulvdberge.refinedstorage.apiimpl.network.node.NetworkNodeExporter;
import com.raoulvdberge.refinedstorage.apiimpl.network.node.NetworkNodeImporter;
import com.raoulvdberge.refinedstorage.apiimpl.network.node.diskdrive.NetworkNodeDiskDrive;
import com.raoulvdberge.refinedstorage.tile.TileNode;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.common.util.FakePlayer;

/** Disposable physical transfer and registered probe checks. Never distribute. */
@Mod(modid="traffictrial", version="0.0.1", serverSideOnly=true, dependencies="required-after:questweft_refined_storage")
@Mod.EventBusSubscriber(modid="traffictrial")
public final class TrafficTrial {
    private static final BlockPos ROOT = new BlockPos(8, 100, 8);
    private static final Map<String, Metrics.Probe> probes = new HashMap<>();
    private static TileEntityChest input, output;
    private static TileEntity target;
    private static int tick;
    private static long imports, exports;

    static long read(String id, String filter) throws Exception {
        if (!probes.containsKey(id)) {
            Quest quest = new Quest(new Chapter(ServerQuestFile.INSTANCE));
            Object task = TaskType.createTask(quest, "questweft_refined_storage:" + id);
            if (id.equals("network_disks")) {
                com.feed_the_beast.ftbquests.quest.task.Task loaded = ServerQuestFile.INSTANCE.getTask(0x007b2003);
                check(loaded != null && loaded.getType() == ((com.feed_the_beast.ftbquests.quest.task.Task)task).getType(), "chapter type");
                net.minecraft.nbt.NBTTagCompound data = new net.minecraft.nbt.NBTTagCompound();
                loaded.writeData(data);
                check(data.getLong("threshold") == 2 && data.getInteger("duration") == 100
                        && filter.equals(data.getString("filter")), "imported fields");
                System.out.println("TRIAL chapter task=" + loaded.getCodeString() + " " + data);
                task = loaded;
            }
            java.lang.reflect.Field field = task.getClass().getDeclaredField("probe");
            field.setAccessible(true);
            probes.put(id, (Metrics.Probe)field.get(task));
        }
        return probes.get(id).read(target, filter);
    }

    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError(name);
    }

    private static ItemStack diamonds(int count) { return new ItemStack(Items.DIAMOND, count); }

    private static TileEntityChest chest(WorldServer world, BlockPos pos) {
        world.setBlockState(pos, Blocks.CHEST.getDefaultState());
        return (TileEntityChest)world.getTileEntity(pos);
    }

    private static FakePlayer builder;

    static TileEntity place(WorldServer world, BlockPos pos, Block block, int meta) {
        world.setBlockState(pos, block.getStateFromMeta(meta));
        block.onBlockPlacedBy(world, pos, world.getBlockState(pos), builder, new ItemStack(block, 1, meta));
        return world.getTileEntity(pos);
    }

    private static void installFluids(WorldServer world) {
        UUID id = UUID.nameUUIDFromBytes("OfflinePlayer:WeftRS".getBytes(StandardCharsets.UTF_8));
        builder = new FakePlayer(world, new GameProfile(id, "WeftRS"));
        target = place(world, ROOT, RSBlocks.CONTROLLER, 0);
        for (BlockPos p : new BlockPos[]{ROOT.north(), ROOT.south()})
            place(world, p, RSBlocks.DISK_DRIVE, 0);
        TileNode<?> from = (TileNode<?>)place(world, ROOT.west(), RSBlocks.IMPORTER, 0);
        TileNode<?> to = (TileNode<?>)place(world, ROOT.east(), RSBlocks.EXPORTER, 0);
        NetworkNodeImporter importer = (NetworkNodeImporter)from.getNode();
        NetworkNodeExporter exporter = (NetworkNodeExporter)to.getNode();
        importer.setDirection(EnumFacing.WEST);
        exporter.setDirection(EnumFacing.EAST);
        importer.setType(1);
        exporter.setType(1);
        exporter.getFluidFilters().setFluid(0, water(1000));
        importer.markDirty();
        exporter.markDirty();
        energy = ((com.raoulvdberge.refinedstorage.api.network.INetwork)target).getEnergy();
        energy.setStored(energy.getCapacity());
    }

    private static com.raoulvdberge.refinedstorage.api.energy.IEnergy energy;
    private static int before;

    static void build(WorldServer world) {
        UUID id = UUID.nameUUIDFromBytes("OfflinePlayer:WeftRS".getBytes(StandardCharsets.UTF_8));
        builder = new FakePlayer(world, new GameProfile(id, "WeftRS"));
        target = place(world, ROOT, RSBlocks.CONTROLLER, 1);
        for (BlockPos p : new BlockPos[]{ROOT.north(), ROOT.south()})
            place(world, p, RSBlocks.DISK_DRIVE, 0);
        TileNode<?> from = (TileNode<?>)place(world, ROOT.west(), RSBlocks.IMPORTER, 0);
        TileNode<?> to = (TileNode<?>)place(world, ROOT.east(), RSBlocks.EXPORTER, 0);
        NetworkNodeImporter importer = (NetworkNodeImporter)from.getNode();
        NetworkNodeExporter exporter = (NetworkNodeExporter)to.getNode();
        importer.setDirection(EnumFacing.WEST);
        exporter.setDirection(EnumFacing.EAST);
        for (int i = 0; i < exporter.getItemFilters().getSlots(); i++) exporter.getItemFilters().setStackInSlot(i, diamonds(1));
        check(importer.getUpgrades().insertItem(0, new ItemStack(RSItems.UPGRADE, 1, 4), false).isEmpty(), "stack");
        check(exporter.getUpgrades().insertItem(0, new ItemStack(RSItems.UPGRADE, 1, 4), false).isEmpty(), "stack");
        importer.markDirty();
        exporter.markDirty();
    }

    static void inspect(WorldServer world) throws Exception {
        String disk = "refinedstorage:storage_disk@1";
        for (BlockPos p : new BlockPos[]{ROOT.north(), ROOT.south()}) {
            NetworkNodeDiskDrive drive = (NetworkNodeDiskDrive)((TileNode<?>)world.getTileEntity(p)).getNode();
            ItemStack stack = new ItemStack(RSItems.STORAGE_DISK, 1, 1);
            RSItems.STORAGE_DISK.onUpdate(stack, world, builder, 0, false);
            check(drive.getDisks().insertItem(0, stack, false).isEmpty(), "disk");
        }
        check(read("network_disks", disk) == 2, "imported network objective");
        TileEntity controller = target;
        target = world.getTileEntity(ROOT.north());
        filters(disk);
        target = controller;
        long count = read("network_disks", disk), capacity = read("network_disk_capacity", disk);
        System.out.println("TRIAL disks=" + count + " capacity=" + capacity);
        check(count == 2 && capacity == 8000 && read("network_disks", "refinedstorage:storage_disk@0") == 0,
                "disk totals");
    }

    private static void filters(String disk) throws Exception {
        for (String prefix : new String[]{"", "network_"}) {
            for (String name : new String[]{"disks", "disk_capacity", "disk_used", "disk_percent"}) {
                String key = prefix + name;
                for (String invalid : new String[]{"minecraft:diamond", "refinedstorage:storage_disk@5",
                        "refinedstorage:fluid_storage_disk@9", "refinedstorage:storage_disk@north", ""}) {
                    long value = read(key, invalid);
                    check(value == -1, key + " invalid " + invalid + " returned " + value);
                }
                long absent = read(key, "refinedstorage:storage_disk@0");
                check(absent == (name.equals("disk_percent") ? -1 : 0), key + " valid absent tier");
                System.out.println("TRIAL filter=" + key + " rejected=5 validAbsent=" + absent);
            }
        }
        check(read("disks", disk) == 1 && read("disk_capacity", disk) == 4000, "local totals");
    }

    private static void verify(int count, int sent, int received) throws Exception {
        int stored = 0;
        for (int i = 0; i < output.getSizeInventory(); i++) {
            ItemStack stack = output.getStackInSlot(i);
            if (stack.getItem() == Items.DIAMOND) stored += stack.getCount();
        }
        long stock = read("item_stock", "minecraft:diamond");
        System.out.println("TRIAL tick=" + tick + " output=" + stored + " stock=" + stock
                + " importedTicks=" + imports + " exportedTicks=" + exports);
        check(input.isEmpty() && count == stored && stock == (count == 0 ? 9 : 70 - count), "item conservation");
        check(imports == 20L * received && exports == 20L * sent, "trailing windows");
    }

    private static final BlockPos RIGHT = ROOT.east(2);
    private static TileEntity retired;
    private static ItemStack disk;

    static NetworkNodeDiskDrive drive(WorldServer world, BlockPos pos) {
        return (NetworkNodeDiskDrive)((TileNode<?>)world.getTileEntity(pos)).getNode();
    }

    static void inspectSide(WorldServer world, BlockPos pos, int expected) throws Exception {
        target = world.getTileEntity(pos);
        String filter = "refinedstorage:storage_disk@1";
        long count = read("network_disks", filter), capacity = read("network_disk_capacity", filter);
        System.out.println("TRIAL topology tick=" + tick + " x=" + pos.getX() + " disks=" + count + " capacity=" + capacity);
        check(count == expected && capacity == (expected < 0 ? -1 : 4000 * expected), "disk aggregate " + tick);
    }

    private static void topology(MinecraftServer server, WorldServer world) throws Exception {
        switch (tick) {
            case 1:
                world.getChunk(ROOT);
                UUID id = UUID.nameUUIDFromBytes("OfflinePlayer:WeftRS".getBytes(StandardCharsets.UTF_8));
                builder = new FakePlayer(world, new GameProfile(id, "WeftRS"));
                place(world, ROOT, RSBlocks.CONTROLLER, 1);
                place(world, ROOT.west(), RSBlocks.DISK_DRIVE, 0);
                place(world, ROOT.east(), RSBlocks.CABLE, 0);
                place(world, RIGHT, RSBlocks.DISK_DRIVE, 0);
                break;
            case 100:
                for (BlockPos pos : new BlockPos[]{ROOT.west(), RIGHT}) {
                    ItemStack stack = new ItemStack(RSItems.STORAGE_DISK, 1, 1);
                    RSItems.STORAGE_DISK.onUpdate(stack, world, builder, 0, false);
                    if (pos.equals(RIGHT)) stack.setStackDisplayName("Alpha");
                    check(drive(world, pos).getDisks().insertItem(0, stack, false).isEmpty(), "disk");
                }
                break;
            case 150:
                inspectSide(world, ROOT, 2);
                inspectSide(world, RIGHT, 2);
                filters("refinedstorage:storage_disk@1");
                String base = "refinedstorage:storage_disk@1", named = base + "{display:{Name:Alpha}}";
                for (String prefix : new String[]{"", "network_"}) {
                    check(read(prefix + "disks", named) == 1 && read(prefix + "disk_capacity", named) == 4000, "named disk");
                    check(read(prefix + "disks", base + "{display:{Name:Beta}}") == 0, "different disk");
                    for (String key : new String[]{"disks", "disk_capacity", "disk_used", "disk_percent"})
                        check(read(prefix + key, base + "{bad") == -1, "malformed NBT");
                }
                System.out.println("TRIAL local and network Alpha=1 capacity=4000 Beta=0 malformed=-1");
                world.setBlockToAir(ROOT.east());
                break;
            case 210:
                inspectSide(world, ROOT, 1);
                inspectSide(world, RIGHT, -1);
                place(world, ROOT.east(), RSBlocks.CABLE, 0);
                break;
            case 270:
                inspectSide(world, ROOT, 2);
                inspectSide(world, RIGHT, 2);
                retired = target;
                disk = drive(world, RIGHT).getDisks().extractItem(0, 1, false);
                check(!disk.isEmpty(), "eject");
                break;
            case 330:
                inspectSide(world, ROOT, 1);
                inspectSide(world, RIGHT, 1);
                world.setBlockToAir(RIGHT);
                break;
            case 390:
                inspectSide(world, ROOT, 1);
                place(world, RIGHT, RSBlocks.DISK_DRIVE, 0);
                break;
            case 450:
                inspectSide(world, RIGHT, 1);
                check(target != retired, "replacement");
                check(drive(world, RIGHT).getDisks().insertItem(0, disk, false).isEmpty(), "insert");
                break;
            case 510:
                inspectSide(world, ROOT, 2);
                inspectSide(world, RIGHT, 2);
                target = retired;
                long old = read("network_disks", "refinedstorage:storage_disk@1");
                System.out.println("TRIAL retired=" + old);
                check(old == -1, "retired drive");
                System.out.println("TRIAL PASS");
                server.initiateShutdown();
        }
    }

    private static final class Dock extends FluidTank implements ICapabilityProvider {
        Dock() { super(4000); }
        @Override public boolean hasCapability(Capability<?> capability, net.minecraft.util.EnumFacing side) {
            return capability == net.minecraftforge.fluids.capability.CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY;
        }
        @Override public <T> T getCapability(Capability<T> capability, net.minecraft.util.EnumFacing side) {
            return hasCapability(capability, side) ? net.minecraftforge.fluids.capability.CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY.cast(this) : null;
        }
    }

    private static final Dock source = new Dock(), sink = new Dock();

    @SubscribeEvent public static void attach(net.minecraftforge.event.AttachCapabilitiesEvent<TileEntity> event) {
        if (!Boolean.getBoolean("fluids") || !(event.getObject() instanceof net.minecraft.tileentity.TileEntityNote)) return;
        event.addCapability(new net.minecraft.util.ResourceLocation("traffictrial:tank"), new ICapabilityProvider() {
            @Override public boolean hasCapability(Capability<?> cap, net.minecraft.util.EnumFacing side) {
                return source.hasCapability(cap, side);
            }
            @Override public <T> T getCapability(Capability<T> cap, net.minecraft.util.EnumFacing side) {
                Dock tank = event.getObject().getPos().equals(ROOT.west(2)) ? source : sink;
                return tank.getCapability(cap, side);
            }
        });
    }

    private static FluidStack water(int amount) { return new FluidStack(FluidRegistry.WATER, amount); }

    private static void auditFluids(int stored, int delivered, int received) throws Exception {
        long stock = read("fluid_stock", "water");
        System.out.println("TRIAL fluid tick=" + tick + " source=" + source.getFluidAmount() + " sink=" + sink.getFluidAmount()
                + " stored=" + stock + " importedMillibucketTicks=" + imports + " exportedMillibucketTicks=" + exports);
        check(stock == stored && sink.getFluidAmount() == 4000 && source.getFluidAmount() == 0, "fluid conservation");
        check(imports == 20L * received && exports == 20L * delivered, "fluid windows");
    }

    private static void fluidTrial(MinecraftServer server, WorldServer world) throws Exception {
        if (tick == 1) {
            world.getChunk(ROOT);
            world.setBlockState(ROOT.west(2), Blocks.NOTEBLOCK.getDefaultState());
            world.setBlockState(ROOT.east(2), Blocks.NOTEBLOCK.getDefaultState());
            sink.fill(water(4000), true);
            installFluids(world);
        }
        if (tick == 80) {
            ItemStack stack = new ItemStack(RSItems.FLUID_STORAGE_DISK, 1, 0);
            RSItems.FLUID_STORAGE_DISK.onUpdate(stack, world, builder, 0, false);
            check(drive(world, ROOT.north()).getDisks().insertItem(0, stack, false).isEmpty(), "fluid disk");
        }
        if (tick == 129) before = energy.getStored();
        if (tick == 149) {
            int after = energy.getStored();
            long measured = read("consumed_energy", "");
            System.out.println("TRIAL energy before=" + before + " after=" + after
                    + " measured=" + measured + " demand=" + read("demand", ""));
            check(before > after && measured == before - after, "FE debit");
        }
        if (tick < 150) return;
        long in = read("imported_fluid", ""), out = read("exported_fluid", "");
        check(in >= 0 && out >= 0 && read("imported_items", "") == 0 && read("exported_items", "") == 0, "flow isolation");
        imports += in;
        exports += out;
        if (tick == 150) {
            source.fill(water(1500), true);
        } else if (tick == 350) {
            auditFluids(1500, 0, 1500);
            sink.drain(500, true);
        } else if (tick == 550) {
            auditFluids(1000, 500, 1500);
            sink.drain(1000, true);
        } else if (tick == 750) {
            auditFluids(0, 1500, 1500);
            source.fill(sink.drain(250, true), true);
        } else if (tick == 950) {
            auditFluids(0, 1750, 1750);
            System.out.println("TRIAL PASS");
            server.initiateShutdown();
        }
    }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (!Boolean.getBoolean("trial") || event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        check(server.isDedicatedServer() && !server.isServerInOnlineMode()
                && new java.io.File("fresh-trial").exists(), "disposable only");
        WorldServer world = server.getWorld(0);
        if (Boolean.getBoolean("fluids")) {
            tick++;
            fluidTrial(server, world);
            return;
        }
        if (Boolean.getBoolean("topology")) {
            tick++;
            topology(server, world);
            return;
        }
        if (++tick == 1) {
            world.getChunk(ROOT);
            input = chest(world, ROOT.west(2));
            output = chest(world, ROOT.east(2));
            for (int i = 0; i < output.getSizeInventory(); i++)
                output.setInventorySlotContents(i, new ItemStack(Blocks.STONE, 64));
            build(world);
        }
        if (tick < 150) return;
        long in = read("imported_items", ""), out = read("exported_items", "");
        check(in >= 0 && out >= 0, "network offline");
        imports += in;
        exports += out;
        if (tick == 150) {
            inspect(world);
            check(output.getCapability(net.minecraftforge.items.CapabilityItemHandler.ITEM_HANDLER_CAPABILITY,
                    net.minecraft.util.EnumFacing.WEST).insertItem(0, diamonds(9), true).getCount() == 9, "full simulation");
            input.setInventorySlotContents(0, diamonds(9));
        } else if (tick == 400) {
            verify(0, 0, 9);
            check(read("network_disk_used", "refinedstorage:storage_disk@1") == 9, "contents");
            output.setInventorySlotContents(0, diamonds(61));
            check(output.getCapability(net.minecraftforge.items.CapabilityItemHandler.ITEM_HANDLER_CAPABILITY,
                    net.minecraft.util.EnumFacing.WEST).insertItem(0, diamonds(9), true).getCount() == 6, "partial simulation");
        } else if (tick == 470) {
            verify(61, 0, 9);
            NetworkNodeExporter exporter = (NetworkNodeExporter)((TileNode<?>)world.getTileEntity(ROOT.east())).getNode();
            check(!exporter.getUpgrades().extractItem(0, 1, false).isEmpty(), "remove stack upgrade");
        } else if (tick == 600) {
            verify(64, 3, 9);
            output.setInventorySlotContents(1, ItemStack.EMPTY);
        } else if (tick == 800) {
            verify(70, 9, 9);
            input.setInventorySlotContents(0, output.decrStackSize(0, 4));
        } else if (tick == 1050) {
            verify(70, 13, 13);
            world.setBlockToAir(ROOT.east());
            world.setBlockToAir(ROOT.north());
        } else if (tick == 1120) {
            check(read("network_disks", "refinedstorage:storage_disk@1") == 1, "removed drive retained");
            check(read("exporters", "") == 0, "removed exporter retained");
            verify(70, 13, 13);
            System.out.println("TRIAL PASS");
            server.initiateShutdown();
        }
    }
}
