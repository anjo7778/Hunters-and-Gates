package com.huntersandgates.transport.aircraft;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import xyz.przemyk.simpleplanes.entities.PlaneEntity;
import xyz.przemyk.simpleplanes.misc.MathUtil;
import xyz.przemyk.simpleplanes.setup.SimplePlanesEntities;
import xyz.przemyk.simpleplanes.setup.SimplePlanesRegistries;
import xyz.przemyk.simpleplanes.setup.SimplePlanesUpgrades;
import xyz.przemyk.simpleplanes.upgrades.Upgrade;
import xyz.przemyk.simpleplanes.upgrades.armor.ArmorUpgrade;
import xyz.przemyk.simpleplanes.upgrades.engines.EngineUpgrade;
import xyz.przemyk.simpleplanes.upgrades.engines.furnace.FurnaceEngineUpgrade;
import xyz.przemyk.simpleplanes.upgrades.seats.SeatsUpgrade;
import xyz.przemyk.simpleplanes.upgrades.storage.ChestUpgrade;

/** Exact Simple Planes 5.3.9 adapter. Flight, collisions, controls, engines,
 * native upgrade inventory and fuel consumption remain owned by that mod. */
public final class SimplePlanesAdapter {
    public static final String PLANE = "simpleplanes:large_plane", HELICOPTER = "simpleplanes:helicopter";
    public static final String VEHICLE_TAG = "huntersgates_vehicle", GENERATION = "huntersgates_generation";
    public static final String DISTANCE = "huntersgates_air_distance";
    public static final double COLLECTION_RADIUS = 6, COLLECTION_HEIGHT = 6;
    private SimplePlanesAdapter() {}

    public static PlaneEntity create(ServerLevel level, UUID entityId, String model, Vec3 position, float yaw) {
        PlaneEntity aircraft = switch (model) {
            case PLANE -> SimplePlanesEntities.LARGE_PLANE.get().create(level);
            case HELICOPTER -> SimplePlanesEntities.HELICOPTER.get().create(level);
            default -> throw new IllegalArgumentException("Unsupported native private aircraft");
        };
        if (aircraft == null) throw new IllegalStateException("The native aircraft factory is unavailable");
        aircraft.setUUID(entityId); aircraft.setMaterial(Blocks.WHITE_CONCRETE);
        install(aircraft, new ArmorUpgrade(aircraft), new ItemStack(Items.IRON_INGOT));
        install(aircraft, new SeatsUpgrade(aircraft), ItemStack.EMPTY);
        install(aircraft, new ChestUpgrade(aircraft), new ItemStack(Items.CHEST));
        var engine = new FurnaceEngineUpgrade(aircraft); install(aircraft, engine, ItemStack.EMPTY);
        engine.itemStackHandler.setStackInSlot(0, new ItemStack(Items.COAL, 16));
        place(aircraft, position, yaw); return aircraft;
    }
    private static void install(PlaneEntity aircraft, Upgrade upgrade, ItemStack part) {
        upgrade.onApply(part);
        aircraft.upgrades.put(SimplePlanesRegistries.UPGRADE_TYPE.getKey(upgrade.getType()), upgrade);
        if (upgrade instanceof EngineUpgrade engine) aircraft.engineUpgrade = engine;
    }
    public static CompoundTag capture(PlaneEntity aircraft) {
        var data = new CompoundTag(); aircraft.saveWithoutId(data);
        data.putString("id", net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(aircraft.getType()).toString());
        return data;
    }
    public static PlaneEntity restore(ServerLevel level, UUID entityId, String model, CompoundTag data, Vec3 position, float yaw) {
        if (!data.contains("id", Tag.TAG_STRING) || !data.getString("id").equals(model)
                || data.getCompound("upgrades").contains("simpleplanes:folding"))
            throw new IllegalArgumentException("The saved native aircraft identity or upgrade policy is unavailable");
        for (String upgrade : data.getCompound("upgrades").getAllKeys()) {
            var key = net.minecraft.resources.ResourceLocation.tryParse(upgrade);
            if (key == null || !SimplePlanesRegistries.UPGRADE_TYPE.containsKey(key))
                throw new IllegalArgumentException("A saved native aircraft upgrade is not installed");
        }
        PlaneEntity aircraft = switch (model) {
            case PLANE -> SimplePlanesEntities.LARGE_PLANE.get().create(level);
            case HELICOPTER -> SimplePlanesEntities.HELICOPTER.get().create(level);
            default -> throw new IllegalArgumentException("Unsupported native private aircraft");
        };
        if (aircraft == null) throw new IllegalStateException("The native aircraft factory is unavailable");
        aircraft.load(data.copy());
        if (!capture(aircraft).getCompound("upgrades").equals(data.getCompound("upgrades")))
            throw new IllegalArgumentException("Native aircraft parts or inventory cannot round-trip without loss");
        aircraft.setUUID(entityId); place(aircraft, position, yaw); return aircraft;
    }
    private static void place(PlaneEntity aircraft, Vec3 position, float yaw) {
        aircraft.moveTo(position.x, position.y, position.z, yaw, 0); aircraft.setDeltaMovement(Vec3.ZERO);
        aircraft.setThrottle(0); aircraft.setPitchUp((byte) 0); aircraft.setYawRight((byte) 0);
        if (aircraft instanceof xyz.przemyk.simpleplanes.entities.HelicopterEntity heli) heli.setMoveUp(false);
        var rotation = MathUtil.toQuaternionf(yaw, 0, 0); aircraft.setQ(rotation); aircraft.setQ_Client(rotation); aircraft.setQ_prev(rotation);
    }
    public static boolean matches(PlaneEntity aircraft, String model) {
        return model.equals(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(aircraft.getType()).toString());
    }
    public static int condition(PlaneEntity aircraft) {
        return Math.clamp(Math.round(100F * aircraft.getHealth() / Math.max(1, aircraft.getMaxHealth())), 0, 100);
    }
    /** Native grounded planes accumulate downward gravity between their
     * four-tick collision updates. Verify real support and actual movement,
     * without mistaking that unexecuted downward force for taxiing or flight. */
    public static boolean stoppedOnGround(PlaneEntity aircraft) {
        Vec3 motion=aircraft.getDeltaMovement();
        double moved=aircraft.position().distanceToSqr(new Vec3(aircraft.xo,aircraft.yo,aircraft.zo));
        if(!aircraft.onGround()||aircraft.getThrottle()!=0||!Double.isFinite(motion.lengthSqr())||!Double.isFinite(moved)
                ||motion.horizontalDistanceSqr()>.0025||motion.y>.05||moved>.0025)return false;
        var box=aircraft.getBoundingBox();
        var support=new AABB(box.minX+.1,box.minY-.06,box.minZ+.1,box.maxX-.1,box.minY+.01,box.maxZ-.1);
        return aircraft.level().getBlockCollisions(aircraft,support).iterator().hasNext();
    }
    /** Conservative mesh envelope exceeds native 3x2.3 / 2.5x2.2 hitboxes;
     * the native large-plane wingspan itself is 122/16 = 7.625 blocks. */
    public static AABB envelope(Vec3 position) {
        return new AABB(position.x - COLLECTION_RADIUS, position.y + .01, position.z - COLLECTION_RADIUS,
                position.x + COLLECTION_RADIUS, position.y + COLLECTION_HEIGHT, position.z + COLLECTION_RADIUS);
    }
    public static boolean clear(ServerLevel level, Vec3 position, boolean verticalDeparture, Entity ignored) {
        AABB space = envelope(position); var min = BlockPos.containing(space.minX, space.minY, space.minZ);
        var max = BlockPos.containing(space.maxX, space.maxY, space.maxZ);
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++)
            if (!level.hasChunk(x, z)) return false;
        if (!level.noCollision(ignored, space) || !level.getEntities(ignored, space, Entity::isAlive).isEmpty()) return false;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            BlockPos floor = BlockPos.containing(position.x + x, position.y - .01, position.z + z);
            if (level.getBlockState(floor).getCollisionShape(level, floor).isEmpty()) return false;
        }
        if (verticalDeparture) for (int x = min.getX(); x <= max.getX(); x++) for (int z = min.getZ(); z <= max.getZ(); z++)
            for (int y = max.getY() + 1; y <= Math.min(level.getMaxBuildHeight() - 1, position.y + 47); y++) {
                var block = new BlockPos(x, y, z);
                if (!level.getBlockState(block).getCollisionShape(level, block).isEmpty()) return false;
            }
        return true;
    }
}
