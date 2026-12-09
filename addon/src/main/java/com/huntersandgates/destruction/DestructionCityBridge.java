package com.huntersandgates.destruction;

import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernGenerationQuarantine;
import com.huntersandgates.city.infrastructure.ModernWorldSavedData;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.monster.MonsterGuardEntity;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.monster.MonsterSocietyState;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.ModList;

/** Read-through boundary to the existing city and incident owners. No missing record is clearance. */
public final class DestructionCityBridge {
    /** A native Hunter uses the monster category even while acting as an
     * idle Society citizen. Exempt only its already-published exact identity;
     * unknown actors, combat, escape provenance and cell collision still hold. */
    public static boolean idleKnownHunter(Entity entity){
        if(!(entity instanceof net.solocraft.entity.HunterEntity hunter)||!ModList.get().isLoaded("hunter_society")
                ||!(hunter.level() instanceof ServerLevel level)||!hunter.isAlive()||hunter.isRemoved()
                ||level.getEntity(hunter.getUUID())!=hunter||hunter.getTarget()!=null
                ||hunter.getPersistentData().hasUUID("hs_gate_break_id"))return false;
        return NativeHunterAccess.idle(hunter,level);
    }
    private static final class NativeHunterAccess {
        static boolean idle(net.solocraft.entity.HunterEntity hunter,ServerLevel level){
            var owner=com.huntersandgates.society.SocietyServices.publishedNativeOwner(level.getServer()).orElse(null);
            var profile=owner==null?null:com.nexshey.huntersociety.presence.HunterPresenceManager.profileFor(owner,hunter);
            return profile!=null&&hunter.getUUID().equals(profile.presenceEntityId)
                    &&profile.status==com.nexshey.huntersociety.data.HunterLifeStatus.ACTIVE&&profile.isOperationallyIdle();
        }
    }
    public enum PropertyKind { UNAVAILABLE, OUTSIDE, PUBLIC, PRIVATE }
    public enum LegacyOwnership { ABSENT, OWNED, UNKNOWN }
    public record PropertyInfo(PropertyKind kind, String facilityId, int country, int city,
                               UUID ownerId, boolean rented, boolean ready, long version) {
        public boolean publicRepairEligible() { return kind == PropertyKind.PUBLIC && !rented && ready; }
    }
    private static final PropertyInfo UNAVAILABLE = new PropertyInfo(PropertyKind.UNAVAILABLE,"",-1,-1,null,false,false,-1);
    private static final PropertyInfo OUTSIDE = new PropertyInfo(PropertyKind.OUTSIDE,"",-1,-1,null,false,false,-1);
    private static final int LEGACY_INSPECTION_BUDGET = 2048;
    private static volatile boolean discovered;
    private static CityAccess cityAccess;
    private record CityRecords(Object state,long changes,boolean present) {}
    private record Checkpoints(long tick,ModernWorldSavedData modern,InfrastructureSavedData infrastructure,boolean absent) {}
    private static final Map<MinecraftServer,CityRecords> RECORDS = new WeakHashMap<>();
    private static final Map<ServerLevel,Checkpoints> CHECKPOINTS = new WeakHashMap<>();
    private static final SavedData.Factory<ModernWorldSavedData> MODERN =
            new SavedData.Factory<>(ModernWorldSavedData::unreadableFile,ModernWorldSavedData::load,null);
    private static final SavedData.Factory<InfrastructureSavedData> INFRASTRUCTURE =
            new SavedData.Factory<>(InfrastructureSavedData::unreadableFile,InfrastructureSavedData::load,null);
    private DestructionCityBridge() {}

    /** False includes an absent or incompatible optional city lane. */
    public static boolean available() { return societyLoaded() && access() != null; }
    private static boolean societyLoaded() { return ModList.get().isLoaded("hunter_society"); }

    /** A generated-city footprint alone does not establish public ownership. */
    public static PropertyInfo propertyAt(ServerLevel level, BlockPos pos) {
        if (!loaded(level,pos)) return UNAVAILABLE;
        try {
            if (!societyLoaded()) return noInfrastructure(level) ? OUTSIDE : UNAVAILABLE;
            var api = access(); if (api == null) return UNAVAILABLE;
            Object state = api.state.invoke(null,level.getServer());
            Object plan = optional(api.plan.invoke(null,level));
            if (state == null) return UNAVAILABLE;
            if (plan == null) return unusedCityLane(level,api,state) ? OUTSIDE : UNAVAILABLE;
            Object facility = optional(call(plan,"at",new Class<?>[]{int.class,int.class,int.class},pos.getX(),pos.getY(),pos.getZ()));
            if (facility == null) return OUTSIDE;
            String id = string(call(facility,"id"));
            Object property = api.property.invoke(state,id);
            if (property == null) return UNAVAILABLE;
            Object owner = call(property,"owner");
            Object kindValue = call(owner,"kind");
            if (!(kindValue instanceof Enum<?> kind) || !(call(owner,"id") instanceof UUID ownerId)) return UNAVAILABLE;
            boolean rented = call(property,"renter") != null;
            PropertyKind ownership = switch (kind.name()) {
                case "PUBLIC" -> rented ? PropertyKind.PRIVATE : PropertyKind.PUBLIC;
                case "CIVILIAN", "PLAYER" -> PropertyKind.PRIVATE;
                default -> PropertyKind.UNAVAILABLE;
            };
            if (ownership == PropertyKind.UNAVAILABLE) return UNAVAILABLE;
            int country = number(call(property,"country")).intValue(), city = number(call(property,"city")).intValue();
            long version = number(call(property,"version")).longValue();
            if (country < 0 || city < 0 || version < 0 || !id.equals(call(property,"id"))) return UNAVAILABLE;
            boolean ready = Boolean.TRUE.equals(api.ready.invoke(null,level,id));
            return new PropertyInfo(ownership,id,country,city,ownerId,rented,ready,version);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError incompatible) { return UNAVAILABLE; }
    }

    /** Direct attack writes must not acquire a position already promised to the old explosion repair queue. */
    public static LegacyOwnership legacyRepairOwnership(ServerLevel level, BlockPos pos) {
        if (!loaded(level,pos)) return LegacyOwnership.UNKNOWN;
        try {
            if (!societyLoaded()) return noInfrastructure(level) ? LegacyOwnership.ABSENT : LegacyOwnership.UNKNOWN;
            var api = access(); if (api == null) return LegacyOwnership.UNKNOWN;
            Object state = api.state.invoke(null,level.getServer());
            if (state == null) return LegacyOwnership.UNKNOWN;
            if (optional(api.plan.invoke(null,level)) == null)
                return unusedCityLane(level,api,state) ? LegacyOwnership.ABSENT : LegacyOwnership.UNKNOWN;
            Object result = api.repairs.invoke(state);
            if (!(result instanceof Collection<?> jobs) || jobs.size() > 256) return LegacyOwnership.UNKNOWN;
            int inspected = 0;
            for (Object job : jobs) {
                Object entries = call(job,"blocks");
                if (!(entries instanceof List<?> blocks) || blocks.size() > 128) return LegacyOwnership.UNKNOWN;
                int cursor = number(call(job,"cursor")).intValue();
                if (cursor < 0 || cursor > blocks.size()) return LegacyOwnership.UNKNOWN;
                for (int i = cursor; i < blocks.size(); i++) {
                    if (++inspected > LEGACY_INSPECTION_BUDGET) return LegacyOwnership.UNKNOWN;
                    Object point = call(blocks.get(i),"position");
                    if (number(call(point,"x")).intValue() == pos.getX()
                            && number(call(point,"y")).intValue() == pos.getY()
                            && number(call(point,"z")).intValue() == pos.getZ()) return LegacyOwnership.OWNED;
                }
            }
            return LegacyOwnership.ABSENT;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError incompatible) { return LegacyOwnership.UNKNOWN; }
    }

    /** Player sponsorship retains the city's actual owner/keycard rules, including for operators. */
    public static boolean mayAlter(ServerPlayer player,BlockPos pos) {
        if (player == null || !loaded(player.serverLevel(),pos)) return false;
        try {
            if (propertyAt(player.serverLevel(),pos).kind() == PropertyKind.UNAVAILABLE) return false;
            if (!societyLoaded()) return true;
            var api = access();
            return api != null && Boolean.TRUE.equals(api.mayUse.invoke(null,player,pos,true));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError incompatible) { return false; }
    }

    /** Preserve the existing training-room containment for direct impacts as well as explosions. */
    public static boolean trainingProtected(ServerLevel level,BlockPos pos) {
        if (!loaded(level,pos)) return true;
        if (!societyLoaded()) return false;
        var api = access(); if (api == null) return true;
        try { return !Boolean.FALSE.equals(api.trainingBlocks.invoke(null,level,pos)); }
        catch (ReflectiveOperationException | RuntimeException | LinkageError incompatible) { return true; }
    }

    private static boolean unusedCityLane(ServerLevel level,CityAccess api,Object state) throws ReflectiveOperationException {
        // A missing plan is not wilderness when the native owner still holds a city or repair queue.
        Object fingerprint = api.fingerprint.invoke(state);
        if (!(fingerprint instanceof String identity) || !identity.isEmpty()) return false;
        long changes = number(api.changes.invoke(state)).longValue();
        var cached = RECORDS.get(level.getServer());
        if (cached == null || cached.state() != state || cached.changes() != changes) {
            Object properties = api.properties.invoke(state), repairs = api.repairs.invoke(state);
            if (!(properties instanceof Collection<?> owned) || !(repairs instanceof Collection<?> jobs)) return false;
            cached = new CityRecords(state,changes,!owned.isEmpty() || !jobs.isEmpty());
            RECORDS.put(level.getServer(),cached);
        }
        return !cached.present() && noInfrastructure(level);
    }

    /** Read existing activation records without creating a replacement checkpoint or loading chunks. */
    private static boolean noInfrastructure(ServerLevel level) {
        if (ModernWorldServer.enabled(level) || InfrastructureServer.checkpointFor(level).isPresent()) return false;
        var storage = level.getDataStorage();
        var modern = storage.get(MODERN,ModernWorldSavedData.NAME);
        var infrastructure = storage.get(INFRASTRUCTURE,InfrastructureSavedData.NAME);
        if (modern != null && (!modern.healthy() || modern.enabled()) || infrastructure != null) return false;
        long tick = level.getServer().overworld().getGameTime();
        var cached = CHECKPOINTS.get(level);
        if (cached != null && cached.tick() == tick && cached.modern() == modern && cached.infrastructure() == infrastructure)
            return cached.absent();
        var directory = level.getServer().getWorldPath(LevelResource.ROOT).resolve("data");
        boolean absent = Files.notExists(directory.resolve(ModernGenerationQuarantine.FAILURE_MARKER));
        for (String name : List.of(InfrastructureSavedData.NAME,ModernGenerationQuarantine.NAME))
            absent &= Files.notExists(directory.resolve(name+".dat")) && Files.notExists(directory.resolve(name+".dat_old"));
        if (modern == null) absent &= Files.notExists(directory.resolve(ModernWorldSavedData.NAME+".dat"))
                && Files.notExists(directory.resolve(ModernWorldSavedData.NAME+".dat_old"));
        CHECKPOINTS.put(level,new Checkpoints(tick,modern,infrastructure,absent));
        return absent;
    }

    /**
     * Contract for a combined city's CityReconstruction.observe adapter: filter the observation copy,
     * not ExplosionEvent's actual affected-block list. The supplied predicate is the saved journal owner.
     * This method alone does not install an interception into an absent optional city implementation.
     */
    public static List<BlockPos> legacyObservationCandidates(ServerLevel level, List<BlockPos> threatened,
                                                             Predicate<BlockPos> journalOwns) {
        return legacyObservationCandidates(level,threatened,journalOwns,512);
    }

    /** Explicit bounded observation capacity for the original city repair owner.
     * The historical three-argument caller retains its 512-position contract.
     * Journal claims and the actual native explosion list remain untouched. */
    public static List<BlockPos> legacyObservationCandidates(ServerLevel level,List<BlockPos> threatened,
                                                             Predicate<BlockPos> journalOwns,int limit){
        if(limit<0||limit>65_536)throw new IllegalArgumentException("Invalid bounded repair observation capacity");
        if (threatened == null || journalOwns == null) return List.of();
        return threatened.stream().limit(limit).filter(pos -> loaded(level,pos))
                .filter(pos -> !journalOwns.test(pos)).map(BlockPos::immutable).toList();
    }

    /** The native source tag is retained even before its ledger callback; its clearance then stays UNKNOWN. */
    public static Optional<UUID> incidentFor(ServerLevel level, Entity actor, BlockPos impact) {
        if (!loaded(level,impact)) return Optional.empty();
        if (actor != null && actor.level() == level && actor.getPersistentData().hasUUID("hs_gate_break_id"))
            return Optional.of(actor.getPersistentData().getUUID("hs_gate_break_id"));
        var saved = MonsterSocietyServer.existingData(level.getServer());
        if (saved == null) return Optional.empty();
        var state = saved.state(); var ledger = state.disasters();
        if (actor instanceof MonsterGuardEntity guard && actor.level() == level && guard.lease() != null) {
            var origin = ledger.incidentFor(guard.lease().home());
            if (origin.isPresent()) return Optional.of(origin.get().id());
        }
        var region = ledger.incidentFor(MonsterSocietyState.Region.atBlock(impact.getX(),impact.getZ()));
        if (region.isPresent() && DestructionGateRules.clearance(state,region.get().id()) != DestructionGateRules.Clearance.CLEARED)
            return Optional.of(region.get().id());
        return ledger.incidents().stream()
                .filter(i -> DestructionGateRules.clearance(state,i.id()) != DestructionGateRules.Clearance.CLEARED)
                .filter(i -> distanceSquared(impact,i.anchor().x(),i.anchor().z()) <= 128L * 128L)
                .min(Comparator.comparingLong((com.huntersandgates.monster.MonsterDisasters.Incident i) ->
                        distanceSquared(impact,i.anchor().x(),i.anchor().z())).thenComparing(i -> i.id().toString()))
                .map(com.huntersandgates.monster.MonsterDisasters.Incident::id);
    }

    public static DestructionGateRules.Clearance clearance(MinecraftServer server, UUID incident) {
        if (server == null || !server.isSameThread() || incident == null) return DestructionGateRules.Clearance.UNKNOWN;
        var saved = MonsterSocietyServer.existingData(server);
        return DestructionGateRules.clearance(saved == null ? null : saved.state(),incident);
    }

    static boolean loaded(ServerLevel level, BlockPos pos) {
        return level != null && pos != null && level.getServer().isSameThread()
                && level.dimension().equals(Level.OVERWORLD) && level.getWorldBorder().isWithinBounds(pos)
                && pos.getY() >= level.getMinBuildHeight() && pos.getY() < level.getMaxBuildHeight()
                && level.getChunkSource().getChunkNow(Math.floorDiv(pos.getX(),16),Math.floorDiv(pos.getZ(),16)) != null;
    }
    private static long distanceSquared(BlockPos pos, int x, int z) {
        long dx = (long)pos.getX() - x, dz = (long)pos.getZ() - z; return dx * dx + dz * dz;
    }
    static Object optional(Object value) {
        if (!(value instanceof Optional<?> optional)) throw new IllegalArgumentException("Incompatible optional city result");
        return optional.orElse(null);
    }
    static Object call(Object target, String method) throws ReflectiveOperationException { return call(target,method,new Class<?>[0]); }
    static Object call(Object target, String method, Class<?>[] parameters, Object... values) throws ReflectiveOperationException {
        if (target == null) throw new IllegalArgumentException("Missing city record");
        return target.getClass().getMethod(method,parameters).invoke(target,values);
    }
    static Number number(Object value) {
        if (!(value instanceof Number number)) throw new IllegalArgumentException("Incompatible city number"); return number;
    }
    static String string(Object value) {
        if (!(value instanceof String text) || text.isBlank() || text.length() > 128) throw new IllegalArgumentException("Incompatible city identity");
        return text;
    }

    /** Only verified Phase 4 contract members are reflected; absent/incompatible lanes remain unavailable. */
    static final class CityAccess {
        final Method state, plan, facility, ready, property, properties, businesses, business, repairs,
                publicBalance, changed, changes, fingerprint, dirty, mayUse, trainingBlocks;
        final Field publicFunds, businessCash;
        final long maxMoney;
        CityAccess() throws ReflectiveOperationException {
            ClassLoader loader = DestructionCityBridge.class.getClassLoader();
            Class<?> service = Class.forName("com.huntersandgates.citylife.CityLifeService",false,loader);
            Class<?> infrastructure = Class.forName("com.huntersandgates.city.infrastructure.InfrastructureServer",false,loader);
            state = service.getMethod("state",MinecraftServer.class);
            mayUse = service.getMethod("mayUse",ServerPlayer.class,BlockPos.class,boolean.class);
            trainingBlocks = Class.forName("com.huntersandgates.citylife.TrainingService",false,loader)
                    .getMethod("blocksAt",ServerLevel.class,BlockPos.class);
            Class<?> stateType = state.getReturnType();
            plan = infrastructure.getMethod("planFor",ServerLevel.class);
            facility = infrastructure.getMethod("facility",ServerLevel.class,String.class);
            ready = infrastructure.getMethod("isReady",ServerLevel.class,String.class);
            property = stateType.getMethod("property",String.class);
            properties = stateType.getMethod("properties");
            business = stateType.getMethod("business",String.class);
            businesses = stateType.getMethod("businesses");
            repairs = stateType.getMethod("repairs");
            publicBalance = stateType.getMethod("publicBalance",int.class);
            changed = stateType.getMethod("changed");
            changes = stateType.getMethod("changes");
            fingerprint = stateType.getMethod("infrastructureFingerprint");
            dirty = Class.forName("com.huntersandgates.society.SocietyServices",false,loader).getMethod("changed",MinecraftServer.class);
            publicFunds = stateType.getDeclaredField("publicFunds");
            businessCash = business.getReturnType().getDeclaredField("cash");
            if (!Map.class.isAssignableFrom(publicFunds.getType()) || businessCash.getType() != long.class
                    || !publicFunds.trySetAccessible() || !businessCash.trySetAccessible())
                throw new IllegalAccessException("City funding contract is unavailable");
            maxMoney = stateType.getField("MAX_MONEY").getLong(null);
            if (maxMoney < 1 || maxMoney > 9_007_199_254_740_991L) throw new IllegalArgumentException("Invalid city money bound");
        }
    }
    static CityAccess access() {
        if (!societyLoaded()) return null;
        if (!discovered) synchronized (DestructionCityBridge.class) {
            if (!discovered) {
                try { cityAccess = new CityAccess(); }
                catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) { cityAccess = null; }
                discovered = true;
            }
        }
        return cityAccess;
    }
}
