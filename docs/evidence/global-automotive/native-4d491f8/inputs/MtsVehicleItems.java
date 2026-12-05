package com.huntersandgates.transport.vehicle;

import com.huntersandgates.transport.vehicle.mixin.MtsItemStackAccess;
import com.huntersandgates.transport.vehicle.mixin.MtsPackParserAccess;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import mcinterface1211.BuilderEntityExisting;
import mcinterface1211.IBuilderItemInterface;
import mcinterface1211.WrapperWorld;
import minecrafttransportsimulator.items.components.AItemPack;
import minecrafttransportsimulator.items.components.AItemPart;
import minecrafttransportsimulator.items.instances.ItemVehicle;
import minecrafttransportsimulator.jsondefs.AJSONPartProvider;
import minecrafttransportsimulator.jsondefs.JSONPart;
import minecrafttransportsimulator.jsondefs.JSONSubDefinition;
import minecrafttransportsimulator.mcinterface.IWrapperItemStack;
import minecrafttransportsimulator.mcinterface.InterfaceManager;
import minecrafttransportsimulator.packloading.PackParser;
import minecrafttransportsimulator.systems.ConfigSystem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/** Original-item provenance and the three inspected native road loadouts.
 * This class never consumes a player's stack or creates a native world object. */
public final class MtsVehicleItems {
    static final String ORIGINAL_STAGE = "huntersgates_mts_original_stage";
    static final String ORIGINAL_STACK = "huntersgates_mts_original_item";
    static final String ORIGINAL_DATA = "huntersgates_mts_original_data";
    static final String ORIGINAL_HAS_DATA = "huntersgates_mts_original_has_data";
    static final String ORIGINAL_YAW = "huntersgates_mts_original_yaw";
    static final int MAX_PAYLOAD = 131_072;
    private static final int MAX_PARTS = 256;
    private static Boolean verifiedEngine;
    private record VerifiedPack(Path source, boolean matches) {}
    private static final Map<String, VerifiedPack> VERIFIED_PACKS = new LinkedHashMap<>();

    record Original(ItemStack stack, ItemVehicle item, CompoundTag data) {}
    private record Profile(Map<Integer, String> defaults, int wheels, int passengers, int cargoSlot, String cargoPart) {}
    private static final Map<String, Profile> PROFILES = profiles();

    private MtsVehicleItems() {}

    /** Null for anything outside the exact reviewed vehicle identities. */
    public static String nativeKey(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof IBuilderItemInterface builder)
                || !(builder.getWrappedItem() instanceof ItemVehicle item)) return null;
        try {
            String key = MtsRoadBackend.nativeKey(item);
            return PROFILES.containsKey(key) && road(item) ? key : null;
        } catch (RuntimeException invalid) { return null; }
    }

    public static String modelId(ItemStack stack) {
        String key = nativeKey(stack);
        return key == null ? null : RoadModelBinding.mtsModelId(key);
    }

    /** Normal native packed items deliberately have no UUID; do not invent one for duplicate checks. */
    public static UUID originalNativeId(ItemStack stack) {
        if (nativeKey(stack) == null) return null;
        var component = stack.get(DataComponents.CUSTOM_DATA);
        if (component == null || !component.copyTag().contains("uniqueUUID")) return null;
        return UUID.fromString(component.copyTag().getString("uniqueUUID"));
    }

    public static BuilderEntityExisting stageOriginal(ServerLevel level, UUID bodyId, ItemStack oneOriginal,
                                                       Vec3 position, float yaw, boolean autonomous) {
        return MtsRoadBackend.INSTANCE.stageOriginal(level, bodyId, oneOriginal, position, yaw, autonomous);
    }

    /** Copies a genuine native stack, retaining all vanilla components and native custom data. */
    public static ItemStack copyNativeStack(IWrapperItemStack stack) {
        if (!(stack instanceof MtsItemStackAccess access)) throw new IllegalArgumentException("Unexpected native item wrapper");
        return access.hg$stack().copy();
    }

    static Original inspectOriginal(ItemStack source) {
        if (source == null || source.getCount() != 1)
            throw new IllegalArgumentException("One original vehicle from the exact qualified runtime is required");
        String key = nativeKey(source);
        if (key == null) throw new IllegalArgumentException("This original is not a supported native road vehicle");
        if (!exactRuntime(RoadModelBinding.mtsModelId(key)))
            throw new IllegalArgumentException("The original vehicle's exact native content sources are unavailable");
        ItemVehicle item = MtsRoadBackend.resolveModel(key);
        ItemStack copy = source.copy();
        CompoundTag data = copy.get(DataComponents.CUSTOM_DATA) == null ? null : copy.get(DataComponents.CUSTOM_DATA).copyTag();
        if (data == null) {
            requireFactory(item, PROFILES.get(key));
        } else {
            requireBounded(data);
            if (!data.getBoolean("spawnedDefaultParts") || !data.contains("fuelTank", Tag.TAG_COMPOUND))
                throw new IllegalArgumentException("Native saved-item data is incomplete; factory defaults cannot replace it");
            // MTS's own getStack() removes its root identity, retaining each
            // installed part's identity. If supplied, the root must agree.
            requireOptionalIdentity(data, "packID", item.definition.packID);
            requireOptionalIdentity(data, "systemName", item.definition.systemName);
            requireOptionalIdentity(data, "subName", item.subDefinition.subName);
            if (data.contains("Passengers") || data.contains("NeoForgeData"))
                throw new IllegalArgumentException("An original item cannot contain independent actors or a managed entity envelope");
            validateParts(item.definition, item.subDefinition, data, new int[] {0}, 0);
            validateFuel(data.getCompound("fuelTank"), item.definition.motorized.fuelCapacity);
        }
        return new Original(copy, item, data);
    }

    static void requireNoLiveIds(ServerLevel level, CompoundTag data) {
        if (data == null) return;
        var world = WrapperWorld.getWrapperFor(level);
        Set<UUID> identities = new HashSet<>();
        checkIds(data, identities, world);
    }

    private static void checkIds(CompoundTag data, Set<UUID> identities, WrapperWorld world) {
        for (String key : data.getAllKeys()) {
            Tag value = data.get(key);
            if (key.equals("uniqueUUID")) {
                UUID id = UUID.fromString(data.getString(key));
                if (!identities.add(id) || world.getEntity(id) != null)
                    throw new IllegalArgumentException("The original item contains a duplicate native identity");
            } else if (value instanceof CompoundTag child) checkIds(child, identities, world);
        }
    }

    static CompoundTag stageTag(ServerLevel level, Original original, float yaw) {
        CompoundTag result = new CompoundTag();
        result.putInt(ORIGINAL_STAGE, 1);
        result.put(ORIGINAL_STACK, original.stack().save(level.registryAccess()));
        result.putBoolean(ORIGINAL_HAS_DATA, original.data() != null);
        if (original.data() != null) result.put(ORIGINAL_DATA, original.data().copy());
        result.putFloat(ORIGINAL_YAW, yaw);
        requireBounded(result);
        return result;
    }

    static Original originalFromStage(ServerLevel level, CompoundTag stage) {
        requireBounded(stage);
        requireStageShape(stage);
        Original original = inspectOriginal(ItemStack.parseOptional(level.registryAccess(), stage.getCompound(ORIGINAL_STACK)));
        boolean hasData = original.data() != null;
        if (stage.getBoolean(ORIGINAL_HAS_DATA) != hasData || hasData && !original.data().equals(stage.get(ORIGINAL_DATA))
                || !hasData && stage.contains(ORIGINAL_DATA))
            throw new IllegalArgumentException("The original item and its staged native payload disagree");
        return original;
    }

    static boolean hasOriginalMarkers(CompoundTag data) {
        return data.contains(ORIGINAL_STAGE) || data.contains(ORIGINAL_STACK) || data.contains(ORIGINAL_HAS_DATA)
                || data.contains(ORIGINAL_DATA) || data.contains(ORIGINAL_YAW);
    }

    private static void requireStageShape(CompoundTag stage) {
        if (!stage.contains(ORIGINAL_STAGE, Tag.TAG_INT) || stage.getInt(ORIGINAL_STAGE) != 1
                || !stage.contains(ORIGINAL_STACK, Tag.TAG_COMPOUND)
                || !stage.contains(ORIGINAL_HAS_DATA, Tag.TAG_BYTE)
                || stage.getByte(ORIGINAL_HAS_DATA) < 0 || stage.getByte(ORIGINAL_HAS_DATA) > 1
                || !stage.contains(ORIGINAL_YAW, Tag.TAG_FLOAT) || !Float.isFinite(stage.getFloat(ORIGINAL_YAW))
                || stage.contains("huntersgates_mts_factory_stage") || stage.contains("entityid"))
            throw new IllegalArgumentException("Invalid or ambiguous original-item stage");
    }

    public static boolean loadoutReady(String model, CompoundTag saved) {
        return loadoutIssue(model, saved).isEmpty();
    }

    /** Manual original custody verifies the native factory assembly without
     * granting that loadout autonomous fuel or handling qualification. */
    static boolean factoryLoadoutIntact(String model, CompoundTag saved) {
        return loadoutIssue(model, saved, false).isEmpty();
    }

    /** Read-only bounded diagnostic for the same strict qualification predicate. */
    public static String loadoutIssue(String model, CompoundTag saved) {
        return loadoutIssue(model, saved, true);
    }

    private static String loadoutIssue(String model, CompoundTag saved, boolean finiteFuel) {
        try {
            if (!exactRuntime(model)) return "The exact native runtime is unavailable";
            String key = snapshotKey(model, saved);
            var item = MtsRoadBackend.resolveModel(key);
            var profile = PROFILES.get(key);
            if (profile == null || !road(item)) return "The model has no qualified road profile";
            CompoundTag data = snapshotData(saved);
            if (data == null) { requireFactory(item, profile); if (finiteFuel) requireFiniteFuel(profile); return ""; }
            requireBounded(data);
            validateParts(item.definition, item.subDefinition, data, new int[] {0}, 0);
            for (var expected : profile.defaults().entrySet()) {
                String name = "part_" + expected.getKey();
                if (!data.contains(name, Tag.TAG_COMPOUND) || !partIdentity(data.getCompound(name)).equals(expected.getValue()))
                    return "Expected native slot " + name + "=" + expected.getValue() + ", found " + partIdentity(data.getCompound(name));
            }
            // The handled payload is deliberately bounded to the tested stock
            // loadout and one real cargo box. Other valid originals remain
            // available for manual custody without autonomous qualification.
            for (String name : data.getAllKeys()) if (name.matches("part_[0-9]+")) {
                int slot = Integer.parseInt(name.substring(5));
                if (!profile.defaults().containsKey(slot)
                        && !(slot == profile.cargoSlot()
                        && partIdentity(data.getCompound(name)).equals(profile.cargoPart()))) return "Untested native slot " + name;
                if (hasInstalledChildren(data.getCompound(name))) return "Untested nested native parts in " + name;
            }
            if (finiteFuel) requireFiniteFuel(profile);
            return "";
        } catch (RuntimeException invalid) { return invalid.getClass().getSimpleName() + ": " + invalid.getMessage(); }
    }

    public static boolean autonomousReady(String model, CompoundTag saved) {
        return loadoutReady(model, saved) && fuelAvailable(saved);
    }

    /** MTS 24 adds these two coefficients before draining its tank. Negative
     * totals add fuel, and zero totals provide free driving. Such originals
     * remain native custody objects but cannot qualify for autonomous work. */
    public static boolean finiteFuelEngine(JSONPart part) {
        if (part == null || part.engine == null || part.engine.type != JSONPart.EngineType.NORMAL
                || part.engine.maxRPM <= 0) return false;
        double total = (double) part.engine.fuelConsumption + part.engine.superchargerFuelConsumption;
        return Double.isFinite(total) && total > 0 && (part.variableModifiers == null
                || part.variableModifiers.stream().noneMatch(modifier -> Set.of(
                        "fuelConsumption", "superchargerFuelConsumption", "maxRPM").contains(modifier.variable)));
    }

    private static void requireFiniteFuel(Profile profile) {
        double factor = ConfigSystem.settings.general.fuelUsageFactor.value;
        if (!Double.isFinite(factor) || factor <= 0)
            throw new IllegalArgumentException("Native finite-fuel use is disabled or invalid");
        int engines = 0;
        for (String identity : profile.defaults().values()) {
            var part = resolvePart(identity);
            if (part.definition.engine == null) continue;
            engines++;
            if (!finiteFuelEngine(part.definition))
                throw new IllegalArgumentException("Native engine does not have strictly positive qualified fuel consumption: " + identity);
        }
        if (engines == 0) throw new IllegalArgumentException("Native road loadout has no finite-fuel engine");
    }

    private static List<AItemPart> profileEngines(Profile profile) {
        return profile.defaults().values().stream().map(MtsVehicleItems::resolvePart)
                .filter(part -> part.definition.engine != null).toList();
    }

    public static boolean fuelAvailable(CompoundTag saved) {
        try {
            String key = snapshotKey(saved.getCompound("NeoForgeData").getString(MtsRoadBackend.MODEL_TAG), saved);
            ItemVehicle item = MtsRoadBackend.resolveModel(key);
            CompoundTag data = snapshotData(saved);
            var engines = profileEngines(PROFILES.get(key));
            if (engines.isEmpty()) return false;
            if (data == null) {
                if (item.definition.motorized.defaultFuelQty <= 0) return false;
                var fluids = ConfigSystem.settings.fuel.fuels.get(engines.getFirst().definition.engine.fuelType);
                return fluids != null && fluids.keySet().stream().anyMatch(fluid -> InterfaceManager.coreInterface.isFluidValid(fluid)
                        && engines.stream().allMatch(engine -> acceptsFuel(engine, fluid)));
            }
            if (!data.contains("fuelTank", Tag.TAG_COMPOUND)) return false;
            var tank = data.getCompound("fuelTank");
            validateFuel(tank, item.definition.motorized.fuelCapacity);
            String fluid = tank.getString("currentFluid");
            if (tank.getDouble("fluidLevel") <= 0 || !InterfaceManager.coreInterface.isFluidValid(fluid)) return false;
            return engines.stream().allMatch(engine -> acceptsFuel(engine, fluid));
        } catch (RuntimeException invalid) { return false; }
    }

    private static boolean acceptsFuel(AItemPart engine, String fluid) {
        var valid = ConfigSystem.settings.fuel.fuels.get(engine.definition.engine.fuelType);
        Double potency = valid == null ? null : valid.get(fluid);
        return potency != null && Double.isFinite(potency) && potency > 0;
    }

    /** True for stored contents, not an empty installed crate or an unused mount. Invalid custody fails closed. */
    public static boolean snapshotCargo(CompoundTag saved) {
        try {
            String key = snapshotKey(saved.getCompound("NeoForgeData").getString(MtsRoadBackend.MODEL_TAG), saved);
            var item = MtsRoadBackend.resolveModel(key);
            CompoundTag data = snapshotData(saved);
            if (data == null) return false;
            requireBounded(data);
            validateParts(item.definition, item.subDefinition, data, new int[] {0}, 0);
            return cargoContents(data);
        } catch (RuntimeException invalid) { return true; }
    }
    public static boolean cargoPresent(CompoundTag saved) { return snapshotCargo(saved); }

    private static boolean cargoContents(CompoundTag data) {
        for (String name : data.getAllKeys()) if (name.matches("part_[0-9]+")) {
            var part = data.getCompound(name);
            for (String container : new String[] {"inventory", "crafter"}) {
                var contents = part.getCompound(container);
                if (contents.contains("Items") && (!contents.contains("Items", Tag.TAG_LIST)
                        || !contents.getList("Items", Tag.TAG_COMPOUND).isEmpty())) return true;
            }
            if (part.getCompound("tank").getDouble("fluidLevel") > 0 || !part.getString("jerrycanFluid").isEmpty()
                    || cargoContents(part)) return true;
        }
        return false;
    }

    /** Installed native inventory slots; empty body mounts provide zero capacity. */
    public static int snapshotCargoSlots(CompoundTag saved) {
        try {
            String key = snapshotKey(saved.getCompound("NeoForgeData").getString(MtsRoadBackend.MODEL_TAG), saved);
            var item = MtsRoadBackend.resolveModel(key);
            CompoundTag data = snapshotData(saved);
            if (data == null) return 0;
            requireBounded(data);
            validateParts(item.definition, item.subDefinition, data, new int[] {0}, 0);
            return cargoSlots(data);
        } catch (RuntimeException invalid) { return 0; }
    }

    private static int cargoSlots(CompoundTag data) {
        int count = 0;
        for (String name : data.getAllKeys()) if (name.matches("part_[0-9]+")) {
            CompoundTag part = data.getCompound(name);
            var item = resolvePart(partIdentity(part));
            if (item.definition.interactable != null
                    && item.definition.interactable.interactionType == JSONPart.InteractableComponentType.CRATE
                    && part.contains("inventory", Tag.TAG_COMPOUND))
                count += (int) (item.definition.interactable.inventoryUnits * 9);
            count += cargoSlots(part);
        }
        return count;
    }

    private static String snapshotKey(String model, CompoundTag saved) {
        if (saved == null) throw new IllegalArgumentException("No native snapshot");
        var meta = saved.getCompound("NeoForgeData");
        String key = meta.getString(MtsRoadBackend.KEY_TAG);
        if (!"mts".equals(meta.getString(MtsRoadBackend.PROVIDER_TAG))
                || !model.equals(meta.getString(MtsRoadBackend.MODEL_TAG))
                || !RoadModelBinding.matchesMts(model, key) || !PROFILES.containsKey(key))
            throw new IllegalArgumentException("Native snapshot identity is not supported");
        if (hasOriginalMarkers(saved)) {
            requireStageShape(saved);
        } else {
            var item = MtsRoadBackend.resolveModel(key);
            if (saved.contains("huntersgates_mts_factory_stage")
                    || !saved.getString("entityid").equals("EntityVehicleF_Physics")
                    || !meta.hasUUID(MtsRoadBackend.NATIVE_ID_TAG)
                    || !meta.getUUID(MtsRoadBackend.NATIVE_ID_TAG).toString().equals(saved.getString("uniqueUUID"))
                    || !item.definition.packID.equals(saved.getString("packID"))
                    || !item.definition.systemName.equals(saved.getString("systemName"))
                    || !item.subDefinition.subName.equals(saved.getString("subName")))
                throw new IllegalArgumentException("The native body snapshot differs from its binding");
        }
        return key;
    }

    private static CompoundTag snapshotData(CompoundTag saved) {
        if (hasOriginalMarkers(saved)) {
            var server = ServerLifecycleHooks.getCurrentServer();
            if (server == null) throw new IllegalArgumentException("Original custody requires the server item registry");
            var original = originalFromStage(server.overworld(), saved);
            if (!MtsRoadBackend.nativeKey(original.item()).equals(saved.getCompound("NeoForgeData").getString(MtsRoadBackend.KEY_TAG)))
                throw new IllegalArgumentException("Original stack identity differs from the snapshot binding");
            return original.data();
        }
        return saved;
    }

    private static boolean hasInstalledChildren(CompoundTag part) {
        return part.getAllKeys().stream().anyMatch(name -> name.matches("part_[0-9]+"));
    }

    private static void requireFactory(ItemVehicle item, Profile profile) {
        if (profile == null || item.definition.parts == null) throw new IllegalArgumentException("Unqualified factory definition");
        int wheels = 0, passengers = 0, controllers = 0;
        for (int slot = 0; slot < item.definition.parts.size(); slot++) {
            var definition = item.definition.parts.get(slot);
            if (definition.conditionalDefaultParts != null && !definition.conditionalDefaultParts.isEmpty())
                throw new IllegalArgumentException("Untested conditional factory loadout");
            String expected = profile.defaults().get(slot);
            if (expected == null && definition.defaultPart != null || expected != null && !defaultIdentity(definition.defaultPart).equals(expected))
                throw new IllegalArgumentException("Native factory loadout differs from the qualified profile");
            if (expected == null) continue;
            var part = resolvePart(expected);
            if (!part.isPartValidForPackDef(definition, item.subDefinition, !definition.bypassSlotMinMax))
                throw new IllegalArgumentException("Native factory part is incompatible with its declared slot");
            if (part.definition.parts != null && part.definition.parts.stream().anyMatch(s -> s.defaultPart != null
                    || s.conditionalDefaultParts != null && !s.conditionalDefaultParts.isEmpty()))
                throw new IllegalArgumentException("Untested nested default parts");
            if (part.definition.ground != null && part.definition.ground.isWheel && !definition.isSpare) wheels++;
            if (part.definition.seat != null) { if (definition.isController) controllers++; else passengers++; }
        }
        if (wheels != profile.wheels() || passengers != profile.passengers() || controllers != 1)
            throw new IllegalArgumentException("Native road drivetrain or seating is incomplete");
    }

    private static boolean road(ItemVehicle item) {
        return item.definition.motorized != null && !item.definition.motorized.isAircraft
                && !item.definition.motorized.isBlimp && !item.definition.motorized.isTrailer;
    }

    private static void validateParts(AJSONPartProvider provider, JSONSubDefinition variant, CompoundTag data, int[] total, int depth) {
        if (depth > 12) throw new IllegalArgumentException("Native part nesting exceeds the supported bound");
        for (String key : data.getAllKeys()) if (key.startsWith("part_")) {
            // APart's actual ComputedVariable is saved beside installed child
            // slots after the native entity has ticked. It is not a part slot.
            if (key.equals("part_active") && provider instanceof JSONPart) {
                if (!data.contains(key, Tag.TAG_ANY_NUMERIC) || data.getDouble(key) != 0 && data.getDouble(key) != 1)
                    throw new IllegalArgumentException("Malformed native part activation state");
                continue;
            }
            if (!key.matches("part_[0-9]+") || !data.contains(key, Tag.TAG_COMPOUND))
                throw new IllegalArgumentException("Malformed native installed part");
            int slot = Integer.parseInt(key.substring(5));
            if (++total[0] > MAX_PARTS || provider.parts == null || slot >= provider.parts.size())
                throw new IllegalArgumentException("Native part is outside its actual slot definition");
            CompoundTag part = data.getCompound(key);
            AItemPart item = resolvePart(partIdentity(part));
            var placement = provider.parts.get(slot);
            if (!item.isPartValidForPackDef(placement, variant, !placement.bypassSlotMinMax))
                throw new IllegalArgumentException("Native saved part is incompatible with its slot");
            if (item.definition.interactable != null
                    && item.definition.interactable.interactionType == JSONPart.InteractableComponentType.CRATE
                    && !part.contains("inventory", Tag.TAG_COMPOUND))
                throw new IllegalArgumentException("Saved native cargo part has no inventory payload");
            if (item.definition.interactable != null
                    && item.definition.interactable.interactionType == JSONPart.InteractableComponentType.CRATE)
                validateInventory(part.getCompound("inventory"), (int) (item.definition.interactable.inventoryUnits * 9));
            validateParts(item.definition, item.subDefinition, part, total, depth + 1);
        }
    }

    private static void validateInventory(CompoundTag inventory, int size) {
        if (!inventory.contains("Items")) return;
        if (!inventory.contains("Items", Tag.TAG_LIST)) throw new IllegalArgumentException("Malformed native cargo inventory");
        ListTag items = inventory.getList("Items", Tag.TAG_COMPOUND);
        if (items.size() != ((ListTag) inventory.get("Items")).size() || items.size() > size)
            throw new IllegalArgumentException("Malformed native cargo stack list");
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) throw new IllegalArgumentException("Native cargo requires the server item registry");
        Set<Integer> occupied = new HashSet<>();
        for (Tag tag : items) {
            var item = (CompoundTag) tag;
            int slot = item.getByte("Slot") & 255;
            if (!item.contains("Slot", Tag.TAG_BYTE) || slot >= size || !occupied.add(slot)
                    || ItemStack.parseOptional(server.registryAccess(), item).isEmpty())
                throw new IllegalArgumentException("Native cargo contains an unavailable or invalid original stack");
        }
    }

    private static String partIdentity(CompoundTag data) {
        if (!data.contains("packID", Tag.TAG_STRING) || !data.contains("systemName", Tag.TAG_STRING)
                || !data.contains("subName", Tag.TAG_STRING)) throw new IllegalArgumentException("Incomplete native part identity");
        return data.getString("packID") + ":" + data.getString("systemName") + ":" + data.getString("subName");
    }

    private static String defaultIdentity(String value) {
        if (value == null) return "";
        String[] tuple = value.split(":", -1);
        if (tuple.length < 2 || tuple.length > 3) throw new IllegalArgumentException("Invalid native factory part identity");
        // Native default strings use the concatenated item registry key;
        // saved parts retain systemName and subName as distinct identities.
        AItemPack<?> item = PackParser.getItem(tuple[0], tuple[1], tuple.length == 3 ? tuple[2] : "");
        if (!(item instanceof AItemPart part)) throw new IllegalArgumentException("The native factory part is unavailable");
        return part.definition.packID + ":" + part.definition.systemName + ":" + part.subDefinition.subName;
    }

    private static AItemPart resolvePart(String identity) {
        String[] tuple = identity.split(":", -1);
        if (tuple.length != 3) throw new IllegalArgumentException("Invalid native part tuple");
        AItemPack<?> item = PackParser.getItem(tuple[0], tuple[1], tuple[2]);
        if (!(item instanceof AItemPart part) || !part.definition.packID.equals(tuple[0])
                || !part.definition.systemName.equals(tuple[1]) || !part.subDefinition.subName.equals(tuple[2]))
            throw new IllegalArgumentException("The original part or its exact native variant is unavailable");
        return part;
    }

    private static void requireOptionalIdentity(CompoundTag data, String name, String expected) {
        if (data.contains(name) && (!data.contains(name, Tag.TAG_STRING) || !expected.equals(data.getString(name))))
            throw new IllegalArgumentException("Original item identity does not match its native item");
    }

    private static void validateFuel(CompoundTag fuel, int capacity) {
        double quantity = fuel.getDouble("fluidLevel");
        if (fuel.contains("fluidLevel") && !fuel.contains("fluidLevel", Tag.TAG_ANY_NUMERIC)
                || fuel.contains("currentFluid") && !fuel.contains("currentFluid", Tag.TAG_STRING)
                || !Double.isFinite(quantity) || quantity < 0 || quantity > capacity
                || quantity > 0 && !InterfaceManager.coreInterface.isFluidValid(fuel.getString("currentFluid")))
            throw new IllegalArgumentException("Original native fuel is invalid");
    }

    static void requireBounded(CompoundTag data) {
        if (data == null) throw new IllegalArgumentException("Missing native data");
        validateTree(data, 0, new int[] {0});
        if (data.toString().length() > MAX_PAYLOAD) throw new IllegalArgumentException("Native payload exceeds bounded storage");
    }

    private static void validateTree(Tag tag, int depth, int[] count) {
        if (depth > 24 || ++count[0] > 16_384) throw new IllegalArgumentException("Native data nesting exceeds bounded storage");
        if (tag instanceof NumericTag number && !Double.isFinite(number.getAsDouble()))
            throw new IllegalArgumentException("Non-finite native data");
        if (tag instanceof CompoundTag compound) for (String name : compound.getAllKeys()) {
            if (name.length() > 256) throw new IllegalArgumentException("Invalid native data key");
            if (name.equals("uniqueUUID")) UUID.fromString(compound.getString(name));
            validateTree(compound.get(name), depth + 1, count);
        } else if (tag instanceof ListTag list) for (Tag value : list) validateTree(value, depth + 1, count);
    }

    /** Diagnostic for the whole reviewed fleet; production checks its selected model. */
    public static synchronized boolean exactRuntime() {
        return RoadVehicleCatalog.NATIVE.stream().allMatch(entry -> exactRuntime(entry.model()));
    }

    /** The actual native parser source of each vehicle and its factory/cargo
     * parts is pinned independently. An unavailable unrelated pack does not
     * disable a model whose complete native sources are present. */
    public static synchronized boolean exactRuntime(String model) {
        var entry = RoadVehicleCatalog.nativeEntry(model);
        if (entry == null) return false;
        try {
            var engine = ModList.get().getModContainerById("mts").orElse(null);
            if (engine == null) return false;
            if (verifiedEngine == null) verifiedEngine = engine.getModInfo().getVersion().toString().equals("24.0.0")
                    && matchesFile(engine.getModInfo().getOwningFile().getFile().getFilePath(), 6_131_756, RoadVehicleCatalog.ENGINE_SHA);
            if (!verifiedEngine) return false;
            for (var pin : entry.sourcePacks()) {
                var source = MtsPackParserAccess.hg$packJars().get(pin.packId());
                if (source == null) return false; // Do not cache before native parsing finishes.
                Path path = source.toPath();
                var previous = VERIFIED_PACKS.get(pin.packId());
                if (previous == null || !previous.source().equals(path)) {
                    previous = new VerifiedPack(path, matchesFile(path, pin.size(), pin.sha256()));
                    VERIFIED_PACKS.put(pin.packId(), previous);
                }
                if (!previous.matches()) return false;
            }
            return true;
        } catch (Exception | LinkageError unavailable) { return false; }
    }

    private static boolean matchesFile(Path file, long size, String expected) throws Exception {
        if (!Files.isRegularFile(file) || Files.size(file) != size) return false;
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (var stream = Files.newInputStream(file)) {
            byte[] buffer = new byte[65_536];
            for (int read; (read = stream.read(buffer)) != -1;) digest.update(buffer, 0, read);
        }
        return expected.equals(HexFormat.of().formatHex(digest.digest()));
    }

    private static Map<String, Profile> profiles() {
        Map<String, Profile> result = new LinkedHashMap<>();
        Map<Integer, String> sedan = new LinkedHashMap<>();
        sedan.put(0, "blue_seoul_vehicles:hyundai_kappa_engine:");
        putSlots(sedan, 1, 4, "blue_seoul_vehicles:14_inch_wheel:");
        putSlots(sedan, 5, 8, "blue_seoul_vehicles:default_seat:");
        putSlots(sedan, 9, 10, "blue_seoul_vehicles:license_plate_euro:");
        result.put(RoadVehicleCatalog.SEDAN.nativeKey(), new Profile(Map.copyOf(sedan), 4, 3, -1, ""));
        Map<Integer, String> bus = new LinkedHashMap<>();
        bus.put(0, "blue_seoul_vehicles:hyundai_f_engine:");
        putSlots(bus, 1, 6, "blue_seoul_vehicles:17_5_inch_wheel:");
        bus.put(7, "blue_seoul_vehicles:default_seat:");
        putSlots(bus, 8, 26, "blue_seoul_vehicles:passenger_seat:");
        putSlots(bus, 27, 28, "blue_seoul_vehicles:license_plate_us_private:");
        result.put(RoadVehicleCatalog.BUS.nativeKey(), new Profile(Map.copyOf(bus), 6, 19, -1, ""));
        Map<Integer, String> van = new LinkedHashMap<>();
        putSlots(van, 0, 3, "iv_tpp:wheel_classic_4d14:_0_steel");
        putSlots(van, 4, 5, "iv_tpp:trin_seat_1:_gray");
        van.put(7, "iv_tpp:engine_i4_gasoline_normal_aut:");
        putSlots(van, 8, 9, "iv_tpp:plate_gramados:");
        result.put(RoadVehicleCatalog.VAN.nativeKey(), new Profile(Map.copyOf(van), 4, 1, 19, "iv_tpp:trin_crate1:"));
        return Map.copyOf(result);
    }

    private static void putSlots(Map<Integer, String> slots, int start, int end, String part) {
        for (int i = start; i <= end; i++) slots.put(i, part);
    }
}
