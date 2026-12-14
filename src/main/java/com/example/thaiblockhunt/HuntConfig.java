package com.example.thaiblockhunt;

import net.minecraftforge.common.ForgeConfigSpec;

public final class HuntConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue ENABLED, KEEP_BEDROCK, PROTECT_PLACED;
    public static final ForgeConfigSpec.DoubleValue MIN_INTERVAL_MIN, MAX_INTERVAL_MIN, VOLUME;
    public static final ForgeConfigSpec.IntValue FIND_SECONDS, WIPE_SECONDS, HOLD_SECONDS, RESTORE_SECONDS, CHUNK_RADIUS, MAX_MS;
    public static final ForgeConfigSpec.ConfigValue<String> MUSIC;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        ENABLED = b.comment("เปิด/ปิดอีเวนต์อัตโนมัติ").define("enabled", true);
        MIN_INTERVAL_MIN = b.comment("เวลาน้อยสุดก่อนอีเวนต์ถัดไป (นาที)").defineInRange("minIntervalMinutes", 4.0, 0.1, 1440.0);
        MAX_INTERVAL_MIN = b.comment("เวลามากสุด (นาที) เท่ากับ min = ตายตัว, ต่างกัน = สุ่ม").defineInRange("maxIntervalMinutes", 6.0, 0.1, 1440.0);
        FIND_SECONDS = b.comment("เวลาให้หาบล็อก (วินาที)").defineInRange("findSeconds", 25, 3, 600);
        WIPE_SECONDS = b.comment("เวลาที่ใช้ลบชังก์จากบนลงล่าง (วินาที)").defineInRange("wipeSeconds", 3, 1, 120);
        HOLD_SECONDS = b.comment("ปล่อยโล่งไว้กี่วินาทีก่อนเริ่มคืนสภาพ").defineInRange("holdSeconds", 10, 0, 3600);
        RESTORE_SECONDS = b.comment("เวลาที่ใช้คืนสภาพ (วินาที)").defineInRange("restoreSeconds", 8, 1, 300);
        CHUNK_RADIUS = b.comment("รัศมีชังก์รอบผู้เล่น (0 = ชังก์เดียว, 3 = 7x7, 8 = 17x17) ยิ่งมากยิ่งแลค").defineInRange("chunkRadius", 3, 0, 8);
        MAX_MS = b.comment("งบเวลาสูงสุดต่อ tick ตอนลบ/คืนสภาพ (มิลลิวินาที) ถ้าเครื่องช้าม็อดจะทำช้าลงเองแทนที่จะทำให้เซิร์ฟค้าง").defineInRange("maxMillisPerTick", 40, 5, 200);
        PROTECT_PLACED = b.comment("บล็อกที่ผู้เล่นวางระหว่างช่วงหาบล็อก จะไม่ถูกลบ").define("protectPlacedBlocks", true);
        KEEP_BEDROCK = b.comment("ไม่ลบเบดร็อก").define("keepBedrock", true);
        MUSIC = b.comment("ID เสียงเพลงช่วงหาบล็อก (ค่าเริ่มต้นเป็นเพลงต้นฉบับของม็อด, ว่าง = ปิด)").define("musicSound", "thaiblockhunt:hunt_music");
        VOLUME = b.comment("ความดังเพลง").defineInRange("musicVolume", 0.6, 0.0, 1.0);
        SPEC = b.build();
    }
}
