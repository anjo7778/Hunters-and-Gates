package com.huntersandgates.monster.trial;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.BitSet;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.dungeon.data.DungeonDataManager;
import net.solocraft.dungeon.data.DungeonDataTypes.*;
import net.solocraft.dungeon.data.DungeonDefinition;
import net.solocraft.dungeon.data.MobPoolDefinition;

/**
 * One immutable, explicitly selected practice profile. Validation does not
 * admit anyone, place a structure, spawn a mob, or calculate the native scale.
 */
public final class AdaptiveTrialProfile {
    public static final ResourceLocation DUNGEON = ResourceLocation.parse(AdaptiveTrialAdmission.DUNGEON);
    public static final ResourceLocation DIMENSION = ResourceLocation.parse(AdaptiveTrialAdmission.DIMENSION);
    public static final ResourceLocation STRUCTURE = ResourceLocation.parse("huntersgates:gates/adaptive_practice_v1");
    public static final ResourceLocation POOL = ResourceLocation.parse("huntersgates:adaptive_practice_v1/vindicator");
    public static final String SHA256 = "3c1487ba146fda684c4e80d0374292b4429757f0c3f47ee2854c3db02e5c76df";
    static final String RULES = "adaptive_practice_v1;roster=1..4;source=party_highest;range=1..1000;"
            + "variance=0;waves=2+1;rewards=practice_only_v1";
    static final int SIZE_X = 15, SIZE_Y = 6, SIZE_Z = 13, VOLUME = SIZE_X * SIZE_Y * SIZE_Z;
    static final int MAX_RESOURCE_BYTES = 131_072;
    static final Set<String> RESOURCE_PATHS = Set.of("slr/dungeons/adaptive_practice_v1.json",
            "slr/mob_pools/adaptive_practice_v1/vindicator.json", "structure/gates/adaptive_practice_v1.nbt");

    /** Pure resource/layout checks do not initialize optional native provider classes. */
    private static final class NativeExpected {
        private static final DungeonDefinition EXPECTED_DEFINITION = new DungeonDefinition(DUNGEON, 3, DungeonKind.PRESET,
                Set.of(ProceduralDungeonRank.D), Optional.of(STRUCTURE), Optional.of(new Int3(SIZE_X, SIZE_Y, SIZE_Z)),
                Optional.of(new Int3(0, 0, 0)), Optional.of(POOL), Optional.of(POOL), Map.of(), new IntRange(1, 1), 1,
                new LevelRule("party_highest", new IntRange(1, 1000), 0),
                new ShellSettings(true, ResourceLocation.parse("minecraft:bedrock"), 1, true, true),
                List.of(new Region("arena", "combat", new Bounds3(new Int3(1, 1, 1), new Int3(13, 4, 11)))), List.of(),
                List.of(new Marker("entry", "player_start", "", new Int3(7, 1, 2)),
                        new Marker("return", "return_portal", "", new Int3(7, 1, 11)),
                        new Marker("guard_left", "mob_spawn", "guards", new Int3(4, 1, 6)),
                        new Marker("guard_right", "mob_spawn", "guards", new Int3(10, 1, 6)),
                        new Marker("champion", "boss_spawn", "champion", new Int3(7, 1, 10))),
                List.of(new Encounter("practice", Optional.of("arena"), List.of(
                        new EncounterWave("guards", "guards", POOL, new IntRange(2, 2), 0, false, Optional.empty()),
                        new EncounterWave("champion", "champion", POOL, new IntRange(1, 1), 20, true, Optional.empty())),
                        List.of())), List.of(), List.of(), DungeonTopology.LINEAR);
        private static final MobPoolDefinition EXPECTED_POOL = new MobPoolDefinition(POOL, 2,
                List.of(new MobPoolEntry(new EntitySelector(SelectorKind.ENTITY, ResourceLocation.parse("minecraft:vindicator")),
                        1, Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(0))));
    }

    static boolean definitionMatches(DungeonDefinition dungeon, MobPoolDefinition pool) {
        return NativeExpected.EXPECTED_DEFINITION.equals(dungeon) && NativeExpected.EXPECTED_POOL.equals(pool);
    }

    /** Checks both original parsed owner data and actual resource/cache contents on every admission or activation. */
    static String blocker(ServerLevel level) {
        if (level == null || !level.getServer().isSameThread()) return "The original native server context is unavailable";
        try {
            var snapshot = DungeonDataManager.snapshot();
            if (!definitionMatches(snapshot.dungeon(DUNGEON).orElse(null), snapshot.mobPool(POOL).orElse(null)))
                return "The loaded native practice definition or mob pool changed";
            var resources = new TreeMap<String, byte[]>();
            for (var path : RESOURCE_PATHS) {
                var resource = level.getServer().getResourceManager().getResource(ResourceLocation.fromNamespaceAndPath("huntersgates", path));
                if (resource.isEmpty()) return "An immutable practice resource is missing";
                try (var input = resource.get().open()) {
                    var bytes = input.readNBytes(MAX_RESOURCE_BYTES + 1);
                    if (bytes.length > MAX_RESOURCE_BYTES) return "A practice resource exceeds its fixed bound";
                    resources.put(path, bytes);
                }
            }
            if (!SHA256.equals(fingerprint(resources))) return "The immutable practice resources changed";
            var template = level.getServer().getStructureManager().get(STRUCTURE).orElse(null);
            if (template == null || template.getSize().getX() != SIZE_X || template.getSize().getY() != SIZE_Y
                    || template.getSize().getZ() != SIZE_Z || !templateMatches(template.save(new CompoundTag())))
                return "The actual cached native practice structure changed";
            return "";
        } catch (IOException | RuntimeException invalid) {
            return "The original practice profile could not be verified";
        }
    }

    /** Same length-prefix algorithm as tools/create_adaptive_practice.py; not a source of permission. */
    static String fingerprint(Map<String, byte[]> resources) {
        if (resources == null || !resources.keySet().equals(RESOURCE_PATHS))
            throw new IllegalArgumentException("Practice fingerprint needs its exact resource set");
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            field(digest, RULES.getBytes(StandardCharsets.UTF_8));
            for (var entry : new TreeMap<>(resources).entrySet()) {
                if (entry.getValue() == null || entry.getValue().length > MAX_RESOURCE_BYTES)
                    throw new IllegalArgumentException("Practice resource exceeds its fixed bound");
                field(digest, entry.getKey().getBytes(StandardCharsets.UTF_8)); field(digest, entry.getValue());
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("Required SHA-256 is unavailable", unavailable);
        }
    }
    private static void field(MessageDigest digest, byte[] value) {
        digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(value.length).array()); digest.update(value);
    }

    /**
     * Native template loading reorders its blocks and palette. Compare the
     * complete bounded layout semantically, retaining explicit air and light;
     * a file hash alone cannot detect an older modified template in the cache.
     */
    static boolean templateMatches(CompoundTag tag) {
        try {
            if (tag == null || !tag.getAllKeys().equals(Set.of("DataVersion", "size", "palette", "blocks", "entities"))
                    || !tag.contains("DataVersion", Tag.TAG_INT) || tag.getInt("DataVersion") != 3955
                    || !tag.contains("size", Tag.TAG_LIST) || !tag.contains("palette", Tag.TAG_LIST)
                    || !tag.contains("blocks", Tag.TAG_LIST) || !tag.contains("entities", Tag.TAG_LIST)) return false;
            var size = (ListTag) tag.get("size"); var palette = (ListTag) tag.get("palette");
            var blocks = (ListTag) tag.get("blocks"); var entities = (ListTag) tag.get("entities");
            if (!vector(size) || size.getInt(0) != SIZE_X || size.getInt(1) != SIZE_Y || size.getInt(2) != SIZE_Z
                    || palette.size() != 3 || palette.getElementType() != Tag.TAG_COMPOUND
                    || blocks.size() != VOLUME || blocks.getElementType() != Tag.TAG_COMPOUND || !entities.isEmpty()) return false;
            int[] paletteKinds = new int[3]; var seenKinds = new HashSet<Integer>();
            for (int i = 0; i < palette.size(); i++) {
                int kind = paletteKind(palette.getCompound(i));
                if (kind < 0 || !seenKinds.add(kind)) return false;
                paletteKinds[i] = kind;
            }
            var positions = new BitSet(VOLUME);
            for (int i = 0; i < blocks.size(); i++) {
                var block = blocks.getCompound(i);
                if (!block.getAllKeys().equals(Set.of("pos", "state")) || !block.contains("pos", Tag.TAG_LIST)
                        || !block.contains("state", Tag.TAG_INT)) return false;
                var pos = (ListTag) block.get("pos"); if (!vector(pos)) return false;
                int x = pos.getInt(0), y = pos.getInt(1), z = pos.getInt(2), state = block.getInt("state");
                if (x < 0 || x >= SIZE_X || y < 0 || y >= SIZE_Y || z < 0 || z >= SIZE_Z || state < 0 || state >= 3)
                    return false;
                int index = (y * SIZE_Z + z) * SIZE_X + x;
                if (positions.get(index) || paletteKinds[state] != expectedKind(x, y, z)) return false;
                positions.set(index);
            }
            return positions.cardinality() == VOLUME;
        } catch (RuntimeException malformed) { return false; }
    }
    private static int paletteKind(CompoundTag tag) {
        if (!tag.contains("Name", Tag.TAG_STRING)) return -1;
        var name = tag.getString("Name");
        if (name.equals("minecraft:light")) {
            if (!tag.getAllKeys().equals(Set.of("Name", "Properties")) || !tag.contains("Properties", Tag.TAG_COMPOUND)) return -1;
            var properties = tag.getCompound("Properties");
            return properties.getAllKeys().equals(Set.of("level", "waterlogged"))
                    && properties.contains("level", Tag.TAG_STRING) && properties.getString("level").equals("15")
                    && properties.contains("waterlogged", Tag.TAG_STRING) && properties.getString("waterlogged").equals("false") ? 2 : -1;
        }
        if (!tag.getAllKeys().equals(Set.of("Name"))) return -1;
        return name.equals("minecraft:air") ? 0 : name.equals("minecraft:bedrock") ? 1 : -1;
    }
    private static boolean vector(ListTag value) { return value != null && value.size() == 3 && value.getElementType() == Tag.TAG_INT; }
    private static int expectedKind(int x, int y, int z) {
        if (y == 0 || y == SIZE_Y - 1 || x == 0 || x == SIZE_X - 1 || z == 0 || z == SIZE_Z - 1) return 1;
        return y == 4 && (x == 3 || x == 11) && (z == 3 || z == 9) ? 2 : 0;
    }
    private AdaptiveTrialProfile() {}
}
