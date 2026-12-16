package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.ImportedPremises.Site;
import com.huntersandgates.citylife.ImportedPremises.Step;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.destruction.DestructionBlockStates;
import com.huntersandgates.destruction.DestructionSavedData;
import com.huntersandgates.destruction.DestructionCityBridge;
import com.huntersandgates.destruction.DestructionGateRules;
import com.huntersandgates.destruction.DestructionLedger;
import com.huntersandgates.destruction.DestructionService;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.properties.Property;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Recheck the importer's approved dry walking surfaces in already loaded chunks.
 * The approval must exclude protected cells, hazardous materials and locked doors.
 * The supplied local check owns current room fixtures, claims and service closures.
 * No fallback search, block replacement, chunk tickets or per-tick work.
 */
public final class LoadedPremisesSurvey implements ImportedPremises.Survey {
    public record Column(BlockState support, BlockState feet, boolean sidewalk, boolean reviewedUpperFloor) {
        public Column(BlockState support, BlockState feet, boolean sidewalk) {
            this(support, feet, sidewalk, false);
        }
        public Column {
            Objects.requireNonNull(support);
            Objects.requireNonNull(feet);
        }
    }

    public record Counter(Position position, BlockState support, BlockState desk, BlockState top) {
        public Counter {
            Objects.requireNonNull(position);
            Objects.requireNonNull(support);
            Objects.requireNonNull(desk);
            Objects.requireNonNull(top);
        }
    }

    private final ImportedPremises index;
    private final PremisesProof proof;
    private final Map<Site,ImportedRoom> rooms;
    private final Map<Site,Counter> counters;
    private final ServerLevel level;
    private final Map<Position,Column> approved;
    private final Predicate<Site> usableNow;
    private final Map<Site,PremisesRecovery> recovery;
    private final BiPredicate<Site,DestructionLedger.Entry> approvedRepair;

    /** Both digests must come from the independently trusted install receipt. */
    public LoadedPremisesSurvey(ServerLevel level, String json, String indexDigest, String physicalDigest,
                                Map<Position,Column> approved, Map<Site,ImportedRoom> rooms,
                                Map<Site,Counter> counters, Predicate<Site> usableNow) {
        this(level,json,indexDigest,physicalDigest,approved,rooms,counters,usableNow,(site,entry) -> false);
    }

    /** The installation owner compares the entry's original state and key with
     * the approved building or authorized renovation at the time of damage.
     * Without that independent record, tracked apartment and retail damage stays closed. */
    public LoadedPremisesSurvey(ServerLevel level, String json, String indexDigest, String physicalDigest,
                                Map<Position,Column> approved, Map<Site,ImportedRoom> rooms,
                                Map<Site,Counter> counters, Predicate<Site> usableNow,
                                BiPredicate<Site,DestructionLedger.Entry> approvedRepair) {
        CountryServer.requireThread(level.getServer());
        this.approvedRepair = Objects.requireNonNull(approvedRepair);
        if (rooms.size() + counters.size() > 256) throw new IllegalArgumentException("Too many rooms");
        this.rooms = Map.copyOf(rooms);
        this.counters = Map.copyOf(counters);
        if (level != level.getServer().overworld() || approved.size() > 256 * 128)
            throw new IllegalArgumentException("Invalid district survey");
        this.level = level;
        this.approved = Map.copyOf(approved);
        this.usableNow = Objects.requireNonNull(usableNow);
        index = ImportedPremises.reopen(json,indexDigest);
        proof = preview(index,this.approved,this.rooms,this.counters);
        proof.verify(physicalDigest);
        var footprints = new HashMap<Site,PremisesRecovery>();
        this.counters.forEach((site,counter) -> {
            if (trackedCounter(site)) footprints.put(site,counterFootprint(site,counter));
        });
        String dimension = level.dimension().location().toString();
        this.rooms.forEach((site,room) -> {
            if (site.kind() != FacilityKind.APARTMENT) return;
            footprints.put(site,new PremisesRecovery(routeFootprint(site),cell -> {
                if (!dimension.equals(cell.dimension())) return false;
                var p = BlockPos.of(cell.position());
                return PremisesRecovery.includes(room,p.getX(),p.getY(),p.getZ());
            }));
        });
        this.recovery = Map.copyOf(footprints);
    }

    /** Mirror the loaded checks below, including stair clearance and ladder backing.
     * Only immutable journal keys are retained. No block snapshots or chunk loads. */
    private HashSet<DestructionLedger.Key> routeFootprint(Site site) {
        var cells = new HashSet<DestructionLedger.Key>();
        for (var p : site.route()) {
            var column = approved.get(p);
            var at = new BlockPos(p.x(),p.y(),p.z());
            int top = column.support().is(Blocks.STONE_BRICK_STAIRS) ? 2 : 1;
            for (int dy=-2; dy<=top; dy++) cells.add(DestructionService.key(level,at.above(dy)));
            if (column.feet().is(Blocks.LADDER)) {
                var back = column.feet().getValue(LadderBlock.FACING).getOpposite();
                cells.add(DestructionService.key(level,at.relative(back)));
            }
        }
        return cells;
    }

    private static boolean retail(Site site) {
        return site.kind() == FacilityKind.RESTAURANT || site.kind() == FacilityKind.SHOP;
    }

    private static boolean trackedCounter(Site site) {
        return site.kind() == FacilityKind.HOSPITAL || retail(site);
    }

    private PremisesRecovery counterFootprint(Site site, Counter counter) {
        var cells = routeFootprint(site);
        var desk = counter.position();
        for (int dy=-1; dy<=1; dy++)
            cells.add(DestructionService.key(level,new BlockPos(desk.x(),desk.y()+dy,desk.z())));
        return new PremisesRecovery(cells);
    }

    /** Call as an additional veto under the authoritative repair lock before
     * payment and placement. The native owner still checks payer, incident,
     * edit history, collisions, permissions and original block eligibility. */
    public boolean approvedApartmentRepair(String id, DestructionSavedData saved, long entryId) {
        CountryServer.requireThread(level.getServer());
        var site = id == null ? null : index.sites().get(id);
        return site != null && site.kind() == FacilityKind.APARTMENT && canRepair(site,saved,entryId);
    }

    void indexRetailRepairs(Map<String,java.util.Set<DestructionLedger.Key>> cells) {
        index.sites().forEach((id,site) -> {
            if (!retail(site)) return;
            var footprint = recovery.get(site);
            if (footprint == null || cells.putIfAbsent(id,footprint.cells()) != null)
                throw new IllegalArgumentException("Missing or duplicate retail repair footprint");
        });
    }

    /** Same pre-write veto for the approved retail approach and counter, never an inventory. */
    public boolean approvedRetailRepair(String id, DestructionSavedData saved, long entryId) {
        CountryServer.requireThread(level.getServer());
        var site = id == null ? null : index.sites().get(id);
        return site != null && retail(site) && canRepair(site,saved,entryId);
    }

    private boolean canRepair(Site site, DestructionSavedData saved, long entryId) {
        if (saved == null || !saved.healthy(level.getSeed())) return false;
        var footprint = recovery.get(site);
        // The target is actively damaged, so it cannot serve as the journal
        // health probe. Require one loaded, unclaimed approach cell instead.
        if (footprint == null || footprint.cells().stream().allMatch(cell ->
                DestructionService.excludesLegacyRepair(level,BlockPos.of(cell.position())))
                || saved != DestructionService.data(level.getServer())) return false;
        return footprint.repairable(saved.ledger(),entryId,
                entry -> clearIncident(saved,entry.incident()) && approvedRepair.test(site,entry),
                entry -> observedDamage(entry,false));
    }

    private boolean observedDamage(DestructionLedger.Entry entry, boolean restored) {
        var at = BlockPos.of(entry.key().position());
        var chunk = level.getChunkSource().getChunkNow(at.getX() >> 4,at.getZ() >> 4);
        if (chunk == null || chunk.getPersistedStatus().isBefore(ChunkStatus.FULL)) return false;
        var current = chunk.getBlockState(at);
        if (current.hasBlockEntity() || !current.getFluidState().isEmpty()) return false;
        if (!restored) {
            var original = DestructionBlockStates.decode(entry.original()).orElse(null);
            if (original == null || original.isAir() || original.hasBlockEntity()
                    || !original.getFluidState().isEmpty() || level.getBlockEntity(at) != null
                    || !level.getEntities((net.minecraft.world.entity.Entity)null,new net.minecraft.world.phys.AABB(at),
                            entity -> entity instanceof net.minecraft.world.entity.LivingEntity
                                    || entity.canBeCollidedWith()).isEmpty()) return false;
        }
        String expected = restored ? entry.original() : entry.damaged();
        if (expected.equals(DestructionBlockStates.encode(current))) return true;
        // Normal operation of a repaired door does not change its hinge, facing
        // or power. The separate approach survey still checks both halves.
        return restored && current.getBlock() instanceof DoorBlock && !current.getValue(DoorBlock.POWERED)
                && expected.equals(DestructionBlockStates.encode(current.cycle(DoorBlock.OPEN)));
    }

    private boolean clearIncident(DestructionSavedData saved, UUID incident) {
        var clearance = DestructionCityBridge.clearance(level.getServer(),incident);
        return clearance != DestructionGateRules.Clearance.ACTIVE
                && (!saved.isGateIncident(incident) || clearance == DestructionGateRules.Clearance.CLEARED);
    }

    private boolean repairClear(Site site, BlockPos desk) {
        var footprint = recovery.get(site);
        // This read-only probe rejects missing or unhealthy data before data()
        // could initialize a new checkpoint. Both calls run on the owning thread.
        if (footprint == null || DestructionService.excludesLegacyRepair(level,desk)) return false;
        var saved = DestructionService.data(level.getServer());
        return saved.healthy(level.getSeed()) && footprint.cleared(saved.ledger(),
                incident -> clearIncident(saved,incident),entry -> site.kind() == FacilityKind.HOSPITAL
                        || approvedRepair.test(site,entry) && observedDamage(entry,true));
    }

    /** Inspect one district on the server thread. The caller retains these records privately for review. */
    public static DistrictSurveyCapture.Observations captureForReview(ServerLevel world,DistrictSurveyCapture.Request request) {
        return new Capture(world).observe(request);
    }

    /** One server-thread visit at a time. Discard on world close or any change of generation. */
    public static final class ReviewVisits {
        private final Capture capture;
        private final DistrictSurveyCapture.Request request;
        private final DistrictSurveyCapture survey;

        public ReviewVisits(ServerLevel world,DistrictSurveyCapture.Request request) {
            this.request=request;
            capture=new Capture(world);
            survey=new DistrictSurveyCapture(request,capture.plan.fingerprint(),capture.saved,capture);
        }
        DistrictSurveyCapture inWorld(ServerLevel owner) {
            if (capture.world!=owner)
                throw new IllegalArgumentException("Revisit "+request.district()+" in the reserved Overworld");
            return survey;
        }
        public void visit(String site) { survey.visit(site); }
        public DistrictSurveyCapture.Observations finish() { return survey.finish(); }

        /** Use a fresh set of visits on reopening. Staging does not commission or open a site. */
        public InstalledCounters.District stageReviewed(InstalledCounters.Pin trusted,Predicate<Site> usableNow) {
            finish();
            if (!request.indexSha256().equals(trusted.indexSha256()))
                throw new IllegalArgumentException("The review covers another index for "+request.district());
            var index=ImportedPremises.reopen(request.indexJson(),trusted.indexSha256());
            var rooms=new HashMap<Site,ImportedRoom>();
            var counters=new HashMap<Site,Counter>();
            index.sites().forEach((id,site)->{
                var room=request.targets().get(id).room();
                if (room!=null) rooms.put(site,room);
                else counters.put(site,capture.counters.get(id));
            });
            trusted.verify(preview(index,capture.columns,rooms,counters));
            return new InstalledCounters.District(request.indexJson(),capture.columns,rooms,counters,usableNow);
        }
    }

    static final class UnloadedSite extends IllegalStateException {
        UnloadedSite(String message) { super(message); }
    }

    private static final class Capture implements DistrictSurveyCapture.Source {
        final ServerLevel world;
        final InfrastructurePlan plan;
        final SocietyServices.CitySurveyGeneration generation;
        final String saved;
        final Map<Position,Column> columns=new HashMap<>();
        final Map<String,Counter> counters=new HashMap<>();

        Capture(ServerLevel world) {
            CountryServer.requireThread(world.getServer());
            this.world=world;
            if (world!=world.getServer().overworld() || !ModernWorldServer.enabled(world))
                throw new IllegalStateException("Open the active modern Overworld before surveying");
            plan=InfrastructureServer.planFor(world).orElseThrow(()->new IllegalStateException("Wait for the active infrastructure plan"));
            generation=SocietyServices.publishedCitySurvey(world.getServer()).orElseThrow(
                    ()->new IllegalStateException("Wait for the saved city ledger to be published"));
            saved=generation.fingerprint();
        }
        DistrictSurveyCapture.Observations observe(DistrictSurveyCapture.Request request) {
            return DistrictSurveyCapture.capture(request,plan.fingerprint(),saved,this);
        }
        public boolean current() {
            CountryServer.requireThread(world.getServer());
            return world.getServer().overworld()==world && ModernWorldServer.enabled(world)
                    && InfrastructureServer.planFor(world).orElse(null)==plan && generation.current(world.getServer());
        }
        public DistrictSurveyCapture.Office office(String site,String original) {
            var f=plan.facility(original).orElse(null);
            if (f==null) return null;
            var a=f.entrance();
            var t=f.terminal();
            if (plan.at(t.getX(),t.getY(),t.getZ()).orElse(null)!=f) return null;
            return new DistrictSurveyCapture.Office(site,f.id(),f.kind(),f.countryId(),f.cityId(),
                    new Position(a.getX(),a.getY(),a.getZ()),new Position(t.getX(),t.getY(),t.getZ()));
        }
        private BlockState block(String site,BlockPos pos) {
            if (world.isOutsideBuildHeight(pos) || !world.getWorldBorder().isWithinBounds(pos))
                throw new IllegalArgumentException("Outside the world for "+site+" at "+pos);
            var chunk=world.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
            if (chunk==null || chunk.getPersistedStatus().isBefore(ChunkStatus.FULL))
                throw new UnloadedSite("Load the route for "+site+" at "+pos+" before retrying");
            return chunk.getBlockState(pos);
        }
        public PremisesProof.Column column(String id,Position p,DistrictSurveyCapture.Mark mark) {
            var pos=new BlockPos(p.x(),p.y(),p.z());
            var column=new Column(block(id,pos.below()),block(id,pos),mark.sidewalk(),mark.reviewedUpperFloor());
            columns.put(p,column);
            return new PremisesProof.Column(key(column.support()),key(column.feet()),column.sidewalk(),column.reviewedUpperFloor());
        }
        public PremisesProof.Counter counter(String id,Position p) {
            var pos=new BlockPos(p.x(),p.y(),p.z());
            var c=new Counter(p,block(id,pos.below()),block(id,pos),block(id,pos.above()));
            counters.put(id,c);
            return witness(c);
        }
    }

    /** Preparation only. Check requireSeparate against neighboring previews before
     * saving the approved digest. Reopen must use the saved digest. */
    public static PremisesProof preview(ImportedPremises index, Map<Position,Column> approved,
                                        Map<Site,ImportedRoom> rooms, Map<Site,Counter> counters) {
        if (approved.size() > 256 * 128 || rooms.size() + counters.size() > 256)
            throw new IllegalArgumentException("Invalid district survey");
        var columns = new HashMap<Position,PremisesProof.Column>();
        approved.forEach((p,c) -> columns.put(p,new PremisesProof.Column(key(c.support()),key(c.feet()),
                c.sidewalk(),c.reviewedUpperFloor())));
        var desks = new HashMap<Site,PremisesProof.Counter>();
        counters.forEach((site,c) -> desks.put(site,witness(c)));
        return new PremisesProof(index,columns,rooms,desks);
    }

    public PremisesProof proof() { return proof; }
    @Override public boolean accepts(ImportedPremises candidate) { return index.sameIndex(candidate); }

    public ImportedServiceAccess access() {
        return new ImportedServiceAccess(level,index,this);
    }

    private static PremisesProof.Counter witness(Counter c) {
        return new PremisesProof.Counter(c.position(),key(c.support()),key(c.desk()),key(c.top()));
    }

    private static String key(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()) + state.getProperties().stream()
                .sorted(java.util.Comparator.comparing(Property::getName))
                .map(property -> value(state,property)).collect(Collectors.joining(",","[","]"));
    }

    private static <T extends Comparable<T>> String value(BlockState state, Property<T> property) {
        return property.getName()+"="+property.getName(state.getValue(property));
    }

    @Override public Step step(Position cell) {
        CountryServer.requireThread(level.getServer());
        Column expected = approved.get(cell);
        if (expected == null) return Step.BLOCKED;
        var chunk = level.getChunkSource().getChunkNow(cell.x() >> 4, cell.z() >> 4);
        if (chunk == null || chunk.getPersistedStatus().isBefore(ChunkStatus.FULL)
                || cell.y() < chunk.getMinBuildHeight() + 2 || cell.y() + 1 >= chunk.getMaxBuildHeight())
            return Step.BLOCKED;
        var at = new BlockPos(cell.x(), cell.y(), cell.z());
        var floor = chunk.getBlockState(at.below());
        var base = chunk.getBlockState(at.below(2));
        var feet = chunk.getBlockState(at);
        var head = chunk.getBlockState(at.above());
        if (floor != expected.support() || !dry(floor) || !dry(base)
                || feet.getBlock() != expected.feet().getBlock()) return Step.BLOCKED;
        if (feet.is(Blocks.LADDER)) {
            if (feet != expected.feet() || !dry(feet) || !(head.isAir() || head == feet)
                    || !(floor == feet || floor.isCollisionShapeFullBlock(chunk,at.below()))) return Step.BLOCKED;
            var behind = at.relative(feet.getValue(LadderBlock.FACING).getOpposite());
            var wall = level.getChunkSource().getChunkNow(behind.getX() >> 4,behind.getZ() >> 4);
            if (wall == null || wall.getPersistedStatus().isBefore(ChunkStatus.FULL)) return Step.BLOCKED;
            var backing = wall.getBlockState(behind);
            return dry(backing) && backing.isCollisionShapeFullBlock(wall,behind) ? Step.LADDER : Step.BLOCKED;
        }
        if (!expected.reviewedUpperFloor() && !base.isCollisionShapeFullBlock(chunk, at.below(2)))
            return Step.BLOCKED;
        if (floor.is(Blocks.STONE_BRICK_STAIRS)) {
            if (floor.getValue(StairBlock.HALF) != Half.BOTTOM
                    || floor.getValue(StairBlock.SHAPE) != StairsShape.STRAIGHT
                    || !feet.isAir() || !head.isAir() || !chunk.getBlockState(at.above(2)).isAir())
                return Step.BLOCKED;
            return switch (floor.getValue(StairBlock.FACING)) {
                case NORTH -> Step.UP_NORTH;
                case SOUTH -> Step.UP_SOUTH;
                case EAST -> Step.UP_EAST;
                case WEST -> Step.UP_WEST;
                default -> Step.BLOCKED;
            };
        }

        // Same conservative horizontal support test as the native parking connector.
        var boxes = floor.getCollisionShape(chunk, at.below()).toAabbs();
        if (boxes.size() != 1) return Step.BLOCKED;
        var box = boxes.getFirst();
        if (box.minX != 0 || box.minY != 0 || box.minZ != 0 || box.maxX != 1 || box.maxZ != 1
                || box.maxY != 1 && box.maxY != 0.5) return Step.BLOCKED;
        boolean lower = box.maxY == 0.5;

        if (feet.getBlock() instanceof DoorBlock && feet.is(BlockTags.WOODEN_DOORS)) {
            if (!dry(feet) || !dry(head)) return Step.BLOCKED;
            if (lower || feet.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER
                    || feet.getValue(DoorBlock.FACING) != expected.feet().getValue(DoorBlock.FACING)
                    || feet.getValue(DoorBlock.HINGE) != expected.feet().getValue(DoorBlock.HINGE)
                    || head != feet.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER)) return Step.BLOCKED;
            return Step.DOOR;
        }
        if (!clear(head) || !clear(feet) && !(feet.is(Blocks.STONE_PRESSURE_PLATE) && !lower))
            return Step.BLOCKED;
        if (expected.sidewalk()) return lower ? Step.LOWER_SIDEWALK : Step.SIDEWALK;
        return lower ? Step.LOWER_FLOOR : Step.FLOOR;
    }

    private static boolean clear(BlockState state) {
        return state.isAir() || state.getBlock() instanceof WallSignBlock && state.getFluidState().isEmpty();
    }

    private static boolean dry(BlockState state) {
        return state.getFluidState().isEmpty() && !state.hasBlockEntity();
    }

    /** Use only the install owner's approved (site, original office, physical digest)
     * tuple. Keep this binding server-side and discard it on uninstall. */
    public ImportedAssociation association(String importedId, String office, String approvedDigest) {
        return new ImportedAssociation(level,index,institution(importedId,FacilityKind.ASSOCIATION),
                importedId,office,proof,approvedDigest);
    }

    /** The install owner supplies the approved native guild and optional second
     * door. A null door means a public desk. Never infer this from a packet. */
    public ImportedGuild guild(String importedId, String office, String approvedDigest,
                               UUID guild, Position membersFrom) {
        return new ImportedGuild(level,index,institution(importedId,FacilityKind.GUILD_HQ),
                importedId,office,proof,approvedDigest,guild,membersFrom);
    }

    /** The owner binds the reviewed original workshop and its durable journal.
     * A generic imported SHOP cannot substitute for a staffed workshop. */
    public ImportedWorkshop workshop(String importedId, String office, String approvedDigest,
                                     CounterReceipts.Journal journal) {
        return new ImportedWorkshop(level,index,institution(importedId,FacilityKind.WORKSHOP),
                importedId,office,proof,approvedDigest,journal);
    }

    /** Bind only an independently approved imported id, original dealership
     * facility id and installed physical digest. Never use client coordinates. */
    public ImportedDealership dealership(String importedId, String office, String approvedDigest) {
        return new ImportedDealership(level,index,institution(importedId,FacilityKind.DEALERSHIP),
                importedId,office,proof,approvedDigest);
    }

    private ImportedPremises.Survey institution(String importedId, FacilityKind kind) {
        CountryServer.requireThread(level.getServer());
        return new ImportedPremises.Survey() {
            public boolean accepts(ImportedPremises candidate) { return index.sameIndex(candidate); }
            public Step step(Position cell) { return LoadedPremisesSurvey.this.step(cell); }
            public Position counter(Site site) { return LoadedPremisesSurvey.this.counter(site); }
            public boolean usable(Site site) {
                return site.kind() == kind && site.equals(index.sites().get(importedId))
                        && operational(site);
            }
        };
    }

    @Override public boolean usable(Site site) {
        // An ordinary district receipt cannot open or commission an institution.
        return site.kind() != FacilityKind.ASSOCIATION && site.kind() != FacilityKind.GUILD_HQ
                && site.kind() != FacilityKind.WORKSHOP && site.kind() != FacilityKind.DEALERSHIP
                && operational(site);
    }

    private boolean operational(Site site) {
        CountryServer.requireThread(level.getServer());
        var cells = site.route();
        for (int i = 0; i < cells.size(); i++) {
            var column = approved.get(cells.get(i));
            if (column == null) return false;
            if (column.feet().is(Blocks.LADDER)) {
                if (i == 0 || i == cells.size()-1) return false;
                var p = cells.get(i);
                var face = column.feet().getValue(LadderBlock.FACING);
                for (var next : new Position[]{cells.get(i-1),cells.get(i+1)}) {
                    if (next.y() == p.y()) {
                        if (next.x()-p.x() != face.getStepX() || next.z()-p.z() != face.getStepZ()) return false;
                    } else if (approved.get(next) == null || approved.get(next).feet() != column.feet()) return false;
                }
                continue;
            }
            if (!(column.feet().getBlock() instanceof DoorBlock)) continue;
            if (i == 0 || i == cells.size() - 1) return false;
            var before = cells.get(i - 1);
            var after = cells.get(i + 1);
            var axis = column.feet().getValue(DoorBlock.FACING).getAxis();
            if (axis == Direction.Axis.X ? Math.abs(after.x() - before.x()) != 2
                    : Math.abs(after.z() - before.z()) != 2) return false;
        }
        if (!usableNow.test(site)) return false;
        if (site.kind().residential()) {
            var room = rooms.get(site);
            return room != null && room.fits(site) && step(room.door()) == Step.DOOR
                    && room.intact((p, part) -> observed(room, p, part))
                    && (site.kind() != FacilityKind.APARTMENT || repairClear(site,
                            new BlockPos(room.door().x(),room.door().y(),room.door().z())));
        }
        var counter = counters.get(site);
        if (counter == null || !ImportedRoom.adjacent(site.destination(), counter.position())) return false;
        var p = counter.position();
        var chunk = level.getChunkSource().getChunkNow(p.x() >> 4,p.z() >> 4);
        if (chunk == null || chunk.getPersistedStatus().isBefore(ChunkStatus.FULL)) return false;
        var at = new BlockPos(p.x(),p.y(),p.z());
        var support = chunk.getBlockState(at.below());
        var observed = new Counter(p,support,chunk.getBlockState(at),chunk.getBlockState(at.above()));
        return proof.matchesCounter(site,witness(observed)) && dry(support) && support.isCollisionShapeFullBlock(chunk,at.below())
                && counter.desk().getFluidState().isEmpty() && counter.top().getFluidState().isEmpty()
                && !counter.desk().getCollisionShape(chunk,at).isEmpty()
                && (!trackedCounter(site) || repairClear(site,at));
    }

    @Override public ImportedRoom room(Site site) { return rooms.get(site); }
    @Override public Position counter(Site site) {
        var desk = counters.get(site);
        return desk == null ? null : desk.position();
    }

    private boolean observed(ImportedRoom room, Position p, ImportedRoom.Part part) {
        var chunk = level.getChunkSource().getChunkNow(p.x() >> 4,p.z() >> 4);
        if (chunk == null || chunk.getPersistedStatus().isBefore(ChunkStatus.FULL)) return false;
        var at = new BlockPos(p.x(),p.y(),p.z());
        var block = chunk.getBlockState(at);
        if (!block.getFluidState().isEmpty()) return false;
        return switch (part) {
            case FLOOR, CEILING -> dry(block) && block.isCollisionShapeFullBlock(chunk,at);
            case WALL -> dry(block) && (block.isCollisionShapeFullBlock(chunk,at) || block.is(Blocks.GLASS_PANE));
            case LOWER_DOOR, UPPER_DOOR -> block.getBlock() instanceof DoorBlock && block.is(BlockTags.WOODEN_DOORS)
                    && !block.getValue(DoorBlock.POWERED)
                    && block.getValue(DoorBlock.HALF) == (part == ImportedRoom.Part.LOWER_DOOR
                    ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
            case BED_FOOT, BED_HEAD -> {
                if (!(block.getBlock() instanceof BedBlock) || !chunk.getBlockState(at.above()).isAir())
                    yield false;
                var foot = room.foot();
                var other = room.head();
                var footChunk = level.getChunkSource().getChunkNow(foot.x() >> 4, foot.z() >> 4);
                if (footChunk == null || footChunk.getPersistedStatus().isBefore(ChunkStatus.FULL)) yield false;
                var facing = block.getValue(BedBlock.FACING);
                yield block.getValue(BedBlock.PART) == (part == ImportedRoom.Part.BED_HEAD ? BedPart.HEAD : BedPart.FOOT)
                        && foot.x()+facing.getStepX() == other.x() && foot.z()+facing.getStepZ() == other.z()
                        && block.getBlock() == footChunk.getBlockState(new BlockPos(foot.x(),foot.y(),foot.z())).getBlock();
            }
        };
    }

    Position shopCounter(String id) {
        var site = index.sites().get(id);
        return site != null && site.kind() == FacilityKind.SHOP ? counter(site) : null;
    }
}
