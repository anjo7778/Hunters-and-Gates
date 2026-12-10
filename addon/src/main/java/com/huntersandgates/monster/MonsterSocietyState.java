package com.huntersandgates.monster;

import com.huntersandgates.monster.intelligence.group.ColonyIntelligence;
import com.huntersandgates.monster.intelligence.model.IntelligenceSettings;
import com.huntersandgates.monster.intelligence.model.CognitionTraits;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Persistent first-party monster ecology. Native adapters retain entity, gate, reward and chunk ownership. */
public final class MonsterSocietyState {
    // The jointly saturated knowledge and objective ledgers exceed the former 4 MB envelope.
    // Retain every bounded record while keeping a finite decoder and checkpoint ceiling.
    public static final int REGION_SIZE = 256, MAX_COLONIES = 1024, MAX_VISITS = 32, MAX_BYTES = 8_000_000;
    private static final int SCHEMA = 12, MAX_REGION = 117_188, MAX_DEVELOPMENT = 120;
    public enum Species {
        INSECTOID(256, 3, 64, 3, true), GOBLIN(128, 3, 32, 2, true),
        ORC(128, 4, 28, 1, true), UNDEAD(128, 2, 12, 0, false),
        DRAGON(12, 6, 10, 1, false), FUNGAL(256, 3, 72, 4, true),
        DEMON(96, 4, 16, 0, false), BEAST(64, 3, 20, 2, false);
        public final int capacity, yield, regeneration, births;
        public final boolean colonizes;
        Species(int capacity, int yield, int regeneration, int births, boolean colonizes) {
            this.capacity = capacity; this.yield = yield; this.regeneration = regeneration;
            this.births = births; this.colonizes = colonizes;
        }
        public int habitatCapacity() { return capacity * 4; }
        public int stockCapacity() { return capacity * 6; }
    }
    public record Region(int x, int z) implements Comparable<Region> {
        public Region {
            if (Math.abs((long)x) > MAX_REGION || Math.abs((long)z) > MAX_REGION)
                throw new IllegalArgumentException("Region outside supported world bounds");
        }
        public static Region atBlock(int x, int z) {
            return new Region(Math.floorDiv(x, REGION_SIZE), Math.floorDiv(z, REGION_SIZE));
        }
        @Override public int compareTo(Region other) {
            int first = Integer.compare(x, other.x); return first != 0 ? first : Integer.compare(z, other.z);
        }
    }
    public record Colony(UUID id, Region region, Species species, long founded, long lastDay,
                         int leaders, int workers, int guards, int young, int stock, int habitat, int development) {
        public Colony {
            Objects.requireNonNull(id); Objects.requireNonNull(region); Objects.requireNonNull(species);
            if (founded < 0 || lastDay < founded || leaders < 0 || leaders > 1 || workers < 0 || guards < 0 || young < 0
                    || (long)leaders + workers + guards + young > species.capacity
                    || stock < 0 || stock > species.stockCapacity() || habitat < 0 || habitat > species.habitatCapacity()
                    || development < 0 || development > MAX_DEVELOPMENT)
                throw new IllegalArgumentException("Invalid colony record");
            if (leaders == 0 && workers + guards + young != 0) throw new IllegalArgumentException("Missing colony leader");
        }
        public int population() { return leaders + workers + guards + young; }
        public int stage() { return development >= 120 ? 3 : development >= 60 ? 2 : development >= 20 ? 1 : 0; }
        public boolean extinct() { return population() == 0; }
    }
    /** Saved lineage and bounded, descriptive border memory; no individual combat log. */
    public record Strategy(UUID faction, int alert, long contacts, long losses, long lastContactDay, UUID lastRival) {
        public Strategy {
            Objects.requireNonNull(faction);
            if (alert < 0 || alert > 100 || contacts < 0 || losses < 0 || losses > contacts
                    || lastContactDay < -1 || (contacts == 0) != (lastContactDay == -1)
                    || (contacts == 0) != (lastRival == null)) throw new IllegalArgumentException("Invalid colony memory");
        }
        static Strategy initial(UUID faction) { return new Strategy(faction, 0, 0, 0, -1, null); }
        Strategy quiet() { return new Strategy(faction, Math.max(0, alert - 2), contacts, losses, lastContactDay, lastRival); }
        Strategy contact(UUID rival, long day, int lost) {
            return new Strategy(faction, Math.min(100, alert + 12 + lost * 8),
                    contacts == Long.MAX_VALUE ? contacts : contacts + 1,
                    losses == Long.MAX_VALUE ? losses : losses + lost, day, rival);
        }
    }
    /** Exceptional individuals occupy a real guard slot. Bounded historical records per colony in this schema. */
    public enum EliteTrait {
        BROOD_SENTINEL(7), TRIBE_CHAMPION(6), WAR_CAPTAIN(7), DEATH_WARDEN(7),
        ANCIENT_GUARDIAN(8), ADAPTIVE_MUTANT(7), ABYSSAL_VANGUARD(8), APEX_PREDATOR(6);
        public final int combatValue;
        EliteTrait(int combatValue) { this.combatValue = combatValue; }
    }
    public record Elite(UUID id, EliteTrait trait, long emerged, long fallen) {
        public Elite {
            Objects.requireNonNull(id); Objects.requireNonNull(trait);
            if (emerged < 0 || fallen < -1 || (fallen != -1 && fallen < emerged))
                throw new IllegalArgumentException("Invalid exceptional individual");
        }
        public boolean alive() { return fallen == -1; }
        Elite fall(long day) { return alive() ? new Elite(id, trait, emerged, day) : this; }
    }
    /** Current tactical assignments partition existing guards; no extra creatures or stored duplicate roster. */
    public record Castes(int scouts, int defenders, int strikers, int exceptional) {
        public int total() { return scouts + defenders + strikers + exceptional; }
    }
    public static final int ELITE_COST = 24, ELITE_MIN_AGE = 28, ELITE_SUCCESSION_DELAY = 21, MAX_ELITE_GENERATIONS = 4;
    public static EliteTrait eliteTrait(Species species) {
        return switch (species) {
            case INSECTOID -> EliteTrait.BROOD_SENTINEL; case GOBLIN -> EliteTrait.TRIBE_CHAMPION;
            case ORC -> EliteTrait.WAR_CAPTAIN; case UNDEAD -> EliteTrait.DEATH_WARDEN;
            case DRAGON -> EliteTrait.ANCIENT_GUARDIAN; case FUNGAL -> EliteTrait.ADAPTIVE_MUTANT;
            case DEMON -> EliteTrait.ABYSSAL_VANGUARD; case BEAST -> EliteTrait.APEX_PREDATOR;
        };
    }
    public enum Habitat { VERDANT, OPEN, ROCKY, ARID, BLIGHTED }
    public enum Resource { FOOD, BIOMASS, ESSENCE }
    public record Summary(int colonies, int extinct, int population, long completedDay, boolean pending) {}
    private final long seed;
    private long completedDay;
    private Region cursor;
    private final NavigableMap<Region, Colony> colonies = new TreeMap<>();
    private final NavigableMap<Region, Strategy> strategies = new TreeMap<>();
    private final NavigableMap<Region, Elite> elites = new TreeMap<>();
    private final NavigableMap<Region, List<Elite>> predecessors = new TreeMap<>();
    private final MonsterExpeditions expeditions = new MonsterExpeditions();
    private final MonsterDiplomacy diplomacy = new MonsterDiplomacy();
    private final MonsterPresences presences = new MonsterPresences();
    private final MonsterCampaigns campaigns = new MonsterCampaigns();
    private final EliteObjectives objectives = new EliteObjectives();
    private MonsterDisasters disasters = new MonsterDisasters();
    private final ColonyIntelligence intelligence = new ColonyIntelligence();
    private IntelligenceSettings intelligenceSettings = IntelligenceSettings.defaults();
    private boolean intelligenceEnabled = true;
    private Optional<ColonyIntelligence.Clock> intelligenceClock = Optional.empty();

    public MonsterSocietyState(long seed, long completedDay) {
        if (completedDay < 0) throw new IllegalArgumentException("Negative world day");
        this.seed = seed; this.completedDay = completedDay;
    }
    public long seed() { return seed; }
    public ColonyIntelligence intelligence() { return intelligence; }
    /** Settings come from the existing world's runtime configuration, not from rank or population. */
    public void configureIntelligence(IntelligenceSettings settings) { configureIntelligence(settings,intelligenceEnabled); }
    /** Disabling the extension preserves all knowledge and native ecology ownership. */
    public void configureIntelligence(IntelligenceSettings settings,boolean enabled) {
        intelligenceSettings=Objects.requireNonNull(settings);intelligenceEnabled=enabled;
    }
    /** Supplied by the existing clock owner; absence must never synthesize an ecology day. */
    public void configureIntelligenceClock(Optional<ColonyIntelligence.Clock> sample) {
        intelligenceClock=Objects.requireNonNull(sample);
    }
    private Optional<ColonyIntelligence.Clock> intelligenceClock(long day) {
        return intelligenceClock.filter(c->day>=0&&day<=c.ecologyDay())
                .map(c->new ColonyIntelligence.Clock(c.elapsedTick(),day));
    }
    long intelligenceElapsedTick(long day) { return intelligenceClock(day).map(ColonyIntelligence.Clock::elapsedTick).orElse(-1L); }
    public List<ColonyIntelligence.Knowledge> groupKnowledge(Region home,long currentTick) {
        Colony c=colonies.get(home); return c==null?List.of():intelligence.knowledge(c.id,currentTick,intelligenceSettings);
    }
    public boolean preparingDefense(Region home,long day) {
        Colony c=colonies.get(home);
        return intelligenceEnabled&&c!=null&&!c.extinct()&&canLearnStrategy(c)
                &&intelligenceClock(day).filter(clock->intelligence.preparingDefense(c.id,clock.elapsedTick(),intelligenceSettings)).isPresent();
    }
    boolean cautiousExpedition(Region home,Region target,long day) {
        Colony a=colonies.get(home),b=colonies.get(target);
        return intelligenceEnabled&&a!=null&&b!=null&&canLearnStrategy(a)
                &&intelligenceClock(day).filter(clock->intelligence.cautiousAbout(a.id,b.id,clock.elapsedTick(),intelligenceSettings)).isPresent();
    }
    private static boolean canLearnStrategy(Colony colony) {
        var traits=CognitionTraits.forSpecies(colony.species.name(),colony.id,false);
        return traits.intelligence()>=35&&traits.cooperation()>=20&&traits.selfPreservation()>=25;
    }
    /** Only the current conserved representative may report its own directly witnessed combat facts.
     * The native caller must additionally verify a local communication channel or a surviving return/debrief;
     * possessing a lease alone is not a telepathic channel to the colony. */
    public boolean reportPresenceKnowledge(Region home,UUID leaseId,UUID individualId,
            ColonyIntelligence.Report report,long currentTick) {
        Colony c=colonies.get(home);
        if (!intelligenceEnabled||c==null||c.extinct()||report==null||currentTick<0
                ||intelligenceClock.filter(clock->clock.elapsedTick()==currentTick&&clock.ecologyDay()==c.lastDay).isEmpty()
                ||report.observedTick()>currentTick
                ||!report.sourceId().equals(individualId)
                ||presence(home).filter(p->p.id().equals(leaseId)).isEmpty()
                ||presenceVitals(home).filter(v->v.individualId().equals(individualId)).isEmpty()) return false;
        return intelligence.record(c.id,report,individualId,ColonyIntelligence.Origin.LIVE_WITNESS,intelligenceClock.orElseThrow(),intelligenceSettings);
    }
    private void recordBorderKnowledge(Colony own,Colony rival,long day,int lost) {
        var clock=intelligenceClock(day).orElse(null);if (!intelligenceEnabled||clock==null) return;
        UUID event=UUID.nameUUIDFromBytes(("hg-border-knowledge-1:"+own.id+":"+rival.id+":"+day).getBytes(StandardCharsets.UTF_8));
        intelligence.record(own.id,new ColonyIntelligence.Report(event,own.id,rival.id,"encounter:border",
                clock.elapsedTick(),85,lost>0),own.id,ColonyIntelligence.Origin.BORDER_CONTACT,clock,intelligenceSettings);
    }
    /** The native adapter calls this only while the exact living escapee is being handed to its recorded colony. */
    public boolean reportEscapeKnowledge(UUID incident,UUID creature,Region home,ColonyIntelligence.Report report,long currentTick){
        Colony colony=colonies.get(home);
        if(!intelligenceEnabled||colony==null||colony.extinct()||report==null||currentTick<0
                ||intelligenceClock.filter(clock->clock.elapsedTick()==currentTick&&clock.ecologyDay()==colony.lastDay()).isEmpty()
                ||report.observedTick()>currentTick||!creature.equals(report.sourceId())
                ||disasters.incidentFor(home).filter(i->i.id().equals(incident)).isEmpty())return false;
        var member=disasters.incident(incident).stream().flatMap(i->i.members().stream())
                .filter(m->m.id().equals(creature)&&m.status()==MonsterDisasters.MemberStatus.TRANSFERRED
                        &&home.equals(m.home())&&m.species()==colony.species()).findFirst();
        if(member.isEmpty())return false;
        return intelligence.record(colony.id(),report,creature,ColonyIntelligence.Origin.ESCAPE_DEBRIEF,intelligenceClock.orElseThrow(),intelligenceSettings);
    }
    /** A survivor physically/abstractly returning home delivers its actual mission observation once. */
    void debriefExpedition(Region home,MonsterExpeditions.Mission mission,long day) {
        Colony own=colonies.get(home),rival=colonies.get(mission.target());
        var clock=intelligenceClock(day).orElse(null);
        if (!intelligenceEnabled||clock==null||own==null||own.extinct()||own.lastDay!=day||rival==null||mission.active()
                ||mission.status()==MonsterExpeditions.Status.DISPERSED
                ||mission.observation()!=MonsterExpeditions.Observation.RIVAL
                ||mission.observedDay()<0||mission.observedDay()>day) return;
        boolean raid=mission.kind()==MonsterExpeditions.Kind.RAID;
        // Abstract mission provenance retains observedDay in its own ecology domain.
        // This report is observed at the actual returning/debrief operation; never invent
        // a historical native tick by multiplying that ecology date by 24,000.
        var report=new ColonyIntelligence.Report(mission.id(),mission.id(),rival.id,
                raid?"encounter:raid":"encounter:scout",clock.elapsedTick(),
                raid?90:70,raid&&mission.attackerLosses()>0);
        intelligence.record(own.id,report,mission.id(),raid?ColonyIntelligence.Origin.RAID_DEBRIEF:
                ColonyIntelligence.Origin.SCOUT_DEBRIEF,clock,intelligenceSettings);
    }
    /** Called only during an actual local allied border meeting. */
    void shareGroupKnowledge(Colony first,Colony second,long day) {
        var clock=intelligenceClock(day).orElse(null);
        if (!intelligenceEnabled||clock==null||first.extinct()||second.extinct()||first.lastDay!=day||second.lastDay!=day) return;
        UUID a=controller(first.region),b=controller(second.region);
        boolean compatible=a.equals(b)||relation(a,b).filter(r->r.stance()==MonsterDiplomacy.Stance.COOPERATIVE).isPresent();
        if (!compatible) return;
        intelligence.share(first.id,second.id,clock,intelligenceSettings);
        intelligence.share(second.id,first.id,clock,intelligenceSettings);
    }
    /** Reinforcements stay at their destination; they cannot telepathically send its reports home. */
    void deliverReinforcementKnowledge(Region origin,Region destination,long day,long departed,long departedTick) {
        Colony first=colonies.get(origin),second=colonies.get(destination);
        var clock=intelligenceClock(day).orElse(null);
        if (!intelligenceEnabled||clock==null||departedTick<0||departedTick>clock.elapsedTick()
                ||first==null||second==null||first.extinct()||second.extinct()||first.lastDay!=day||second.lastDay!=day
                ||!controller(origin).equals(controller(destination))) return;
        intelligence.share(first.id,second.id,clock,departed,departedTick,intelligenceSettings);
    }
    public MonsterDisasters disasters() { return disasters; }
    public MonsterCampaigns campaigns() { return campaigns; }
    public EliteObjectives objectives() { return objectives; }
    public Optional<MonsterCampaigns.Plan> campaign(Region home) { return campaigns.plan(home); }
    public Optional<MonsterCampaigns.Settlement> settlement(Region home) { return campaigns.settlement(home); }
    public int dispersedSurvivors() { return campaigns.diaspora().stream().mapToInt(MonsterCampaigns.Diaspora::survivors).sum(); }
    public void recordDispersal(Region home, int members, long day) {
        Colony c = colonies.get(home);
        if (c == null || !c.extinct() || members < 1) throw new IllegalArgumentException("Invalid surviving departure");
        campaigns.disperse(this,home,members,0,null,day);
    }
    public void recordExceptionalDispersal(Region home, int members, UUID eliteId, long day) {
        Colony c = colonies.get(home); Elite elite = elites.get(home);
        if (members != 1 || c == null || !c.extinct() || elite == null || !elite.alive() || !elite.id.equals(eliteId)
                || !projectedElite(home)) throw new IllegalArgumentException("Invalid exceptional departure");
        campaigns.disperse(this,home,1,0,eliteId,day);
        objectives.retired(eliteId,false);
    }
    public boolean physicalEliteDeath(Region home, UUID eliteId, long day) {
        Colony c = colonies.get(home); Elite elite = elites.get(home);
        if (c == null || day != c.lastDay || elite == null || !elite.alive() || !elite.id.equals(eliteId) || !projectedElite(home)) return false;
        elites.put(home,elite.fall(day)); objectives.retired(eliteId,true); return true;
    }
    private boolean projectedElite(Region home) { return presences.lease(home).filter(l -> l.role() == MonsterPresences.Role.EXCEPTIONAL).isPresent(); }
    /** Native core death costs exactly the one existing leader. All other home inhabitants escape alive. */
    void collapseSettlement(Region home,long day) {
        Colony c = colonies.get(home);
        if (c == null || c.extinct() || day != c.lastDay()) return;
        int survivors = c.workers + c.guards + c.young;
        Elite elite = elites.get(home);
        campaigns.disperse(this,home,survivors,Math.max(0,c.stock-24),activeElite(home) ? elite.id : null,day);
        colonies.put(home,new Colony(c.id,c.region,c.species,c.founded,c.lastDay,0,0,0,0,0,c.habitat,c.development));
        if(elite!=null&&elite.alive())objectives.homeLost(elite.id,projectedElite(home));
    }
    public boolean damageSettlement(Region home, UUID id, int amount, long day) { return campaigns.damage(this,home,id,amount,day); }
    public double settlementIntegrity(Region home) { return campaigns.integrity(home); }
    public boolean damageSettlementFraction(Region home, UUID id, double amount, long day) { return campaigns.damageFraction(this,home,id,amount,day); }
    public boolean surveyHabitat(Region home, Habitat habitat, int fertility, long day) { return campaigns.survey(this,home,habitat,fertility,day); }
    public boolean occupied(Region home) { return expeditions.occupier(home).isPresent(); }
    public boolean factionsHostile(Region first, Region second) {
        Colony a = colonies.get(first), b = colonies.get(second);
        return a != null && b != null && !a.extinct() && !b.extinct() && !first.equals(second)
                && MonsterExpeditions.raidHostile(this,a,b);
    }
    /** A native lethal callback may credit remains only while settling its exact victim lease once. */
    public boolean settleDefeatedPresence(Region home, UUID id, Region killerHome) {
        boolean hostile = killerHome != null && factionsHostile(killerHome,home);
        if (!presences.settle(this,home,id,false)) return false;
        if (hostile) campaigns.casualties(this,killerHome,1);
        return true;
    }
    public UUID controller(Region home) {
        Region occupiedBy = expeditions.occupier(home).orElse(home);
        return strategy(occupiedBy).orElseThrow().faction();
    }
    public int totalRegionPopulation(Region home) {
        Colony c = colonies.get(home); return c == null ? 0 : c.population() + reservedGuardSlots(home);
    }
    public long completedDay() { return completedDay; }
    public Optional<Colony> colony(Region region) { return Optional.ofNullable(colonies.get(region)); }
    public List<Colony> colonies() { return List.copyOf(colonies.values()); }
    public Optional<Strategy> strategy(Region region) { return Optional.ofNullable(strategies.get(region)); }
    public Optional<MonsterExpeditions.Mission> expedition(Region home) { return expeditions.mission(home); }
    public Optional<MonsterDiplomacy.Relation> relation(UUID first, UUID second) { return diplomacy.relation(first, second); }
    public int factionRelations() { return diplomacy.size(); }
    public List<MonsterDiplomacy.Relation> relationsFor(UUID faction) { return diplomacy.forFaction(faction); }
    public int travelingGuards() { return expeditions.traveling(); }
    public int physicalGuards() { return presences.size(); }
    public List<MonsterPresences.Sighting> knownSightings() { return presences.sightings(); }
    public boolean observePresence(Region home, UUID id, int x, int z) { return presences.observe(this, home, id, x, z); }
    public float presenceHealth(Region home) { return presences.health(home); }
    public Optional<MonsterPresences.Vitals> presenceVitals(Region home) { return presences.vitals(home); }
    public boolean updatePresenceHealth(Region home, UUID id, float ratio) { return presences.updateHealth(this,home,id,ratio); }
    public Optional<MonsterPresences.Lease> presence(Region home) { return presences.lease(home); }
    public Optional<MonsterPresences.Lease> reservePresence(Region home) { return presences.reserve(this, home); }
    public boolean cancelPresence(Region home, UUID id) { return presences.cancel(this,home,id); }
    public boolean settlePresence(Region home, UUID id, boolean survived) { return presences.settle(this, home, id, survived); }
    /** Native representatives are deliberately unsaved; only on a new server session return surviving leases. */
    public int recoverPresences() { return presences.recover(this); }
    int reservedGuardSlots(Region home) { return expeditions.away(home) + (presences.lease(home).isPresent() ? 1 : 0); }
    public Optional<MonsterExpeditions.Mission> lastRaid(Region home) { return expeditions.lastRaid(home); }
    /** Internal transaction helper: ordinary guards and finite supplies only. */
    void adjustExpeditionRoster(Region region, int guards, int stock) {
        Colony c = colonies.get(region);
        if (c == null || c.extinct() || c.guards + guards < (activeElite(region) ? 1 : 0))
            throw new IllegalStateException("Invalid expedition roster transfer");
        colonies.put(region, new Colony(c.id, c.region, c.species, c.founded, c.lastDay, c.leaders,
                c.workers, c.guards + guards, c.young, c.stock + stock, c.habitat, c.development));
    }
    void recruitFromRemains(Region region, int cost) {
        Colony c = colonies.get(region);
        if (c == null || c.extinct() || c.stock < cost || c.population() + reservedGuardSlots(region) >= c.species.capacity)
            throw new IllegalStateException("Invalid finite recruitment");
        colonies.put(region,new Colony(c.id,c.region,c.species,c.founded,c.lastDay,c.leaders,
                c.workers,c.guards,c.young + 1,c.stock - cost,c.habitat,c.development));
    }
    /** Raid defense is resolved only after both regions have committed their daily ecology. */
    void raidGuardLoss(Region region, long day, UUID attacker) {
        Colony c = colonies.get(region);
        if (c == null || c.lastDay != day || c.guards <= 0) throw new IllegalStateException("Invalid raid defender");
        observeGuardLoss(c, 1, day, attacker);
        colonies.put(region, new Colony(c.id, c.region, c.species, c.founded, c.lastDay, c.leaders,
                c.workers, c.guards - 1, c.young, c.stock, c.habitat, c.development));
    }
    int raidDisruptStock(Region region, int maximum) {
        Colony c = colonies.get(region);
        int removed = Math.min(maximum, c.stock);
        colonies.put(region, withStock(c, c.stock - removed)); return removed;
    }
    void raidAlert(Region region, int increase) {
        Strategy memory = strategies.get(region);
        strategies.put(region, new Strategy(memory.faction, Math.min(100, memory.alert + increase),
                memory.contacts, memory.losses, memory.lastContactDay, memory.lastRival));
    }
    public Optional<Elite> elite(Region region) { return Optional.ofNullable(elites.get(region)); }
    public List<Elite> eliteHistory(Region region) {
        var result = new ArrayList<>(predecessors.getOrDefault(region, List.of()));
        Elite latest = elites.get(region); if (latest != null) result.add(latest);
        return List.copyOf(result);
    }
    public long livingElites() { return elites.values().stream().filter(Elite::alive).count(); }
    public Castes castes(Region region) {
        Colony c = Objects.requireNonNull(colonies.get(region), "Unknown colony");
        int exceptional = activeElite(region) ? 1 : 0;
        int ordinary = c.guards - exceptional;
        if (ordinary < 0) throw new IllegalStateException("Exceptional guard missing from population");
        int scoutDivisor = switch (c.species) {
            case INSECTOID, GOBLIN, BEAST -> 3; case ORC, FUNGAL -> 4;
            case UNDEAD, DRAGON, DEMON -> 6;
        };
        int scouts = ordinary / scoutDivisor;
        int remaining = ordinary - scouts;
        int defensivePercent = strategies.get(region).alert >= 35 || preparingDefense(region,c.lastDay) ? 75 : switch (c.species) {
            case INSECTOID, UNDEAD, FUNGAL -> 65; case GOBLIN -> 50;
            case ORC, DRAGON, DEMON, BEAST -> 35;
        };
        int defenders = (remaining * defensivePercent + 99) / 100;
        return new Castes(scouts, defenders, remaining - defenders, exceptional);
    }
    private boolean activeElite(Region region) {
        Elite e = elites.get(region); return e != null && e.alive() && !campaigns.departedElite(region) && !projectedElite(region);
    }
    private int combatRating(Colony c, Strategy memory) {
        Castes roles = castes(c.region);
        int eliteValue = roles.exceptional == 0 ? 0 : elites.get(c.region).trait.combatValue;
        return roles.scouts * 2 + roles.defenders * 3 + roles.strikers * 4 + eliteValue
                + c.stage() * 2 + memory.alert / 20;
    }
    private static UUID eliteId(Colony c, long day) {
        return UUID.nameUUIDFromBytes(("hg-elite-1:" + c.id + ":" + day).getBytes(StandardCharsets.UTF_8));
    }
    private void considerElite(Region region, long day) {
        Colony c = colonies.get(region);
        Elite prior = elites.get(region);
        if (prior != null && (prior.alive() || day - prior.fallen < ELITE_SUCCESSION_DELAY
                || predecessors.getOrDefault(region, List.of()).size() + 1 >= MAX_ELITE_GENERATIONS)) return;
        if (c.extinct() || c.stage() < 3 || day - c.founded < ELITE_MIN_AGE
                || day % 7 != 0 || c.guards < 4 || c.stock < c.population() * 2 + ELITE_COST) return;
        // A seeded rare opportunity, only after actual development and sufficient reserves.
        if (Math.floorMod(Long.hashCode(seed ^ c.id.getMostSignificantBits() ^ (day * 0x9E3779B97F4A7C15L)), 12) != 0) return;
        colonies.put(region, new Colony(c.id, c.region, c.species, c.founded, c.lastDay, c.leaders,
                c.workers, c.guards, c.young, c.stock - ELITE_COST, c.habitat, c.development));
        if (prior != null) {
            var history = new ArrayList<>(predecessors.getOrDefault(region, List.of()));
            history.add(prior); predecessors.put(region, List.copyOf(history));
        }
        elites.put(region, new Elite(eliteId(c, day), eliteTrait(c.species), day, -1));
    }
    private void loseElite(Region region, long day) {
        Elite e = elites.get(region);
        if (e != null && e.alive() && !campaigns.departedElite(region) && !projectedElite(region)) {
            elites.put(region, e.fall(day));objectives.retired(e.id,true);
        }
    }
    private void observeGuardLoss(Colony before, int lost, long day, UUID opponent) {
        if (lost == 0 || !activeElite(before.region)) return;
        // The exceptional individual is one of the guards exposed to this skirmish.
        if (before.guards == 1 || Math.floorMod(Long.hashCode(seed ^ before.id.getMostSignificantBits()
                ^ opponent.getLeastSignificantBits() ^ (day * 0xC2B2AE3D27D4EB4FL)), before.guards) == 0)
            loseElite(before.region, day);
    }
    /** Abstract seed-derived habitat, not a claim about native Minecraft biome or terrain. */
    public Habitat habitat(Region region) {
        var survey = campaigns.survey(region); if (survey.isPresent()) return survey.get().habitat();
        return Habitat.values()[Math.floorMod(Long.hashCode(seed ^ ((long)region.x * 0x9E3779B97F4A7C15L) ^ ((long)region.z * 0xC2B2AE3D27D4EB4FL)), Habitat.values().length)];
    }
    public static Resource resource(Species species) {
        return switch (species) { case FUNGAL -> Resource.BIOMASS; case UNDEAD, DEMON -> Resource.ESSENCE; default -> Resource.FOOD; };
    }
    public int suitability(Region region, Species species) {
        int preference = switch (habitat(region)) {
            case VERDANT -> switch (species) { case BEAST, INSECTOID -> 125; case UNDEAD, DEMON -> 85; default -> 100; };
            case OPEN -> switch (species) { case GOBLIN, ORC -> 125; default -> 100; };
            case ROCKY -> switch (species) { case DRAGON, ORC -> 125; case FUNGAL -> 85; default -> 100; };
            case ARID -> switch (species) { case DRAGON, DEMON -> 110; case FUNGAL, INSECTOID -> 80; default -> 90; };
            case BLIGHTED -> switch (species) { case FUNGAL, UNDEAD, DEMON -> 125; default -> 80; };
        };
        return preference * campaigns.survey(region).map(MonsterCampaigns.Survey::fertility).orElse(100) / 100;
    }
    public Summary summary() {
        int population = 0, extinct = 0;
        for (Colony c : colonies.values()) { population += c.population(); if (c.extinct()) extinct++; }
        return new Summary(colonies.size(), extinct, population + travelingGuards() + physicalGuards(), completedDay, cursor != null);
    }
    /** Explicit owner-created debug seed, not a claimed gate-break event. Regions are reserved even after extinction. */
    public Colony found(Region region, Species species, long day) {
        Objects.requireNonNull(region); Objects.requireNonNull(species);
        if (day < completedDay || (cursor != null && day == completedDay)) throw new IllegalArgumentException("World clock precedes saved simulation");
        if (colonies.size() >= MAX_COLONIES || colonies.containsKey(region)) throw new IllegalArgumentException("Region already reserved or colony limit reached");
        int workers = Math.min(6, species.capacity - 3);
        Colony c = new Colony(id(region, species), region, species, day, day, 1, workers, 2, 0,
                Math.min(24, species.stockCapacity()), species.habitatCapacity(), 0);
        colonies.put(region, c); strategies.put(region, Strategy.initial(c.id)); return c;
    }
    /** Admits only the exact number of native escapees handed off by the authenticated breach adapter. */
    public boolean admitEscape(Region region, Species species, long day, int members) {
        Objects.requireNonNull(region); Objects.requireNonNull(species);
        if (members < 1 || members > species.capacity || day < completedDay || day < 0
                || (cursor != null && day == completedDay)) return false;
        Colony c = colonies.get(region);
        if (c == null) {
            if (colonies.size() >= MAX_COLONIES) return false;
            int guards = Math.max(0,(members - 1) / 3), workers = members - 1 - guards;
            c = new Colony(id(region,species),region,species,day,day,1,workers,guards,0,
                    Math.min(species.stockCapacity(),members * 3),species.habitatCapacity(),0);
            colonies.put(region,c); strategies.put(region,Strategy.initial(c.id)); return true;
        }
        if (c.extinct() || c.species != species || c.lastDay != day || c.population() + reservedGuardSlots(region) + members > species.capacity
                || occupied(region)) return false;
        int guards = 0;
        for (int i = 0; i < members; i++) if ((c.population() + i) % 3 == 2) guards++;
        colonies.put(region,new Colony(c.id,region,species,c.founded,c.lastDay,c.leaders,c.workers + members - guards,
                c.guards + guards,c.young,Math.min(species.stockCapacity(),c.stock + members * 3),c.habitat,c.development));
        return true;
    }
    private UUID id(Region region, Species species) {
        return UUID.nameUUIDFromBytes(("hg-ecology-1:" + seed + ":" + region.x + ":" + region.z + ":" + species.name()).getBytes(StandardCharsets.UTF_8));
    }
    /** Advances whole world days in coordinate order, with a persisted cursor. Each visit or day boundary costs one work unit. */
    public int advance(long targetDay, int maxVisits) {
        if (targetDay < 0 || maxVisits < 0 || maxVisits > MAX_VISITS) throw new IllegalArgumentException("Invalid advance budget");
        if (maxVisits == 0 || targetDay <= completedDay) return 0;
        if (colonies.isEmpty()) { completedDay = targetDay; cursor = null; disasters.advance(this,completedDay); return 1; }
        int used = 0;
        while (used < maxVisits && completedDay < targetDay) {
            long day = completedDay + 1;
            Map.Entry<Region, Colony> next = cursor == null ? colonies.firstEntry() : colonies.higherEntry(cursor);
            used++;
            if (next == null) { completedDay = day; cursor = null; disasters.advance(this,completedDay); continue; }
            Colony c = next.getValue(); cursor = next.getKey();
            if (c.lastDay >= day) continue; // includes new founders and migrants created during this day
            Strategy memory = strategies.get(cursor).quiet();
            strategies.put(cursor, memory);
            Colony updated = step(c, day, suitability(c.region, c.species), memory.alert, reservedGuardSlots(cursor), campaigns.ruined(cursor) || occupied(cursor));
            colonies.put(cursor, updated);
            if (updated.guards == 0) loseElite(cursor, day);
            presences.tick(this,cursor,day);
            if (day % 7 == 0) borderContacts(cursor, day);
            expeditions.resolveIncoming(this, cursor, day);
            considerElite(cursor, day);
            expeditions.tick(this, cursor, day);
            expand(colonies.get(cursor), day);
            campaigns.tick(this,cursor,day);
            disasters.step(this,colonies.get(cursor),day);
        }
        return used;
    }
    private static Colony step(Colony c, long day, int suitability, int alert, int away, boolean disrupted) {
        if (c.lastDay != day - 1) throw new IllegalStateException("Noncontiguous colony day");
        Species s = c.species;
        int renewable = Math.max(1, s.regeneration * suitability / 100);
        int habitat = Math.min(s.habitatCapacity(), c.habitat + renewable);
        if (c.extinct()) return new Colony(c.id, c.region, s, c.founded, day, 0, 0, 0, 0, c.stock, habitat, c.development);
        int workers = c.workers, guards = c.guards, young = c.young, leaders = c.leaders, dev = c.development;
        int stock = c.stock;
        int need = leaders + workers + guards + young;
        int desiredStock = Math.min(s.stockCapacity(), need * 4 + 12);
        int foragers = workers + (workers == 0 && guards == 0 && young == 0 ? leaders : 0);
        int gathered = Math.min(habitat, Math.min(foragers * s.yield, Math.max(0, desiredStock - stock)));
        habitat -= gathered; stock += gathered;
        boolean fed = stock >= need;
        if (!fed) {
            int shortage = need - stock;
            int loss = Math.min(young, shortage); young -= loss; shortage -= loss;
            loss = Math.min(workers, shortage); workers -= loss; shortage -= loss;
            loss = Math.min(guards, shortage); guards -= loss; shortage -= loss;
            leaders -= Math.min(leaders, shortage); stock = 0;
        } else {
            stock -= need;
            int maturity = switch (s) { case FUNGAL -> 1; case INSECTOID, UNDEAD -> 2;
                case GOBLIN, BEAST -> 3; case ORC, DEMON -> 4; case DRAGON -> 8; };
            int mature = young == 0 ? 0 : (young + maturity - 1) / maturity;
            int desiredGuardRatio = alert >= 35 ? 2 : 3;
            int newGuards = (guards * desiredGuardRatio < workers && mature > 0) ? (mature + 1) / 2 : 0;
            young -= mature; guards += newGuards; workers += mature - newGuards;
            int population = leaders + workers + guards + young;
            int carryingCapacity = Math.min(s.capacity - away, renewable + habitat / 16);
            int birthCost = switch (s) { case INSECTOID -> 3; case FUNGAL -> 2; case GOBLIN, BEAST -> 4;
                case ORC -> 6; case DRAGON -> 12; case UNDEAD, DEMON -> 0; };
            int cadence = switch (s) { case DRAGON -> 7; case ORC, BEAST -> 2; default -> 1; };
            boolean breedingGroup = s == Species.FUNGAL || leaders + workers + guards >= 2;
            int births = disrupted || !breedingGroup || birthCost == 0 || day % cadence != 0 ? 0 : Math.min(s.births,
                    Math.min(Math.max(0, carryingCapacity - population), Math.max(0, stock - population) / birthCost));
            young += births; stock -= births * birthCost;
            if (stock >= population + 2 && dev < MAX_DEVELOPMENT) {
                stock -= 2; dev = Math.min(MAX_DEVELOPMENT, dev + 1 + workers / 8);
            }
        }
        return new Colony(c.id, c.region, s, c.founded, day, leaders, workers, guards, young, stock, habitat, dev);
    }
    /** Only already processed adjacent territories are eligible: each unordered pair meets once per day. */
    private void borderContacts(Region region, long day) {
        Colony current = colonies.get(region);
        if (current.extinct() || current.founded >= day || occupied(region)) return;
        for (int[] offset : new int[][] {{-1, 0}, {0, -1}}) {
            Region otherRegion;
            try { otherRegion = new Region(region.x + offset[0], region.z + offset[1]); }
            catch (IllegalArgumentException outside) { continue; }
            Colony other = colonies.get(otherRegion);
            current = colonies.get(region);
            if (other == null || other.extinct() || other.founded >= day || other.lastDay != day || occupied(otherRegion)) continue;
            Strategy a = strategies.get(region), b = strategies.get(otherRegion);
            if (a.faction.equals(b.faction)) {
                shareSupplies(current, other);
                shareGroupKnowledge(current,other,day);
                continue;
            }
            boolean scarcity = current.stock < current.population() * 2 || other.stock < other.population() * 2;
            if (MonsterDiplomacy.negotiable(current.species, other.species)) {
                var relation = diplomacy.meet(this, current, other, day);
                if (relation == null || relation.stance() != MonsterDiplomacy.Stance.HOSTILE || !scarcity) continue;
                current = colonies.get(region); other = colonies.get(otherRegion);
            } else {
                if (current.species == other.species) continue;
                if (!inherentlyHostile(current.species, other.species) && !scarcity) continue;
            }
            // A contact is a warning; an armed skirmish needs both sides to commit actual guards and supplies.
            boolean clash = current.guards > 0 && other.guards > 0 && current.stock >= 2 && other.stock >= 2;
            int lossA = 0, lossB = 0;
            if (clash) {
                int strengthA = combatRating(current, a);
                int strengthB = combatRating(other, b);
                int roll = Math.floorMod(Long.hashCode(seed ^ current.id.getLeastSignificantBits() ^ other.id.getMostSignificantBits() ^ day), strengthA + strengthB);
                if (roll < strengthA) lossB = 1; else lossA = 1;
                observeGuardLoss(current, lossA, day, other.id);
                observeGuardLoss(other, lossB, day, current.id);
                colonies.put(region, skirmish(current, lossA));
                colonies.put(otherRegion, skirmish(other, lossB));
                campaigns.casualties(this,region,lossB); campaigns.casualties(this,otherRegion,lossA);
            }
            strategies.put(region, a.contact(b.faction, day, lossA));
            strategies.put(otherRegion, b.contact(a.faction, day, lossB));
            if (clash) { recordBorderKnowledge(current,other,day,lossA);recordBorderKnowledge(other,current,day,lossB); }
        }
    }
    /** One weekly contact can transfer surplus, never create it; no transfer from a starving ally. */
    int shareSupplies(Colony a, Colony b) {
        if (resource(a.species) != resource(b.species)) throw new IllegalStateException("Incompatible supplies");
        int surplusA = Math.max(0, a.stock - 3 * a.population());
        int surplusB = Math.max(0, b.stock - 3 * b.population());
        int needA = Math.max(0, 2 * a.population() - a.stock);
        int needB = Math.max(0, 2 * b.population() - b.stock);
        int aToB = Math.min(12, Math.min(surplusA, Math.min(needB, b.species.stockCapacity() - b.stock)));
        int bToA = Math.min(12, Math.min(surplusB, Math.min(needA, a.species.stockCapacity() - a.stock)));
        if (aToB == 0 && bToA == 0) return 0;
        colonies.put(a.region, withStock(a, a.stock - aToB + bToA));
        colonies.put(b.region, withStock(b, b.stock + aToB - bToA));
        return aToB + bToA;
    }
    private static Colony withStock(Colony c, int stock) {
        return new Colony(c.id, c.region, c.species, c.founded, c.lastDay, c.leaders,
                c.workers, c.guards, c.young, stock, c.habitat, c.development);
    }
    static boolean inherentlyHostile(Species a, Species b) {
        return a == Species.FUNGAL || b == Species.FUNGAL || a == Species.UNDEAD || b == Species.UNDEAD;
    }
    private static Colony skirmish(Colony c, int lost) {
        return new Colony(c.id, c.region, c.species, c.founded, c.lastDay, c.leaders, c.workers,
                c.guards - lost, c.young, c.stock - 2, c.habitat, c.development);
    }
    /** Transfers existing adults and supplies, rather than generating a free army. No physical structures are created. */
    private void expand(Colony c, long day) {
        if (occupied(c.region) || campaigns.ruined(c.region) || !c.species.colonizes || c.stage() < 2 || day % 7 != 0 || c.workers < 24 || c.guards < 4
                || strategies.get(c.region).alert >= 50 || preparingDefense(c.region,day)
                || c.stock < c.population() * 2 + 18 || colonies.size() >= MAX_COLONIES) return;
        int[][] offsets = {{1,0},{0,1},{-1,0},{0,-1}};
        int start = Math.floorMod(Long.hashCode(seed ^ c.id.getLeastSignificantBits() ^ day), 4);
        for (int i = 0; i < 4; i++) {
            int[] offset = offsets[i];
            try {
                Region candidate = new Region(c.region.x + offset[0], c.region.z + offset[1]);
                if (expeditions.recentlyScoutedEmpty(c.region, candidate, day)) { start = i; break; }
            } catch (IllegalArgumentException outside) { /* world edge */ }
        }
        for (int i = 0; i < 4; i++) {
            int[] offset = offsets[(start + i) % 4];
            Region target;
            try { target = new Region(c.region.x + offset[0], c.region.z + offset[1]); }
            catch (IllegalArgumentException outside) { continue; }
            if (colonies.containsKey(target) || suitability(target, c.species) < 85) continue;
            Colony parent = new Colony(c.id, c.region, c.species, c.founded, day, c.leaders,
                    c.workers - 7, c.guards - 2, c.young, c.stock - 18, c.habitat, c.development);
            Colony child = new Colony(id(target, c.species), target, c.species, day, day, 1, 6, 2, 0, 18,
                    c.species.habitatCapacity(), 0);
            colonies.put(c.region, parent); colonies.put(target, child);
            strategies.put(target, Strategy.initial(strategies.get(c.region).faction));
            disasters.step(this,child,day); return;
        }
    }
    /** Strict bounded binary checkpoint; no Java object deserialization. */
    public byte[] encode() {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (DataOutputStream out = new DataOutputStream(bytes)) {
                out.writeInt(SCHEMA); out.writeLong(seed); out.writeLong(completedDay); out.writeBoolean(cursor != null);
                if (cursor != null) writeRegion(out, cursor);
                out.writeInt(colonies.size());
                for (Colony c : colonies.values()) {
                    writeRegion(out, c.region); out.writeUTF(c.species.name());
                    out.writeLong(c.id.getMostSignificantBits()); out.writeLong(c.id.getLeastSignificantBits());
                    out.writeLong(c.founded); out.writeLong(c.lastDay);
                    out.writeInt(c.leaders); out.writeInt(c.workers); out.writeInt(c.guards); out.writeInt(c.young);
                    out.writeInt(c.stock); out.writeInt(c.habitat); out.writeInt(c.development);
                    Strategy memory = strategies.get(c.region);
                    writeUuid(out, memory.faction); out.writeInt(memory.alert); out.writeLong(memory.contacts);
                    out.writeLong(memory.losses); out.writeLong(memory.lastContactDay);
                    out.writeBoolean(memory.lastRival != null);
                    if (memory.lastRival != null) writeUuid(out, memory.lastRival);
                    List<Elite> history = eliteHistory(c.region);
                    out.writeByte(history.size());
                    for (Elite elite : history) {
                        writeUuid(out, elite.id); out.writeUTF(elite.trait.name());
                        out.writeLong(elite.emerged); out.writeLong(elite.fallen);
                    }
                }
                expeditions.write(out);
                diplomacy.write(out);
                presences.write(out);
                campaigns.write(out);
                disasters.write(out);
                intelligence.write(out);
                objectives.write(out);
            }
            byte[] result = bytes.toByteArray();
            if (result.length > MAX_BYTES) throw new IllegalStateException("Ecology checkpoint too large");
            return result;
        } catch (IOException impossible) { throw new UncheckedIOException(impossible); }
    }
    public static MonsterSocietyState decode(byte[] bytes) {
        Objects.requireNonNull(bytes);
        if (bytes.length > MAX_BYTES) throw new IllegalArgumentException("Ecology checkpoint too large");
        // The accepted ecology and the isolated intelligence candidate each used schema 10
        // for different append-only ledgers. Decode both complete bounded formats in fresh
        // owners; do not erase one ledger or reinterpret an ambiguous nonempty checkpoint.
        if (bytes.length >= Integer.BYTES && java.nio.ByteBuffer.wrap(bytes).getInt() == 10) {
            MonsterSocietyState objectives = null, intelligence = null;
            IllegalArgumentException originalFailure = null;
            try { objectives = decode(bytes, false); }
            catch (IllegalArgumentException malformed) { originalFailure = malformed; }
            try { intelligence = decode(bytes, true); }
            catch (IllegalArgumentException malformed) {
                if (originalFailure != null) originalFailure.addSuppressed(malformed);
            }
            if (objectives != null && intelligence != null
                    && !Arrays.equals(objectives.encode(), intelligence.encode()))
                throw new IllegalArgumentException("Ambiguous legacy ecology checkpoint");
            if (objectives != null) return objectives;
            if (intelligence != null) return intelligence;
            throw originalFailure;
        }
        return decode(bytes, false);
    }
    private static MonsterSocietyState decode(byte[] bytes, boolean legacyIntelligence) {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            int schema = in.readInt();
            if (schema < 1 || schema > SCHEMA) throw new IllegalArgumentException("Unknown ecology schema");
            MonsterSocietyState state = new MonsterSocietyState(in.readLong(), in.readLong());
            int marker = in.readUnsignedByte(); if (marker > 1) throw new IllegalArgumentException("Invalid cursor marker");
            state.cursor = marker == 1 ? readRegion(in) : null;
            int count = in.readInt(); if (count < 0 || count > MAX_COLONIES) throw new IllegalArgumentException("Invalid colony count");
            for (int i = 0; i < count; i++) {
                Region region = readRegion(in); Species s = Species.valueOf(in.readUTF());
                UUID uuid = new UUID(in.readLong(), in.readLong());
                Colony c = new Colony(uuid, region, s, in.readLong(), in.readLong(), in.readInt(), in.readInt(),
                        in.readInt(), in.readInt(), in.readInt(), in.readInt(), in.readInt());
                long expectedDay = state.completedDay;
                if (state.cursor != null && region.compareTo(state.cursor) <= 0) expectedDay = Math.addExact(expectedDay, 1);
                if (!uuid.equals(state.id(region, s)) || c.lastDay != Math.max(c.founded, expectedDay)
                        || state.colonies.putIfAbsent(region, c) != null) throw new IllegalArgumentException("Invalid colony identity or checkpoint");
                Strategy memory = Strategy.initial(c.id);
                if (schema >= 2) {
                    UUID faction = readUuid(in); int alert = in.readInt(); long contacts = in.readLong();
                    long losses = in.readLong(), lastContact = in.readLong(); int rivalMarker = in.readUnsignedByte();
                    if (rivalMarker > 1) throw new IllegalArgumentException("Invalid rival marker");
                    memory = new Strategy(faction, alert, contacts, losses, lastContact, rivalMarker == 1 ? readUuid(in) : null);
                }
                if (memory.contacts > 0 && (memory.lastContactDay <= c.founded || memory.lastContactDay > c.lastDay))
                    throw new IllegalArgumentException("Invalid border contact day");
                state.strategies.put(region, memory);
                if (schema >= 3) {
                    int eliteCount = in.readUnsignedByte();
                    if (eliteCount > (schema == 3 ? 1 : MAX_ELITE_GENERATIONS)) throw new IllegalArgumentException("Invalid elite count");
                    List<Elite> history = new ArrayList<>(eliteCount);
                    Elite prior = null;
                    for (int index = 0; index < eliteCount; index++) {
                        Elite elite = new Elite(readUuid(in), EliteTrait.valueOf(in.readUTF()), in.readLong(), in.readLong());
                        if (elite.trait != eliteTrait(s) || !elite.id.equals(eliteId(c, elite.emerged))
                                || elite.emerged < c.founded || elite.emerged - c.founded < ELITE_MIN_AGE
                                || elite.emerged % 7 != 0 || elite.emerged > c.lastDay || elite.fallen > c.lastDay
                                || c.stage() < 3 || (elite.alive() && ((schema < 9 && c.guards == 0) || index + 1 != eliteCount))
                                || (prior != null && (prior.alive() || elite.emerged - prior.fallen < ELITE_SUCCESSION_DELAY)))
                            throw new IllegalArgumentException("Invalid elite ownership or chronology");
                        history.add(elite); prior = elite;
                    }
                    if (!history.isEmpty()) {
                        state.elites.put(region, history.getLast());
                        if (history.size() > 1) state.predecessors.put(region, List.copyOf(history.subList(0, history.size() - 1)));
                    }
                }
            }
            if (state.cursor != null && (!state.colonies.containsKey(state.cursor) || state.completedDay == Long.MAX_VALUE))
                throw new IllegalArgumentException("Invalid cursor");
            Map<UUID, Colony> identities = new HashMap<>();
            for (Colony c : state.colonies.values()) identities.put(c.id, c);
            for (Colony c : state.colonies.values()) {
                Strategy memory = state.strategies.get(c.region);
                Colony founder = identities.get(memory.faction);
                if (founder == null || founder.species != c.species || founder.founded > c.founded
                        || !state.strategies.get(founder.region).faction.equals(founder.id))
                    throw new IllegalArgumentException("Invalid colony lineage");
                if (memory.lastRival != null) {
                    Colony rival = identities.get(memory.lastRival);
                    if (rival == null || (schema < 9 && rival.species == c.species) || rival.founded >= memory.lastContactDay
                            || !state.strategies.get(rival.region).faction.equals(rival.id))
                        throw new IllegalArgumentException("Invalid rival lineage");
                }
            }
            if (schema >= 5) state.expeditions.read(in, state, schema);
            if (schema >= 7) state.diplomacy.read(in, state, identities, state.cursor == null ? state.completedDay : Math.addExact(state.completedDay, 1));
            if (schema >= 8) state.presences.read(in, state, schema);
            if (schema >= 9) {
                state.campaigns.read(in,state);
                state.disasters = MonsterDisasters.read(in,state);
            }
            if (schema >= 11 || schema == 10 && legacyIntelligence) {
                Map<UUID,Long> colonyDays=new HashMap<>();
                for (Colony c:state.colonies.values()) colonyDays.put(c.id,c.lastDay);
                state.intelligence.read(in,colonyDays,schema<12);
            }
            if (schema >= 11 || schema == 10 && !legacyIntelligence) state.objectives.read(in,state);
            for (Colony c : state.colonies.values()) {
                Elite elite = state.elites.get(c.region);
                if (elite != null && elite.alive() && c.guards == 0 && !state.campaigns.departedElite(c.region) && !state.projectedElite(c.region))
                    throw new IllegalArgumentException("Living exceptional guard missing from home or diaspora");
            }
            if (in.read() != -1) throw new IllegalArgumentException("Trailing ecology bytes");
            return state;
        } catch (IOException | ArithmeticException malformed) { throw new IllegalArgumentException("Unreadable ecology checkpoint", malformed); }
    }
    private static void writeUuid(DataOutputStream out, UUID id) throws IOException {
        out.writeLong(id.getMostSignificantBits()); out.writeLong(id.getLeastSignificantBits());
    }
    private static UUID readUuid(DataInputStream in) throws IOException { return new UUID(in.readLong(), in.readLong()); }
    private static void writeRegion(DataOutputStream out, Region region) throws IOException { out.writeInt(region.x); out.writeInt(region.z); }
    private static Region readRegion(DataInputStream in) throws IOException { return new Region(in.readInt(), in.readInt()); }
}
