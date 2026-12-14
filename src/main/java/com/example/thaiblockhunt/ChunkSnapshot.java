package com.example.thaiblockhunt;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/** เก็บสถานะบล็อก + block entity ทั้งชังก์ไว้ในหน่วยความจำ เพื่อคืนสภาพ */
final class ChunkSnapshot {
    private static final int FLAGS = 2 | 16; // ส่งให้ client, ไม่ทำ neighbor update
    final ServerLevel level;
    final int minX, minZ, minY, maxY;
    final BlockState[] states;
    final Map<Long, CompoundTag> tiles = new HashMap<>();

    ChunkSnapshot(ServerLevel level, ChunkPos cp) {
        this.level = level;
        this.minX = cp.getMinBlockX();
        this.minZ = cp.getMinBlockZ();
        this.minY = level.getMinBuildHeight();
        this.maxY = level.getMaxBuildHeight();
        this.states = new BlockState[(maxY - minY) * 256];
        LevelChunk chunk = level.getChunk(cp.x, cp.z);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int y = minY; y < maxY; y++)
            for (int z = 0; z < 16; z++)
                for (int x = 0; x < 16; x++)
                    states[idx(x, y, z)] = chunk.getBlockState(m.set(minX + x, y, minZ + z));
        for (BlockPos bp : new ArrayList<>(chunk.getBlockEntitiesPos())) {
            BlockEntity be = chunk.getBlockEntity(bp);
            if (be != null) tiles.put(bp.asLong(), be.saveWithFullMetadata());
        }
    }

    int height() { return maxY - minY; }
    private int idx(int x, int y, int z) { return ((y - minY) << 8) | (z << 4) | x; }

    /** ลบหนึ่งเลเยอร์ (นับจากบนสุดลงมา) ยกเว้นบล็อกที่ขึ้นต้นด้วยตัวอักษรที่กำหนด */
    void wipeLayer(int fromTop, String letter, boolean keepBedrock) {
        int y = maxY - 1 - fromTop;
        if (y < minY) return;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int z = 0; z < 16; z++)
            for (int x = 0; x < 16; x++) {
                BlockState st = states[idx(x, y, z)];
                if (st.isAir()) continue;
                if (keepBedrock && st.is(Blocks.BEDROCK)) continue;
                if (ThaiNames.isSafe(st.getBlock(), letter)) continue;
                m.set(minX + x, y, minZ + z);
                if (!level.getBlockState(m).isAir()) {
                    level.removeBlockEntity(m); // กันของในหีบดรอป
                    level.setBlock(m, Blocks.AIR.defaultBlockState(), FLAGS);
                }
            }
    }

    /** คืนสภาพหนึ่งเลเยอร์ (นับจากล่างขึ้นบน) */
    void restoreLayer(int up) {
        int y = minY + up;
        if (y >= maxY) return;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int z = 0; z < 16; z++)
            for (int x = 0; x < 16; x++) {
                BlockState want = states[idx(x, y, z)];
                m.set(minX + x, y, minZ + z);
                BlockState cur = level.getBlockState(m);
                if (cur == want) continue;
                level.removeBlockEntity(m);
                level.setBlock(m, want, FLAGS);
                CompoundTag tag = tiles.get(m.asLong());
                if (tag != null) {
                    BlockEntity be = level.getBlockEntity(m);
                    if (be != null) be.load(tag);
                }
            }
    }

    void restoreAll() {
        for (int i = 0; i < height(); i++) restoreLayer(i);
    }
}
