package com.huntersandgates.food.world;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;

/** Original, deterministic vanilla-block food premises. Geometry is separate from approval and placement. */
public final class FoodDistrictPlan {
    public static final int MAX_SITES = 24;
    public static final int SITE_SIZE = 17;
    public static final int SITE_SPACING = 23;
    public record BusinessSpec(String id, String kind, String name) {
        public BusinessSpec {
            if (id == null || id.isBlank() || id.length() > 100) throw new IllegalArgumentException("Invalid food business id");
            kind = Objects.requireNonNull(kind).toUpperCase(Locale.ROOT);
            if (!KINDS.contains(kind)) throw new IllegalArgumentException("Unknown food business kind: " + kind);
            if (name == null || name.isBlank() || name.length() > 80) throw new IllegalArgumentException("Invalid food business name");
        }
    }
    public record Site(String id, String kind, String name, BlockPos floorOrigin, AABB bounds,
                       BlockPos entrance, BlockPos counter, BlockPos kitchen, BlockPos storage,
                       BlockPos production, BlockPos loadingDock, List<BlockPos> tables,
                       List<BlockPos> seats, List<BlockPos> cropPlots, List<BlockPos> livestockPens, List<BlockPos> optionalPlots, List<BlockPos> optionalKitchenSlots, List<BlockPos> riceBeds, List<BlockPos> coffeePlots) {
        public Site {
            floorOrigin = floorOrigin.immutable(); entrance = entrance.immutable(); counter = counter.immutable();
            kitchen = kitchen.immutable(); storage = storage.immutable(); production = production.immutable();
            loadingDock = loadingDock.immutable(); tables = List.copyOf(tables); seats = List.copyOf(seats);
            cropPlots = List.copyOf(cropPlots); livestockPens = List.copyOf(livestockPens); optionalPlots = List.copyOf(optionalPlots); optionalKitchenSlots = List.copyOf(optionalKitchenSlots); riceBeds = List.copyOf(riceBeds); coffeePlots = List.copyOf(coffeePlots);
        }
        public BlockPos workStation(String role) {
            return switch (role.toUpperCase(Locale.ROOT)) {
                case "CHEF", "BAKER", "PROCESSOR", "COOK" -> kitchen;
                case "SERVER", "CLERK", "CASHIER", "SHOPKEEPER" -> counter;
                case "DRIVER", "COURIER", "PORTER" -> loadingDock;
                case "FARMER", "GROWER", "RANCHER", "FISHER", "FISHERMAN" -> production;
                default -> storage;
            };
        }
        public boolean contains(BlockPos pos) { return bounds.contains(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5); }
    }
    public record Placement(BlockPos position, BlockState state) {
        public Placement { position = position.immutable(); Objects.requireNonNull(state); }
    }
    public record SignLabel(BlockPos position, List<String> lines) {
        public SignLabel { position = position.immutable(); lines = List.copyOf(lines); }
    }
    public static final List<String> KINDS = List.of("FARM", "GREENHOUSE", "LIVESTOCK", "FISHERY", "FOOD_FACTORY",
            "WAREHOUSE", "AGRICULTURAL_CENTER", "SUPERMARKET", "CONVENIENCE_STORE", "KOREAN_RESTAURANT",
            "JAPANESE_RESTAURANT", "FAST_FOOD", "STEAKHOUSE", "CAFE", "BAKERY", "BUTCHER", "FISH_MARKET",
            "HUNTER_CAFETERIA", "GUILD_CAFETERIA");
    private final BlockPos origin;
    private final List<BusinessSpec> specs;
    private final List<Site> sites;
    private final List<Placement> placements;
    private final List<SignLabel> signs;
    private final String fingerprint;

    private FoodDistrictPlan(BlockPos origin, List<BusinessSpec> specs, List<Site> sites, List<Placement> placements, List<SignLabel> signs) {
        this.origin = origin.immutable(); this.specs = List.copyOf(specs); this.sites = List.copyOf(sites);
        this.placements = List.copyOf(placements); this.signs = List.copyOf(signs);
        StringBuilder identity = new StringBuilder("food-district-v1:").append(origin.asLong());
        for (BusinessSpec spec : specs) for (String part : List.of(spec.id(), spec.kind(), spec.name())) identity.append('|').append(part.length()).append(':').append(part);
        for (Placement placement : placements) identity.append('|').append(placement.position().asLong()).append(':').append(placement.state());
        try { fingerprint = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(identity.toString().getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    /** Floor origin must be in a clear, loaded area. Calling this performs no world writes or chunk loads. */
    public static FoodDistrictPlan plan(BlockPos origin, List<BusinessSpec> businesses) {
        Objects.requireNonNull(origin); Objects.requireNonNull(businesses);
        if (businesses.isEmpty() || businesses.size() > MAX_SITES) throw new IllegalArgumentException("Food district requires 1–24 sites");
        if (businesses.stream().map(BusinessSpec::id).distinct().count() != businesses.size()) throw new IllegalArgumentException("Duplicate food business id");
        if (Math.abs((long) origin.getX()) > 29_999_000 || Math.abs((long) origin.getZ()) > 29_999_000)
            throw new IllegalArgumentException("District exceeds world coordinates");
        var placements = new LinkedHashMap<BlockPos, BlockState>(); var sites = new ArrayList<Site>(); var signs = new ArrayList<SignLabel>();
        int columns = Math.min(4, businesses.size());
        for (int i = 0; i < businesses.size(); i++) {
            var business = businesses.get(i); BlockPos base = origin.offset((i % columns) * SITE_SPACING, 0, (i / columns) * SITE_SPACING);
            sites.add(buildSite(base, business, placements, signs));
        }
        // Wide connected pedestrian/service lanes. The lane itself is the ground; it needs clear space too.
        for (int i = 0; i < businesses.size(); i++) {
            int row = i / columns, col = i % columns;
            BlockPos base = origin.offset(col * SITE_SPACING, 0, row * SITE_SPACING);
            for (int x = -3; x < SITE_SPACING - 3; x++) for (int z = -5; z < 0; z++)
                put(placements, base.offset(x, 0, z), ((x + z) % 5 == 0 ? Blocks.SMOOTH_STONE : Blocks.GRAY_CONCRETE).defaultBlockState());
            if (row > 0) for (int x = -3; x < 0; x++) for (int z = -SITE_SPACING; z < -3; z++)
                put(placements, base.offset(x, 0, z), Blocks.GRAY_CONCRETE.defaultBlockState());
        }
        return new FoodDistrictPlan(origin, businesses, sites,
                placements.entrySet().stream().map(e -> new Placement(e.getKey(), e.getValue()))
                        .sorted(java.util.Comparator.comparingInt(p -> placementPhase(p.state()))).toList(), signs);
    }

    private static Site buildSite(BlockPos base, BusinessSpec spec, Map<BlockPos, BlockState> out, List<SignLabel> signs) {
        String kind = spec.kind(); boolean field = kind.equals("FARM") || kind.equals("AGRICULTURAL_CENTER") || kind.equals("LIVESTOCK") || kind.equals("FISHERY");
        boolean greenhouse = kind.equals("GREENHOUSE"); boolean industrial = kind.equals("FOOD_FACTORY") || kind.equals("WAREHOUSE") || kind.equals("AGRICULTURAL_CENTER");
        boolean restaurant = isRestaurant(kind);
        BlockState floor = (field || greenhouse ? Blocks.DIRT : industrial ? Blocks.SMOOTH_STONE : Blocks.SMOOTH_QUARTZ).defaultBlockState();
        for (int x = 0; x < SITE_SIZE; x++) for (int z = 0; z < SITE_SIZE; z++) put(out, base.offset(x, 0, z), floor);
        BlockState accent = switch (kind) {
            case "KOREAN_RESTAURANT", "STEAKHOUSE" -> Blocks.RED_TERRACOTTA.defaultBlockState();
            case "JAPANESE_RESTAURANT", "FISH_MARKET", "FISHERY" -> Blocks.BLUE_TERRACOTTA.defaultBlockState();
            case "FAST_FOOD", "BAKERY", "CAFE" -> Blocks.ORANGE_TERRACOTTA.defaultBlockState();
            case "HUNTER_CAFETERIA", "GUILD_CAFETERIA" -> Blocks.CYAN_TERRACOTTA.defaultBlockState();
            default -> Blocks.GREEN_TERRACOTTA.defaultBlockState();
        };
        if (field) {
            for (int x = 0; x < SITE_SIZE; x++) for (int z = 0; z < SITE_SIZE; z++) if (x == 0 || z == 0 || x == 16 || z == 16)
                put(out, base.offset(x, 1, z), Blocks.OAK_FENCE.defaultBlockState());
            put(out, base.offset(8, 1, 0), Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.OPEN, true));
        } else {
            for (int x = 0; x < SITE_SIZE; x++) for (int z = 0; z < SITE_SIZE; z++) {
                if (x == 0 || z == 0 || x == 16 || z == 16) for (int y = 1; y <= 4; y++) {
                    boolean window = greenhouse || y >= 2 && y <= 3 && ((x == 0 || x == 16) ? z % 4 != 0 : x % 4 != 0);
                    put(out, base.offset(x, y, z), window ? Blocks.GLASS.defaultBlockState() : y == 4 ? accent : Blocks.WHITE_CONCRETE.defaultBlockState());
                }
                put(out, base.offset(x, 5, z), greenhouse ? Blocks.GLASS.defaultBlockState() : Blocks.SMOOTH_QUARTZ.defaultBlockState());
            }
            for (int x : new int[]{7, 8}) {
                put(out, base.offset(x, 1, 0), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH)
                        .setValue(DoorBlock.OPEN, true).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
                put(out, base.offset(x, 2, 0), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH)
                        .setValue(DoorBlock.OPEN, true).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            }
            for (int x : new int[]{4, 12}) for (int z : new int[]{4, 12}) put(out, base.offset(x, 4, z), Blocks.SEA_LANTERN.defaultBlockState());
        }
        // Keep every waypoint in walkable air, adjacent to its equipment.
        BlockPos entrance = base.offset(8, 1, -1), counter = base.offset(8, 1, 4), kitchen = base.offset(11, 1, 12);
        BlockPos storage = base.offset(3, 1, 13), production = base.offset(8, 1, 10), dock = base.offset(12, 1, -2);
        for (int x = 2; x <= 4; x++) put(out, base.offset(x, 1, 15), Blocks.BARREL.defaultBlockState());
        put(out, base.offset(13, 1, 14), Blocks.SMOKER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        put(out, base.offset(14, 1, 14), Blocks.CRAFTING_TABLE.defaultBlockState());
        put(out, base.offset(12, 1, 14), Blocks.WATER_CAULDRON.defaultBlockState());
        put(out, base.offset(13, 1, 15), Blocks.BRICKS.defaultBlockState());
        for (int x = 5; x <= 10; x++) put(out, base.offset(x, 1, 5), accent);
        // A writable, waxed sign is the player interaction/menu anchor. Root handles menu inventory authority.
        BlockPos sign = base.offset(8, 2, 5);
        put(out, sign, Blocks.OAK_SIGN.defaultBlockState());
        signs.add(new SignLabel(sign, List.of(shortName(spec.name()), readable(kind), "Food menu", "Right-click staff")));
        var tables = new ArrayList<BlockPos>(); var seats = new ArrayList<BlockPos>(); var crops = new ArrayList<BlockPos>(); var pens = new ArrayList<BlockPos>(); var optionalPlots = new ArrayList<BlockPos>(); var optionalKitchenSlots = new ArrayList<BlockPos>(); var riceBeds = new ArrayList<BlockPos>(); var coffeePlots = new ArrayList<BlockPos>();
        if (restaurant || kind.equals("FOOD_FACTORY")) for (int x = 5; x <= 10; x++) {
            BlockPos slot = base.offset(x, 2, 15); put(out, slot.below(), Blocks.BRICKS.defaultBlockState()); optionalKitchenSlots.add(slot);
        }
        if (restaurant) {
            for (int x : new int[]{3, 8, 13}) for (int z : new int[]{8, 11}) {
                BlockPos table = base.offset(x, 1, z); put(out, table, Blocks.OAK_FENCE.defaultBlockState());
                put(out, table.above(), Blocks.SPRUCE_PRESSURE_PLATE.defaultBlockState()); tables.add(table);
                for (int dx : new int[]{-1, 1}) {
                    BlockPos seat = table.offset(dx, 0, 0); seats.add(seat);
                    put(out, seat, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, dx < 0 ? Direction.EAST : Direction.WEST));
                }
            }
            production = kitchen;
        } else if (kind.equals("FARM") || kind.equals("AGRICULTURAL_CENTER") || greenhouse) {
            for (int x = 2; x <= 14; x++) for (int z = 7; z <= 12; z++) {
                if (x == 8) { put(out, base.offset(x, -1, z), Blocks.STONE.defaultBlockState()); put(out, base.offset(x, 0, z), Blocks.WATER.defaultBlockState()); continue; }
                if (x == 7 || !greenhouse && x == 9) continue; // Worker access beside irrigation.
                BlockPos soil = base.offset(x, 0, z);
                if (greenhouse) {
                    if (x < 6) {
                        put(out, soil, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
                        put(out, soil.above(), Blocks.BEETROOTS.defaultBlockState()); crops.add(soil.above());
                    } else if (x == 9) { put(out, soil.above(), Blocks.SUGAR_CANE.defaultBlockState()); crops.add(soil.above()); }
                    else if (x == 12 && z % 2 == 0) {
                        put(out, soil.above(), Blocks.JUNGLE_LOG.defaultBlockState());
                        put(out, soil.offset(-1, 1, 0), Blocks.COCOA.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
                        crops.add(soil.offset(-1, 1, 0));
                    }
                } else {
                    put(out, soil, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
                    // Crop growth is a real block state. Root commits harvest only once a paid production job finishes.
                    put(out, soil.above(), (x < 6 ? Blocks.WHEAT : x < 11 ? Blocks.CARROTS : Blocks.POTATOES).defaultBlockState()); crops.add(soil.above());
                }
            }
            for (int x : new int[]{2, 3, 4, 5, 10, 11, 12, 13}) {
                BlockPos plot = base.offset(x, 1, 2);
                put(out, plot.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
                crops.add(plot); optionalPlots.add(plot);
            }
            for (int x : new int[]{5, 11}) {
                BlockPos bed = base.offset(x, 0, 3); put(out, bed.below(), Blocks.DIRT.defaultBlockState());
                put(out, bed, Blocks.WATER.defaultBlockState()); riceBeds.add(bed);
            }
            if (greenhouse) for (int x : new int[]{6, 9}) {
                BlockPos plot = base.offset(x, 1, 2);
                put(out, plot.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
                crops.add(plot); coffeePlots.add(plot);
            }
            production = base.offset(7, 1, 10);
            if (!greenhouse) for (int x : new int[]{2, 4, 12, 14}) {
                put(out, base.offset(x, 0, 4), Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
                put(out, base.offset(x, 1, 4), Blocks.PUMPKIN_STEM.defaultBlockState()); crops.add(base.offset(x, 1, 4));
            }
            put(out, base.offset(2, 1, 3), Blocks.COMPOSTER.defaultBlockState());
        } else if (kind.equals("LIVESTOCK")) {
            for (int x = 2; x <= 14; x++) for (int z = 7; z <= 12; z++) if (x == 2 || x == 14 || z == 7 || z == 12 || x == 6 || x == 10)
                put(out, base.offset(x, 1, z), Blocks.OAK_FENCE.defaultBlockState());
            for (int x : new int[]{4, 8, 12}) {
                put(out, base.offset(x, 1, 7), Blocks.OAK_FENCE_GATE.defaultBlockState());
                pens.add(base.offset(x, 1, 10)); put(out, base.offset(x, 1, 12), Blocks.HAY_BLOCK.defaultBlockState());
            }
            production = base.offset(8, 1, 6);
        } else if (kind.equals("FISHERY")) {
            for (int x = 2; x <= 14; x++) for (int z = 7; z <= 12; z++) {
                put(out, base.offset(x, -2, z), Blocks.STONE.defaultBlockState());
                put(out, base.offset(x, -1, z), Blocks.WATER.defaultBlockState());
                put(out, base.offset(x, 0, z), Blocks.WATER.defaultBlockState());
            }
            for (int x = 1; x <= 15; x++) for (int z = 6; z <= 13; z++) if (x == 1 || x == 15 || z == 6 || z == 13)
                put(out, base.offset(x, -1, z), Blocks.STONE.defaultBlockState());
            for (int z = 7; z <= 12; z++) put(out, base.offset(8, 0, z), Blocks.OAK_PLANKS.defaultBlockState());
            for (int x : new int[]{3, 5, 11, 13}) for (int z : new int[]{8, 10}) {
                BlockPos kelp = base.offset(x, -1, z); put(out, kelp, Blocks.KELP.defaultBlockState()); crops.add(kelp);
            }
            production = base.offset(8, 1, 10);
        } else {
            // Shelves and process lines leave a central aisle and counter clear.
            for (int x : new int[]{2, 13}) for (int z = 7; z <= 12; z += 2) {
                put(out, base.offset(x, 1, z), industrial ? Blocks.SMOKER.defaultBlockState() : Blocks.BARREL.defaultBlockState());
                if (industrial) put(out, base.offset(x, 2, z), Blocks.IRON_TRAPDOOR.defaultBlockState());
            }
            if (kind.equals("FOOD_FACTORY")) for (int x = 5; x <= 10; x++) put(out, base.offset(x, 1, 12), Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
        }
        return new Site(spec.id(), kind, spec.name(), base, new AABB(base.getX(), base.getY(), base.getZ(), base.getX() + 17, base.getY() + 6, base.getZ() + 17),
                entrance, counter, kitchen, storage, production, dock, tables, seats, crops, pens, optionalPlots, optionalKitchenSlots, riceBeds, coffeePlots);
    }
    public static boolean isRestaurant(String kind) {
        return List.of("KOREAN_RESTAURANT", "JAPANESE_RESTAURANT", "FAST_FOOD", "STEAKHOUSE", "CAFE", "BAKERY", "HUNTER_CAFETERIA", "GUILD_CAFETERIA").contains(kind);
    }
    private static int placementPhase(BlockState state) {
        // Basin supports must exist before source water gets its first native fluid tick.
        if (state.getBlock() instanceof net.minecraft.world.level.block.BushBlock || state.is(Blocks.KELP) || state.is(Blocks.KELP_PLANT)
                || state.is(Blocks.SUGAR_CANE) || state.is(Blocks.COCOA)) return 2;
        return state.getFluidState().isEmpty() ? 0 : 1;
    }
    private static void put(Map<BlockPos, BlockState> map, BlockPos pos, BlockState state) { map.put(pos.immutable(), state); }
    private static String readable(String kind) { String value = kind.toLowerCase(Locale.ROOT).replace('_', ' '); return shortName(value); }
    private static String shortName(String name) { return name.length() <= 18 ? name : name.substring(0, 18); }
    public BlockPos origin() { return origin; }
    public List<BusinessSpec> specs() { return specs; }
    public List<Site> sites() { return sites; }
    public List<Placement> placements() { return placements; }
    public List<SignLabel> signs() { return signs; }
    public String fingerprint() { return fingerprint; }
    public Site site(String id) { return sites.stream().filter(s -> s.id().equals(id)).findFirst().orElse(null); }
    public Site siteAt(BlockPos pos) { return sites.stream().filter(s -> s.contains(pos)).findFirst().orElse(null); }
}
