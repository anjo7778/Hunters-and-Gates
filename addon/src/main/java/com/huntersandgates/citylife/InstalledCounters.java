package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.ImportedPremises.Site;
import com.huntersandgates.citylife.LoadedPremisesSurvey.Column;
import com.huntersandgates.citylife.LoadedPremisesSurvey.Counter;
import com.huntersandgates.country.CountryServer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.BiPredicate;
import com.huntersandgates.destruction.DestructionLedger;
import com.huntersandgates.destruction.DestructionSavedData;
import com.huntersandgates.destruction.DestructionService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Read-only adapter for a single installed Overworld generation. The installer
 * supplies independently trusted pins for every district. Rebuild on replacement.
 * A match identifies a counter for the existing service owner. It grants no rights.
 */
public final class InstalledCounters {
    /** Supplied by the installation owner, never inferred from the staged district. */
    public record Pin(String indexSha256, String premisesSha256, Map<String,String> siteDigests) {
        public Pin {
            if (siteDigests == null || siteDigests.isEmpty() || siteDigests.size() > 256)
                throw new IllegalArgumentException("Missing or oversized site review");
            siteDigests = Map.copyOf(siteDigests);
        }
        void verify(PremisesProof proof) {
            proof.verify(premisesSha256);
            proof.verifySites(siteDigests);
        }
    }
    public record District(String json, Map<Position, Column> columns, Map<Site, ImportedRoom> rooms,
                           Map<Site, Counter> counters, Predicate<Site> usableNow) {
        public District {
            columns = Map.copyOf(columns);
            rooms = Map.copyOf(rooms);
            counters = Map.copyOf(counters);
            Objects.requireNonNull(usableNow);
        }
    }
    private record CounterRef(String id, ImportedPremises index, LoadedPremisesSurvey survey) {}

    private final ServerLevel level;
    private final String infrastructure;
    private final boolean uniqueCityMappings;
    boolean uniqueCityMappings() { return uniqueCityMappings; }
    private final Map<Position, CounterRef> desks;
    record VerifiedDistrict(ImportedPremises index, LoadedPremisesSurvey survey) {}
    private final java.util.List<VerifiedDistrict> verified;
    ServerLevel world() { return level; }
    java.util.List<VerifiedDistrict> verifiedDistricts() { return verified; }


    private record Tile(int x, int z) {
        static Tile of(Position p) { return new Tile(p.x() >> 4,p.z() >> 4); }
    }
    private record Residence(ImportedRoom room, ImportedPremises index, LoadedPremisesSurvey survey) {}
    private final Map<String, Residence> roomsById;

    /**
     * Extra veto for a hotel quote and again immediately before committing a rental.
     * No authority to rent, transfer contents or waive any other check. Unavailable
     * evidence, an open door or a body intersecting either volume blocks turnover.
     */
    public boolean roomClear(String id, CityLifeState state) {
        return unoccupied(id, state, false);
    }

    boolean vacatedDoor(ServerLevel owner, String id, CityLifeState state, BlockPos lower) {
        CountryServer.requireThread(level.getServer());
        if (owner != level || id == null || lower == null) return false;
        var ref = roomsById.get(id);
        if (ref == null) return false;
        var d = ref.room().door();
        if (!lower.equals(new BlockPos(d.x(), d.y(), d.z()))) return false;
        for (int dx=-1; dx<=1; dx++) for (int dz=-1; dz<=1; dz++) {
            if (level.getChunkSource().getChunkNow((d.x()+dx)>>4, (d.z()+dz)>>4) == null) return false;
        }
        return unoccupied(id, state, true) && !level.hasNeighborSignal(lower)
                && !level.hasNeighborSignal(lower.above());
    }

    private boolean unoccupied(String id, CityLifeState state, boolean open) {
        CountryServer.requireThread(level.getServer());
        var ref = id == null ? null : roomsById.get(id);
        if (ref == null || state == null || !infrastructure.equals(state.infrastructureFingerprint())
                || !ref.index().ready(state, id, ref.survey())) return false;
        var room = ref.room();
        var d = room.door();
        var lo = room.min();
        var hi = room.max();
        var door = new BlockPos(d.x(), d.y(), d.z());
        if (!level.hasChunkAt(door)) return false;
        for (var block : java.util.List.of(door, door.above())) {
            var part = level.getBlockState(block);
            if (!(part.getBlock() instanceof net.minecraft.world.level.block.DoorBlock)
                    || part.getValue(net.minecraft.world.level.block.DoorBlock.OPEN) != open) return false;
        }
        var inside = new net.minecraft.world.phys.AABB(lo.x(), lo.y(), lo.z(), hi.x()+1, hi.y()+1, hi.z()+1);
        var entry = new net.minecraft.world.phys.AABB(d.x(), d.y(), d.z(), d.x()+1, d.y()+2, d.z()+1);
        for (var box : java.util.List.of(inside, entry)) {
            if (!level.getWorldBorder().isWithinBounds(box)) return false;
            for (var p : level.players()) if (box.intersects(p.getBoundingBox())) return false;
            if (!level.getEntities((net.minecraft.world.entity.Entity) null, box, e -> !e.isRemoved()
                    // Static wall art outside the door swing does not occupy a guest bed.
                    && (box == entry || !(e instanceof net.minecraft.world.entity.decoration.Painting))).isEmpty()) return false;
        }
        return true;
    }

    private final Map<Tile, java.util.List<Residence>> residences;

    /**
     * Look up a physical threshold, clicked block, or proposed occupancy cell.
     * The caller owns enforcement, checking both door halves, the swept body
     * and safe egress. OUTSIDE says nothing about other land protections.
     */
    public ImportedPremises.Boundary boundary(ServerPlayer player, BlockPos target, CityLifeState state, long cycle) {
        CountryServer.requireThread(level.getServer());
        var deny=ImportedPremises.Boundary.DENY;
        if (player==null || target==null || player.serverLevel()!=level || player.isRemoved() || !player.isAlive()
                || level.getServer().getPlayerList().getPlayer(player.getUUID())!=player || cycle<0
                || Math.abs((long) target.getX())>2_000_000 || Math.abs((long) target.getZ())>2_000_000
                || target.getY() < -64 || target.getY()>4095 || level.isOutsideBuildHeight(target)
                || !level.getWorldBorder().isWithinBounds(target)) return deny;
        var pos=new Position(target.getX(),target.getY(),target.getZ());
        Residence owner=null;
        for (var candidate:residences.getOrDefault(Tile.of(pos),java.util.List.of())) {
            if (!candidate.room().protects(pos)) continue;
            if (owner!=null) return deny;
            owner=candidate;
        }
        if (owner==null) return ImportedPremises.Boundary.OUTSIDE;
        if (state==null || !infrastructure.equals(state.infrastructureFingerprint()) || !level.hasChunkAt(target)
                || player.isSpectator() || player.isPassenger()) return deny;
        var result=owner.index().boundary(state,owner.survey(),pos,player.getUUID(),cycle);
        return result==ImportedPremises.Boundary.ALLOW ? result : deny;
    }

    /**
     * A live click can be vetoed only within an indexed private volume.
     * A former guest already inside can operate that room's door to leave.
     * The caller still applies all other game rules and handles movement separately.
     */
    public boolean refuseUse(ServerPlayer player, BlockPos target, CityLifeState state, long cycle) {
        CountryServer.requireThread(level.getServer());
        if (target==null || Math.abs((long)target.getX())>2_000_000 || Math.abs((long)target.getZ())>2_000_000
                || target.getY() < -64 || target.getY()>4095) return false;
        var pos=new Position(target.getX(),target.getY(),target.getZ());
        Residence match=null;
        for (var candidate:residences.getOrDefault(Tile.of(pos), java.util.List.of())) {
            if (!candidate.room().protects(pos)) continue;
            if (match!=null) return true;
            match=candidate;
        }
        if (match==null) return false;
        if (player==null || player.serverLevel()!=level || player.isRemoved() || !player.isAlive()
                || level.getServer().getPlayerList().getPlayer(player.getUUID())!=player
                || player.isPassenger() || player.isSpectator() || !level.hasChunkAt(target)) return true;
        if (boundary(player,target,state,cycle)==ImportedPremises.Boundary.ALLOW) return false;
        var room=match.room();
        var door=room.door();
        if (pos.x()!=door.x() || pos.z()!=door.z() || pos.y()<door.y() || pos.y()>door.y()+1) return true;
        var b=level.getBlockState(target);
        if (!(b.getBlock() instanceof net.minecraft.world.level.block.DoorBlock) ||
                !b.is(net.minecraft.tags.BlockTags.WOODEN_DOORS)) return true;
        var a=room.min();
        var z=room.max();
        return !(player.getBlockX()>=a.x() && player.getBlockX()<=z.x()
                && player.getBlockZ()>=a.z() && player.getBlockZ()<=z.z()
                && player.getBlockY()>=a.y() && player.getBlockY()<=z.y());
    }

    private final RetailRepairReview retail;
    private final Map<String,LoadedPremisesSurvey> retailSites;

    /** Trusted installation only. Rebuild from independent records at each world start.
     * The predicate must verify the exact site, damaged coordinate and original block
     * from the reviewed building or its authorized renovation. Never infer it from debris. */
    public static InstalledCounters installWithRepairs(ServerLevel level, String infrastructure,
            Map<String, Pin> pins, Map<String, District> staged,
            BiPredicate<String,DestructionLedger.Entry> approved) {
        var installation = new InstalledCounters(level,infrastructure,pins,staged,Objects.requireNonNull(approved));
        DestructionService.bindRetailRepairs(level,installation);
        return installation;
    }

    public boolean installedIn(ServerLevel owner) { return owner == level; }

    /** An installed but stale generation must refuse travel, never remove the guard. */
    public boolean currentForTravel(ServerLevel owner) {
        if (owner != level || !uniqueCityMappings || !level.getServer().isSameThread()
                || level != level.getServer().overworld()) return false;
        var state = CityLifeService.state(level.getServer());
        return state != null && infrastructure.equals(state.infrastructureFingerprint());
    }

    /** Called only as an additional check inside the destruction owner's repair operation. */
    public boolean permitsRepair(ServerLevel world, DestructionSavedData saved, DestructionLedger.Entry entry) {
        return retail.allows(entry,(id,damage) -> {
            if (level != world || level != level.getServer().overworld()) return false;
            var state = CityLifeService.state(level.getServer());
            var survey = retailSites.get(id);
            return state != null && infrastructure.equals(state.infrastructureFingerprint())
                    && survey != null && saved.ledger().entry(damage.id()).filter(damage::equals).isPresent()
                    && survey.approvedRetailRepair(id,saved,damage.id());
        });
    }

    /** Pins and input rows are keyed by the exact stable city/district ID. */
    public InstalledCounters(ServerLevel level, String infrastructure, Map<String, Pin> pins,
                             Map<String, District> staged) {
        this(level,infrastructure,pins,staged,(id,entry) -> false);
    }

    private InstalledCounters(ServerLevel level, String infrastructure, Map<String, Pin> pins,
                              Map<String, District> staged, BiPredicate<String,DestructionLedger.Entry> approved) {
        CountryServer.requireThread(level.getServer());
        this.level = level;
        this.infrastructure = Objects.requireNonNull(infrastructure);
        pins = Map.copyOf(pins);
        staged = Map.copyOf(staged);
        if (pins.isEmpty() || !pins.keySet().equals(staged.keySet()))
            throw new IllegalArgumentException("Incomplete installation");
        var hotelRooms = new HashMap<String, Residence>();
        var units=new HashMap<Tile, java.util.List<Residence>>();
        var all = new ArrayList<PremisesProof>();
        var districts = new ArrayList<VerifiedDistrict>();
        var found = new HashMap<Position, CounterRef>();
        for (var row : staged.entrySet()) {
            var key = row.getKey();
            var district = row.getValue();
            var pin = pins.get(key);
            var index = ImportedPremises.reopen(district.json(), pin.indexSha256());
            if (!key.equals(index.districtId()) || !infrastructure.equals(index.infrastructure()))
                throw new IllegalArgumentException("Incorrect district or infrastructure");
            var ids = new HashMap<Site,String>();
            index.sites().forEach((id,site) -> ids.put(site,id));
            var survey = new LoadedPremisesSurvey(level, district.json(), pin.indexSha256(), pin.premisesSha256(),
                    district.columns(), district.rooms(), district.counters(), district.usableNow(),
                    (site,entry) -> ids.containsKey(site) && approved.test(ids.get(site),entry));
            // The survey constructs its preview from the pinned index. Check each independent
            // review before exposing any site to a terminal, residence or commissioning caller.
            pin.verify(survey.proof());
            for (var earlier : all) survey.proof().requireSeparate(earlier);
            all.add(survey.proof());
            districts.add(new VerifiedDistrict(index,survey));
            index.sites().forEach((id, site) -> {
                var room=district.rooms().get(site);
                if (room!=null) {
                    var entry=new Residence(room,index,survey);
                    if (site.kind() == com.huntersandgates.city.infrastructure.FacilityKind.HOTEL
                            && hotelRooms.putIfAbsent(id, entry) != null)
                        throw new IllegalArgumentException("Ambiguous hotel");
                    var tiles=new java.util.HashSet<Tile>();
                    var lo=Tile.of(room.min());
                    var hi=Tile.of(room.max());
                    for(int x=lo.x();x<=hi.x();x++) for(int z=lo.z();z<=hi.z();z++) tiles.add(new Tile(x,z));
                    tiles.add(Tile.of(room.door()));
                    for(var tile:tiles) units.computeIfAbsent(tile,ignored->new ArrayList<>()).add(entry);
                }
                Counter desk = district.counters().get(site);
                Position pos = desk == null ? null : desk.position();
                if (pos != null && found.putIfAbsent(pos, new CounterRef(id, index, survey)) != null)
                    throw new IllegalArgumentException("Ambiguous counter");
            });
        }
        units.replaceAll((tile,list)->java.util.List.copyOf(list));
        roomsById = Map.copyOf(hotelRooms);
        residences=Map.copyOf(units);
        desks = Map.copyOf(found);
        verified = java.util.List.copyOf(districts);
        var coverage = new HashMap<String,java.util.Set<DestructionLedger.Key>>();
        var owners = new HashMap<String,LoadedPremisesSurvey>();
        for (var d : verified) {
            d.survey().indexRetailRepairs(coverage);
            d.index().sites().keySet().forEach(id -> {
                if (coverage.containsKey(id) && owners.putIfAbsent(id,d.survey()) != null)
                    throw new IllegalArgumentException("Ambiguous retail review");
            });
        }
        retail = new RetailRepairReview(coverage);
        retailSites = Map.copyOf(owners);
        uniqueCityMappings = WorkshopFreight.uniqueCities(verified.stream().map(VerifiedDistrict::index).toList());
    }

    /** Resolve the original desk block only. Caller must still use current service permissions. */
    public Optional<String> resolve(ServerPlayer player, BlockPos clicked, CityLifeState state, long cycle) {
        CountryServer.requireThread(level.getServer());
        if (player == null || clicked == null || state == null || cycle < 0
                || level.isOutsideBuildHeight(clicked) || !level.getWorldBorder().isWithinBounds(clicked)
                || !infrastructure.equals(state.infrastructureFingerprint())
                || player.serverLevel() != level || !player.isAlive() || player.isRemoved()
                || player.isSpectator() || player.isPassenger()
                || level.getServer().getPlayerList().getPlayer(player.getUUID()) != player)
            return Optional.empty();
        if (Math.abs((long) clicked.getX()) > 2_000_000 || Math.abs((long) clicked.getZ()) > 2_000_000
                || clicked.getY() < -64 || clicked.getY() > 4095) return Optional.empty();
        var ref = desks.get(new Position(clicked.getX(), clicked.getY(), clicked.getZ()));
        if (ref == null || !player.canInteractWithBlock(clicked, 0)) return Optional.empty();
        if (Math.abs((long) player.getBlockX()) > 2_000_000 || Math.abs((long) player.getBlockZ()) > 2_000_000
                || player.getBlockY() < -64 || player.getBlockY() > 4095) return Optional.empty();
        var feet = new Position(player.getBlockX(), player.getBlockY(), player.getBlockZ());
        if (!ref.index().atService(state, ref.id(), ref.survey(), feet, player.getUUID(), cycle))
            return Optional.empty();
        if (!(player.pick(player.blockInteractionRange(), 1, false) instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK || !clicked.equals(hit.getBlockPos()))
            return Optional.empty();
        return Optional.of(ref.id());
    }

    private boolean presentAt(CityLifeState.Civilian clerk, net.minecraft.world.entity.npc.Villager body,
                              Position counter) {
        var seen = CityCounterActivity.observeClerk(level, body);
        return seen != null && seen.at(clerk, counter);
    }

    boolean retainsShopClerk(CityLifeState state, CityLifeState.Civilian clerk,
                             net.minecraft.world.entity.npc.Villager body) {
        if (!currentForTravel(level) || state != CityLifeService.state(level.getServer())) return false;
        var id = clerk.location();
        var survey = retailSites.get(id);
        var counter = survey == null ? null : survey.shopCounter(id);
        var ref = counter == null ? null : desks.get(counter);
        return ref != null && ref.survey() == survey && ref.id().equals(id)
                && CityLifeService.attendingNow(level, clerk)
                && ref.index().retainsShopClerk(state, id, survey, counter, clerk,
                        CityCounterActivity.observeClerk(level, body));
    }

    boolean staffedShop(ServerPlayer player) {
        if (!currentForTravel(player.serverLevel())
                || !(player.pick(player.blockInteractionRange(), 1, false) instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) return false;
        var block = hit.getBlockPos();
        var state = CityLifeService.state(level.getServer());
        long cycle = CityLifeService.cycle(level.getServer());
        var id = resolve(player, block, state, cycle).orElse(null);
        if (id == null) return false;
        var counter = new Position(block.getX(), block.getY(), block.getZ());
        var ref = desks.get(counter);
        var feet = new Position(player.getBlockX(), player.getBlockY(), player.getBlockZ());
        return ref.index().staffedShop(state, id, ref.survey(), counter, feet, player.getUUID(), cycle, clerk ->
                CityLifeService.attendingNow(level, clerk)
                && level.getEntity(clerk.id()) instanceof net.minecraft.world.entity.npc.Villager body
                && presentAt(clerk, body, counter)
                && com.huntersandgates.power.PowerCombat.hasLoadedLineOfSight(player, body));
    }
}
