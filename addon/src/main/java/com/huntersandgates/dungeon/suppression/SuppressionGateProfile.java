package com.huntersandgates.dungeon.suppression;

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

/** Checked authored room and original native reward pools, before new generation only. */
public final class SuppressionGateProfile {
    public static final ResourceLocation DUNGEON = ResourceLocation.parse(SuppressionGateRule.ID);
    public static final ResourceLocation STRUCTURE = ResourceLocation.parse(SuppressionGateRule.STRUCTURE);
    public static final ResourceLocation DIMENSION = ResourceLocation.parse(SuppressionGateRule.DIMENSION);
    public static final ResourceLocation ORDINARY = ResourceLocation.parse("slrdungeons:kobold_fortress_normal");
    public static final ResourceLocation BOSS = ResourceLocation.parse("slrdungeons:kobold_fortress_boss");
    static final String RULES = "ashglass_vault_v1;fire_storm_entry;native_kill_objective;fixed22;waves2+1;native_kobold_rewards";
    static final String SHA256 = "7c84a3f41b8fff3fdf74ed9de726a29bfd3494874633da6ac21cbfaa1585fa87";
    static final int SIZE_X = SuppressionGateRule.SIZE_X, SIZE_Y = SuppressionGateRule.SIZE_Y,
            SIZE_Z = SuppressionGateRule.SIZE_Z, VOLUME = SIZE_X * SIZE_Y * SIZE_Z;
    static final int MAX_RESOURCE_BYTES = 196_608;
    static final Set<String> RESOURCE_PATHS = Set.of("slr/dungeons/ashglass_vault_v1.json", "structure/gates/ashglass_vault_v1.nbt");
    private static final class NativeExpected {
        static final DungeonDefinition DEFINITION = new DungeonDefinition(DUNGEON, 3, DungeonKind.PRESET,
                Set.of(ProceduralDungeonRank.D), Optional.of(STRUCTURE), Optional.of(new Int3(SIZE_X, SIZE_Y, SIZE_Z)),
                Optional.of(new Int3(0, 0, 0)), Optional.of(ORDINARY), Optional.of(BOSS), Map.of(), new IntRange(1, 1), 1,
                new LevelRule("fixed", new IntRange(22, 22), 0),
                new ShellSettings(true, ResourceLocation.parse("minecraft:bedrock"), 1, true, true),
                List.of(new Region("vault", "combat", new Bounds3(new Int3(1, 1, 1), new Int3(19, 6, 21)))), List.of(),
                List.of(new Marker("entry", "player_start", "", new Int3(10, 1, 3)),
                        new Marker("return", "return_portal", "", new Int3(10, 1, 2)),
                        new Marker("guard_left", "mob_spawn", "guards", new Int3(6, 1, 11)),
                        new Marker("guard_right", "mob_spawn", "guards", new Int3(14, 1, 11)),
                        new Marker("warden", "boss_spawn", "warden", new Int3(10, 1, 19))),
                List.of(new Encounter("vault", Optional.of("vault"), List.of(
                        new EncounterWave("guards", "guards", ORDINARY, new IntRange(2, 2), 0, false, Optional.empty()),
                        new EncounterWave("warden", "warden", BOSS, new IntRange(1, 1), 20, true, Optional.empty())),
                        List.of())), List.of(), List.of(), DungeonTopology.LINEAR);
        static final MobPoolDefinition ORDINARY_POOL = new MobPoolDefinition(ORDINARY, 2, List.of(
                entry("kobold_warrior", 5, 26), entry("kobold_spearman", 4, 30), entry("kobold_shaman", 3, 34)));
        static final MobPoolDefinition BOSS_POOL = new MobPoolDefinition(BOSS, 2, List.of(entry("kargan_the_red_fang", 1, 320)));
        private static MobPoolEntry entry(String entity, int weight, int xp) {
            return new MobPoolEntry(new EntitySelector(SelectorKind.ENTITY, ResourceLocation.fromNamespaceAndPath("slrdungeons", entity)),
                    weight, Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(xp));
        }
    }
    static boolean definitionMatches(DungeonDefinition dungeon, MobPoolDefinition ordinary, MobPoolDefinition boss) {
        return NativeExpected.DEFINITION.equals(dungeon) && NativeExpected.ORDINARY_POOL.equals(ordinary)
                && NativeExpected.BOSS_POOL.equals(boss);
    }
    public static String blocker(ServerLevel level) {
        if (level == null || !level.getServer().isSameThread()) return "The original native server context is unavailable.";
        try {
            var data = DungeonDataManager.snapshot();
            if (!definitionMatches(data.dungeon(DUNGEON).orElse(null), data.mobPool(ORDINARY).orElse(null), data.mobPool(BOSS).orElse(null)))
                return "The loaded Ashglass definition or original reward pools changed; new generation is unavailable.";
            var resources = new TreeMap<String, byte[]>();
            for (String path : RESOURCE_PATHS) {
                var resource = level.getServer().getResourceManager().getResource(ResourceLocation.fromNamespaceAndPath("huntersgates", path));
                if (resource.isEmpty()) return "An original Ashglass resource is missing.";
                try (var input = resource.get().open()) {
                    byte[] bytes = input.readNBytes(MAX_RESOURCE_BYTES + 1);
                    if (bytes.length > MAX_RESOURCE_BYTES) return "An Ashglass resource exceeds its bound.";
                    resources.put(path, bytes);
                }
            }
            if (!SHA256.equals(fingerprint(resources))) return "The versioned Ashglass resources changed.";
            var template = level.getServer().getStructureManager().get(STRUCTURE).orElse(null);
            if (template == null || !templateMatches(template.save(new CompoundTag()))) return "The cached original Ashglass structure changed.";
            return "";
        } catch (IOException | RuntimeException invalid) { return "The original Ashglass profile could not be verified."; }
    }

    static String fingerprint(Map<String, byte[]> resources) {
        if (resources == null || !resources.keySet().equals(RESOURCE_PATHS))
            throw new IllegalArgumentException("Ashglass fingerprint needs its exact resource set");
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            field(digest, RULES.getBytes(StandardCharsets.UTF_8));
            for (var entry : new TreeMap<>(resources).entrySet()) {
                if (entry.getValue() == null || entry.getValue().length > MAX_RESOURCE_BYTES)
                    throw new IllegalArgumentException("Ashglass resource exceeds its fixed bound");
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
        return y == 6 && (x == 4 || x == 16) && (z == 4 || z == 18) ? 2 : 0;
    }
    private SuppressionGateProfile() {}
}
