package com.example.thaiblockhunt;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** เก็บสถานะบล็อก + block entity ทั้งชังก์ไว้ในหน่วยความจำ เพื่อคืนสภาพ (ข้าม section ที่เป็นอากาศล้วน) */
final class ChunkSnapshot {
    private static final int FLAGS = 2 | 16; // ส่งให้ client, ไม่ทำ neighbor update
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    final ServerLevel level;
    final int minX, minZ, minY, maxY;
    final BlockState[][] secs;
    final Map<Long, CompoundTag> tiles = new HashMap<>();
    final Set<Long> prot; // ตำแหน่งที่ห้ามแตะ (บล็อกที่ผู้เล่นวางช่วงหา)

    ChunkSnapshot(ServerLevel level, LevelChunk chunk, Set<Long> prot) {
        this.level = level;
        this.prot = prot;
        ChunkPos cp = chunk.getPos();
        this.minX = cp.getMinBlockX();
        this.minZ = cp.getMinBlockZ();
        this.minY = level.getMinBuildHeight();
        this.maxY = level.getMaxBuildHeight();
        LevelChunkSection[] sections = chunk.getSections();
        this.secs = new BlockState[sections.length][];
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection s = sections[i];
            if (s == null || s.hasOnlyAir()) continue;
            BlockState[] a = new BlockState[4096];
            for (int y = 0; y < 16; y++)
                for (int z = 0; z < 16; z++)
                    for (int x = 0; x < 16; x++)
                        a[(y << 8) | (z << 4) | x] = s.getBlockState(x, y, z);
            secs[i] = a;
        }
        for (BlockPos bp : new ArrayList<>(chunk.getBlockEntitiesPos())) {
            BlockEntity be = chunk.getBlockEntity(bp);
            if (be != null) tiles.put(bp.asLong(), be.saveWithFullMetadata());
        }
    }

    int height() { return maxY - minY; }

    private boolean isProt(BlockPos p) { return !prot.isEmpty() && prot.contains(p.asLong()); }

    /** ลบหนึ่งเลเยอร์ (นับจากบนสุดลงมา) ยกเว้นบล็อกที่ขึ้นต้นด้วยตัวอักษร และบล็อกที่ผู้เล่นวางไว้ */
    void wipeLayer(int fromTop, String letter, boolean keepBedrock) {
        int rel = height() - 1 - fromTop;
        if (rel < 0) return;
        BlockState[] a = secs[rel >> 4];
        if (a == null) return;
        int y = minY + rel;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int z = 0; z < 16; z++)
            for (int x = 0; x < 16; x++) {
                BlockState st = a[((rel & 15) << 8) | (z << 4) | x];
                if (st.isAir()) continue;
                if (keepBedrock && st.is(Blocks.BEDROCK)) continue;
                if (ThaiNames.isSafe(st.getBlock(), letter)) continue;
                m.set(minX + x, y, minZ + z);
                if (isProt(m)) continue;
                if (!level.getBlockState(m).isAir()) {
                    level.removeBlockEntity(m); // กันของในหีบดรอป
                    level.setBlock(m, AIR, FLAGS);
                }
            }
    }

    /** คืนสภาพหนึ่งเลเยอร์ (นับจากล่างขึ้นบน) */
    void restoreLayer(int up) {
        if (up >= height()) return;
        BlockState[] a = secs[up >> 4];
        int y = minY + up;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int z = 0; z < 16; z++)
            for (int x = 0; x < 16; x++) {
                BlockState want = a == null ? AIR : a[((up & 15) << 8) | (z << 4) | x];
                m.set(minX + x, y, minZ + z);
                if (isProt(m)) continue;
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
