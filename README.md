# Thai Block Hunt (Forge 1.20.1)

ม็อด Minecraft Forge 1.20.1 — สุ่มพยัญชนะไทยกลางจอ ผู้เล่นต้องหาบล็อกที่ชื่อภาษาไทยขึ้นต้นด้วยตัวอักษรนั้นให้ทัน
หมดเวลา ชังก์จะถูกลบจากบนลงล่าง แล้วคืนสภาพให้เหมือนเดิม (รวมของในหีบ)

## ฟีเจอร์
- สุ่มพยัญชนะไทยทุก ๆ 4–6 นาที (ปรับได้)
- UI นับถอยหลัง + เพลงวนซ้ำ + เสียงติ๊กช่วง 5 วินาทีสุดท้าย
- ตั้งเวลาได้ทุกขั้นตอน: หา / ลบ / รอ / คืนสภาพ
- คืนสภาพบล็อกและ block entity ทั้งชังก์

## ติดตั้ง
ดาวน์โหลด `.jar` จาก Releases หรือ Actions แล้วใส่โฟลเดอร์ `mods` (ทั้งเซิร์ฟเวอร์และไคลเอนต์)

## Config
`config/thaiblockhunt-common.toml` — เวลาต่าง ๆ, chunkRadius, keepBedrock, musicSound, musicVolume
`config/thaiblockhunt_names.json` — รายชื่อบล็อกภาษาไทย (`"minecraft:stone": "หิน"`) เพิ่มเองได้

## คำสั่ง (OP)
- `/thaihunt start [ตัวอักษร]`
- `/thaihunt stop`

## Build
JDK 17 แล้วรัน `gradle build` (Gradle 8.1.1) ได้ jar ใน `build/libs`

## หมายเหตุ
- ถ้าเกมแครชระหว่างอีเวนต์ ชังก์ที่ถูกลบจะหายถาวร ควรสำรองโลกไว้
- License: MIT
