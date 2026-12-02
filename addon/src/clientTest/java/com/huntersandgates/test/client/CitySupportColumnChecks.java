package com.huntersandgates.test.client;

import java.util.HashMap;
import java.util.Map;

/** Executable negative controls for exactly the predicate used against final and reopened generated columns. */
public final class CitySupportColumnChecks {
    private CitySupportColumnChecks() {}
    public static void main(String[] args) {
        Map<Integer, String> blocks = new HashMap<>();
        for (int y = 54; y <= 60; y++) blocks.put(y, y == 54 ? "minecraft:stone" : "minecraft:stone_bricks");
        CitySupportColumnProof.Column column = new CitySupportColumnProof.Column() {
            @Override public boolean bearingFloor(int y) { return blocks.containsKey(y) && !"minecraft:water".equals(blocks.get(y)); }
            @Override public boolean dryFullSupport(int y) { return bearingFloor(y); }
            @Override public String blockId(int y) { return blocks.getOrDefault(y, "minecraft:air"); }
        };
        require(CitySupportColumnProof.verify(-64, 320, 60, 54, "minecraft:stone", column) == 6,
                "A continuous column is valid even with intentional empty cellar space above its floor");
        blocks.remove(57);
        reject(() -> CitySupportColumnProof.verify(-64, 320, 60, 54, "minecraft:stone", column), "A concealed mid-column air gap must fail");
        blocks.put(57, "minecraft:water");
        reject(() -> CitySupportColumnProof.verify(-64, 320, 60, 54, "minecraft:stone", column), "A concealed fluid gap must fail");
        blocks.put(57, "minecraft:stone_bricks");
        blocks.remove(60);
        reject(() -> CitySupportColumnProof.verify(-64, 320, 60, 54, "minecraft:stone", column), "A removed native floor must fail");
        blocks.put(60, "minecraft:stone_bricks"); blocks.put(54, "minecraft:dirt");
        reject(() -> CitySupportColumnProof.verify(-64, 320, 60, 54, "minecraft:stone", column), "A replaced original anchor must fail");
        blocks.put(54, "minecraft:stone");
        reject(() -> CitySupportColumnProof.verify(-64, 320, 60, 60, "minecraft:stone", column), "A floor cannot be its own terrain anchor");
        reject(() -> CitySupportColumnProof.verify(-64, 320, 320, 54, "minecraft:stone", column), "A floor cannot escape the build height");
        System.out.println("City support column checks passed: valid cellar plus six corrupt/bounds controls");
    }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static void reject(Runnable operation, String message) {
        boolean rejected = false;
        try { operation.run(); } catch (IllegalStateException expected) { rejected = true; }
        require(rejected, message);
    }
}
