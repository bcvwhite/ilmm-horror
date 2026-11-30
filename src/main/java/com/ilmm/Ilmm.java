package com.ilmm;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.*;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.*;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.*;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.*;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.util.math.*;
import net.minecraft.world.Heightmap;
import java.util.*;

public class Ilmm implements ModInitializer {
    private static final Random R = new Random();
    private static final List<DoorTask> DOORS = new ArrayList<>();
    private static final List<Shadow> SHADOWS = new ArrayList<>();

    @Override
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(s -> {
            for (ServerWorld w : s.getWorlds()) {
                tickDoors(w); tickShadows(w);
                for (ServerPlayerEntity p : w.getPlayers()) {
                    long t = w.getTimeOfDay();
                    if (t < 24000) continue;
                    float st = Math.min(5.0f, (t - 24000) / 24000.0f + 0.5f);
                    if (R.nextFloat() < 0.00045f * st) w.playSound(null, p.getBlockPos().add(R.nextInt(7)-3, 0, R.nextInt(7)-3), SoundEvents.ENTITY_PHANTOM_AMBIENT, SoundCategory.AMBIENT, 0.35f, 0.4f);
                    if (R.nextFloat() < 0.00035f * st) triggerDoor(w, p.getBlockPos());
                    if (R.nextFloat() < 0.00015f * st) stealItem(w, p);
                    if (t >= 48000 && R.nextFloat() < 0.00025f * st) spawnWatcher(w, p);
                }
            }
        });
    }
    private static void tickDoors(ServerWorld w) {
        Iterator<DoorTask> it = DOORS.iterator();
        while (it.hasNext()) {
            DoorTask d = it.next(); if (d.w != w) continue; d.t--;
            if (d.t == 20 || d.t == 10) w.playSound(null, d.p, SoundEvents.BLOCK_WOODEN_DOOR_CLOSE, SoundCategory.BLOCKS, 0.25f, 0.5f);
            if (d.t <= 0) {
                BlockState s = w.getBlockState(d.p);
                if (s.getBlock() instanceof DoorBlock door) {
                    boolean o = s.get(DoorBlock.OPEN); door.setOpen(null, w, s, d.p, !o);
                    if (!o && R.nextFloat() < 0.4f) { BlockPos b = d.p.offset(s.get(DoorBlock.FACING).getOpposite()); spawnShadow(w, b.getX()+0.5, b.getY(), b.getZ()+0.5, 30); }
                }
                it.remove();
            }
        }
    }
    private static void tickShadows(ServerWorld w) {
        Iterator<Shadow> it = SHADOWS.iterator();
        while (it.hasNext()) {
            Shadow sh = it.next(); if (sh.w != w) continue; sh.t--;
            if (!sh.e.isAlive() || sh.t <= 0) { sh.e.discard(); it.remove(); continue; }
            if (sh.t % 4 == 0) w.spawnParticles(ParticleTypes.SMOKE, sh.e.getX(), sh.e.getY()+1, sh.e.getZ(), 2, 0.2, 0.5, 0.2, 0.01);
            for (ServerPlayerEntity p : w.getPlayers()) {
                Vec3d to = sh.e.getPos().add(0, 1.2, 0).subtract(p.getEyePos());
                boolean look = to.length() <= 22.0 && p.getRotationVec(1.0f).normalize().dotProduct(to.normalize()) > 0.965;
                if (look || to.length() < 6.0) {
                    if (look) { p.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 40, 0, false, false)); w.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_WARDEN_HEARTBEAT, SoundCategory.AMBIENT, 1.0f, 0.6f); }
                    sh.e.discard(); it.remove(); break;
                }
            }
        }
    }
    private static void triggerDoor(ServerWorld w, BlockPos c) {
        for (BlockPos pos : BlockPos.iterate(c.add(-10,-3,-10), c.add(10,3,10))) {
            BlockState s = w.getBlockState(pos);
            if (s.getBlock() instanceof DoorBlock && s.get(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
                BlockPos ip = pos.toImmutable();
                if (DOORS.stream().noneMatch(t -> t.p.equals(ip))) { w.playSound(null, ip, SoundEvents.BLOCK_WOODEN_DOOR_OPEN, SoundCategory.BLOCKS, 0.2f, 0.45f); DOORS.add(new DoorTask(w, ip, 30)); break; }
            }
        }
    }
    private static void spawnWatcher(ServerWorld w, ServerPlayerEntity p) {
        double a = R.nextDouble() * Math.PI * 2, d = 12 + R.nextInt(10);
        int x = (int)(p.getX() + Math.cos(a)*d), z = (int)(p.getZ() + Math.sin(a)*d);
        int y = p.getY() < 55 ? (int)p.getY() : w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (w.isAir(new BlockPos(x,y,z)) && w.isAir(new BlockPos(x,y+1,z))) spawnShadow(w, x+0.5, y, z+0.5, 140);
    }
    private static void spawnShadow(ServerWorld w, double x, double y, double z, int t) {
        ArmorStandEntity sh = new ArmorStandEntity(EntityType.ARMOR_STAND, w);
        sh.setPosition(x, y, z); sh.setInvisible(true); sh.setNoGravity(true); sh.setInvulnerable(true);
        sh.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.WITHER_SKELETON_SKULL));
        sh.equipStack(EquipmentSlot.CHEST, blk(Items.LEATHER_CHESTPLATE)); sh.equipStack(EquipmentSlot.LEGS, blk(Items.LEATHER_LEGGINGS)); sh.equipStack(EquipmentSlot.FEET, blk(Items.LEATHER_BOOTS));
        w.spawnEntity(sh); SHADOWS.add(new Shadow(w, sh, t));
    }
    private static ItemStack blk(Item i) { ItemStack s = new ItemStack(i); s.getOrCreateSubNbt("display").putInt("color", 0x050505); return s; }
    private static void stealItem(ServerWorld w, ServerPlayerEntity p) {
        for (BlockPos pos : BlockPos.iterate(p.getBlockPos().add(-8,-3,-8), p.getBlockPos().add(8,3,8))) {
            if (w.getBlockEntity(pos) instanceof Inventory inv) {
                for (int i = 0; i < inv.size(); i++) { ItemStack s = inv.getStack(i); if (!s.isEmpty() && R.nextFloat() < 0.25f) { s.decrement(1); inv.markDirty(); return; } }
            }
        }
        ItemStack inv = p.getInventory().getStack(R.nextInt(27) + 9); if (!inv.isEmpty()) inv.decrement(1);
    }
    private static class DoorTask { ServerWorld w; BlockPos p; int t; DoorTask(ServerWorld w, BlockPos p, int t) { this.w=w; this.p=p; this.t=t; } }
    private static class Shadow { ServerWorld w; ArmorStandEntity e; int t; Shadow(ServerWorld w, ArmorStandEntity e, int t) { this.w=w; this.e=e; this.t=t; } }
}
