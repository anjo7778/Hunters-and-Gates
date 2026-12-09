package com.huntersandgates.monster;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.huntersandgates.monster.MonsterSocietyState.*;

/** Dependency-free scenario assertions for conserved conquest, native census and living-core collapse. */
public final class MonsterCampaignAssertions {
    private static final Region HOME = new Region(0,0), TARGET = new Region(1,0);
    private static void check(boolean value,String message) { if (!value) throw new AssertionError(message); }
    private static void rejects(Runnable work) { try { work.run(); throw new AssertionError("Expected rejection"); } catch (IllegalArgumentException expected) { } }
    private static MonsterSocietyState run(MonsterSocietyState state,long target,int budget,boolean reload) {
        int calls = 0;
        while (state.completedDay() < target) {
            check(state.advance(target,budget) > 0,"No bounded progress");
            if (reload) state = MonsterSocietyState.decode(state.encode());
            check(++calls < 2_000_000,"Unbounded simulation");
        }
        return state;
    }
    public static void exactNativeCensus() {
        var state = new MonsterSocietyState(5,0);
        check(!state.admitEscape(HOME,Species.UNDEAD,0,0),"No empty or negative admission");
        check(state.admitEscape(HOME,Species.UNDEAD,0,1),"One confirmed native survivor is admitted");
        var first = state.colony(HOME).orElseThrow();
        check(first.population() == 1 && first.leaders() == 1 && first.workers() == 0 && first.guards() == 0 && first.stock() == 3,
                "One native entity cannot become a free nine-monster founder");
        check(state.admitEscape(HOME,Species.UNDEAD,0,2) && state.summary().population() == 3,"Later escapees add only the actual count");
        check(!state.admitEscape(HOME,Species.ORC,0,1),"One region cannot silently replace its species");
        var lease = state.reservePresence(HOME).orElseThrow();
        check(state.totalRegionPopulation(HOME) == 3,"Physical survivor counted once");
        check(state.admitEscape(HOME,Species.UNDEAD,0,Species.UNDEAD.capacity - 3),"Capacity admits precisely the remaining slots");
        check(!state.admitEscape(HOME,Species.UNDEAD,0,1),"Reserved physical slots prevent census overflow");
        check(state.cancelPresence(HOME,lease.id()) && state.totalRegionPopulation(HOME) == Species.UNDEAD.capacity,"Rejected materialization returns the same census");
        check(Arrays.equals(state.encode(),MonsterSocietyState.decode(state.encode()).encode()),"Exact census checkpoint");
        var lone = new MonsterSocietyState(9,0); check(lone.admitEscape(HOME,Species.GOBLIN,0,1),"Single biological escapee admitted");
        lone = run(lone,14,1,true);
        check(lone.summary().population() == 1 && lone.colony(HOME).orElseThrow().stock() > 0,
                "Lone survivor can forage but cannot fabricate a biological breeding partner");
    }
    public static void occupationAndWithdrawal() {
        var state = raidFixture(4,Species.UNDEAD,Species.DEMON,0);
        var source = state.colony(HOME).orElseThrow(); var target = state.colony(TARGET).orElseThrow();
        int before = state.summary().population();
        state = run(state,46,1,true);
        var occupation = state.expedition(HOME).orElseThrow();
        check(occupation.status() == MonsterExpeditions.Status.OCCUPYING && occupation.raidOutcome() == MonsterExpeditions.RaidOutcome.CONQUERED,
                "Fresh intelligence and real undefended raid establish occupation");
        check(state.controller(TARGET).equals(source.id()) && !state.controller(TARGET).equals(target.id()),"Territorial control changes");
        check(state.strategy(TARGET).orElseThrow().faction().equals(target.id()),"Conquest preserves original inhabitants and lineage");
        check(state.colony(TARGET).orElseThrow().population() == target.population() && state.summary().population() == before,
                "Conquest does not fabricate civilian deaths or a free garrison");
        check(state.colony(HOME).orElseThrow().guards() == source.guards()-4 && state.travelingGuards() == 4,
                "The actual four raiders stay away as the garrison");
        var fast = MonsterSocietyState.decode(state.encode());
        state = run(state,48,1,true); fast = run(fast,48,32,false);
        check(Arrays.equals(state.encode(),fast.encode()),"Occupation feeding and decisions survive arbitrary interruption");
        check(state.campaign(HOME).orElseThrow().objective() == MonsterCampaigns.Objective.OCCUPY,"Persistent strategic objective describes real commitment");
        var core = state.settlement(HOME).orElseThrow();
        int accounted = state.summary().population() + state.dispersedSurvivors();
        check(state.damageSettlement(HOME,core.id(),core.maxIntegrity(),48),"Actual living core can be killed");
        check(state.summary().population()+state.dispersedSurvivors() == accounted-1,"Core death kills exactly one leader; surviving inhabitants escape");
        check(state.travelingGuards() == 4,"Outstanding garrison is not killed or returned by core destruction");
        state = run(state,50,1,true);
        check(state.expedition(HOME).orElseThrow().status() == MonsterExpeditions.Status.DISPERSED && state.travelingGuards() == 0,
                "A garrison withdraws and then disperses when its home is gone");
        check(!state.occupied(TARGET) && state.controller(TARGET).equals(target.id()),"Withdrawal restores native territorial control");
        check(state.summary().population()+state.dispersedSurvivors() == accounted-1,"Withdrawal survivors are retained as departures, not invented deaths");
        check(state.lastRaid(HOME).orElseThrow().raidOutcome() == MonsterExpeditions.RaidOutcome.CONQUERED,"Completed campaign history retains conquest");
    }
    public static void finiteRecruitment() {
        MonsterSocietyState fought = null;
        for (int seed = 0; seed < 128 && fought == null; seed++) {
            var candidate = run(raidFixture(seed,Species.UNDEAD,Species.DEMON,1),46,32,false);
            var raid = candidate.expedition(HOME).orElseThrow();
            if (raid.raidOutcome() == MonsterExpeditions.RaidOutcome.CONQUERED && raid.defenderLosses() == 1) fought = candidate;
        }
        check(fought != null,"Actual raid can earn finite remains");
        var remains = fought.campaigns().recruitment(HOME);
        check(remains.remains() == 1 && remains.gathered() == 1 && remains.recruited() == 0,"Only the confirmed opposing casualty contributes remains");
        fought = run(fought,48,1,true); int before = fought.summary().population();
        fought = run(fought,49,1,true);
        check(fought.campaigns().recruitment(HOME).remains() == 0 && fought.campaigns().recruitment(HOME).recruited() == 1,
                "An undead recruit spends the finite enemy remains");
        check(fought.summary().population() == before+1 && fought.colony(HOME).orElseThrow().young() == 1,
                "Recruitment creates one paid juvenile after the recorded casualty, not an unlimited army");
        int after = fought.summary().population();
        fought = run(fought,55,1,true);
        check(fought.summary().population() == after && fought.campaigns().recruitment(HOME).recruited() == 1,"No more remains means no repeated recruitment");
        var untouched = new MonsterSocietyState(4,0); untouched.found(HOME,Species.UNDEAD,0);
        untouched = run(untouched,55,1,true);
        check(untouched.summary().population() == 9 && untouched.campaigns().recruitment(HOME).gathered() == 0,"Undead without actual hostile kills cannot reproduce");
    }
    public static void coreSurvivorsAndExceptionalIdentity() {
        var state = new MonsterSocietyState(0,0); state.found(HOME,Species.INSECTOID,0);
        state = run(state,120,32,false);
        Region chosen = null;
        for (var colony : state.colonies()) if (state.elite(colony.region()).filter(Elite::alive).isPresent()
                && colony.guards() >= 2 && state.settlement(colony.region()).isPresent()) { chosen = colony.region(); break; }
        check(chosen != null,"Natural exceptional individual and living core available");
        Region home = chosen; var elite = state.elite(home).orElseThrow(); var core = state.settlement(home).orElseThrow();
        var lease = state.reservePresence(home).orElseThrow(); int before = state.summary().population()+state.dispersedSurvivors();
        check(!state.damageSettlement(home,UUID.randomUUID(),core.maxIntegrity(),120),"Stale/foreign core identity cannot kill leader");
        check(state.damageSettlement(home,core.id(),core.maxIntegrity(),120),"Matching physical core loss accepted once");
        check(!state.damageSettlement(home,core.id(),1,120),"Dead core cannot debit leader twice");
        check(state.colony(home).orElseThrow().extinct() && state.summary().population()+state.dispersedSurvivors() == before-1,
                "All nonleader inhabitants survive their recorded departure");
        check(state.elite(home).orElseThrow().equals(elite) && state.castes(home).exceptional() == 0,
                "Exceptional survivor keeps its living identity while leaving local defenses");
        check(state.settlePresence(home,lease.id(),true) && !state.settlePresence(home,lease.id(),true),"Surviving detached guard disperses exactly once");
        check(state.summary().population()+state.dispersedSurvivors() == before-1,"No lost survivor or restored extinct home");
        var persisted = MonsterSocietyState.decode(state.encode());
        check(persisted.campaigns().diaspora().stream().anyMatch(d -> elite.id().equals(d.exceptionalSurvivor())),"Living exceptional departure persisted");
        persisted = run(persisted,127,1,true);
        check(persisted.elite(home).orElseThrow().alive() && persisted.colony(home).orElseThrow().extinct(),"Later ecology neither kills a departed elite nor resurrects the core");
        check(!persisted.admitEscape(home,Species.INSECTOID,127,1),"Reserved extinct region cannot silently resurrect original lineage");
    }
    public static void fractionalCoreDamage() {
        var state = new MonsterSocietyState(5,0); state.found(HOME,Species.UNDEAD,0);
        state = run(state,28,1,true); var core = state.settlement(HOME).orElseThrow();
        double full = state.settlementIntegrity(HOME);
        for (int hit = 0; hit < 100; hit++) {
            check(state.damageSettlementFraction(HOME,core.id(),.012,28),"Accepted native hit accumulates fractional damage");
            state = MonsterSocietyState.decode(state.encode());
        }
        check(Math.abs(state.settlementIntegrity(HOME)-(full-1.2))<1E-9,
                "One hundred tiny native hits cost1.2 integrity, not100 rounded units");
        check(state.damageSettlement(HOME,core.id(),1,28) && Math.abs(state.settlementIntegrity(HOME)-(full-2.2))<1E-9,
                "Integer hits preserve the already saved fractional wound");
        check(!state.damageSettlementFraction(HOME,UUID.randomUUID(),1,28)
                && !state.damageSettlementFraction(HOME,core.id(),Double.NaN,28),"Invalid source and nonfinite damage cannot mutate core");
        state = run(state,29,1,true);
        check(state.settlementIntegrity(HOME) == full,"Paid repair includes the fractional remainder and clamps at full health");
        check(state.damageSettlementFraction(HOME,core.id(),.5,29),"Sub-unit wound saved");
        byte[] invalid = state.encode();
        int index = indexOf(invalid,java.nio.ByteBuffer.allocate(8).putDouble(.5).array());
        check(index>=0,"Fractional health is encoded");
        java.nio.ByteBuffer.wrap(invalid).putDouble(index,Double.NaN); rejects(() -> MonsterSocietyState.decode(invalid));
        int accounted = state.summary().population()+state.dispersedSurvivors();
        check(state.damageSettlementFraction(HOME,core.id(),state.settlementIntegrity(HOME),29),"Exact remaining native health kills the real leader");
        check(state.settlementIntegrity(HOME) == 0 && state.summary().population()+state.dispersedSurvivors() == accounted-1,
                "Fractional lethal settlement still conserves every nonleader survivor");
        check(!state.damageSettlementFraction(HOME,core.id(),1,29),"Lethal fractional callback cannot replay");
        MonsterSocietyState.decode(state.encode());
    }
    public static void projectedExceptionalIdentity() {
        try {
            var seed = new MonsterSocietyState(3,0); var c = seed.found(HOME,Species.UNDEAD,0);
            UUID eliteId = UUID.nameUUIDFromBytes(("hg-elite-1:"+c.id()+":56").getBytes(StandardCharsets.UTF_8));
            var bytes = new ByteArrayOutputStream();
            try (var out = new DataOutputStream(bytes)) {
                out.writeInt(4);out.writeLong(3);out.writeLong(62);out.writeBoolean(false);out.writeInt(1);
                out.writeInt(0);out.writeInt(0);out.writeUTF(c.species().name());out.writeLong(c.id().getMostSignificantBits());out.writeLong(c.id().getLeastSignificantBits());
                out.writeLong(0);out.writeLong(62);out.writeInt(1);out.writeInt(16);out.writeInt(1);out.writeInt(0);out.writeInt(200);out.writeInt(512);out.writeInt(120);
                out.writeLong(c.id().getMostSignificantBits());out.writeLong(c.id().getLeastSignificantBits());out.writeInt(0);out.writeLong(0);out.writeLong(0);out.writeLong(-1);out.writeBoolean(false);
                out.writeByte(1);out.writeLong(eliteId.getMostSignificantBits());out.writeLong(eliteId.getLeastSignificantBits());out.writeUTF(EliteTrait.DEATH_WARDEN.name());out.writeLong(56);out.writeLong(-1);
            }
            var state = MonsterSocietyState.decode(bytes.toByteArray()); int before = state.summary().population();
            var projection = state.reservePresence(HOME).orElseThrow();
            check(projection.role() == MonsterPresences.Role.EXCEPTIONAL && state.presenceVitals(HOME).orElseThrow().individualId().equals(eliteId),
                    "Physical exceptional uses the actual earned identity");
            check(state.colony(HOME).orElseThrow().guards() == 0 && state.castes(HOME).exceptional() == 0 && state.livingElites() == 1,
                    "Projected exceptional is neither a home defender nor dead");
            check(state.updatePresenceHealth(HOME,projection.id(),.37F),"Actual exceptional wound persisted");
            state = run(state,69,1,true);
            check(state.elite(HOME).orElseThrow().alive() && state.summary().population() == before,
                    "Home daily update cannot kill its physically absent last guard");
            check(state.settlePresence(HOME,projection.id(),true) && state.castes(HOME).exceptional() == 1,"Survivor returns its actual exceptional slot");
            var second = state.reservePresence(HOME).orElseThrow();
            check(!second.id().equals(projection.id()) && state.presenceVitals(HOME).orElseThrow().individualId().equals(eliteId)
                    && Math.abs(state.presenceHealth(HOME)-.37F)<.002F,"New lease keeps same exceptional individual and wounds");
            check(!state.settlePresence(HOME,projection.id(),false),"Stale callback cannot kill a renewed exceptional lease");
            check(state.settlePresence(HOME,second.id(),false) && !state.settlePresence(HOME,second.id(),false),"Actual exceptional death debited exactly once");
            check(!state.elite(HOME).orElseThrow().alive() && state.elite(HOME).orElseThrow().fallen() == 69
                    && state.summary().population() == before-1 && state.livingElites() == 0,"Exceptional historical death and roster agree");
            state = MonsterSocietyState.decode(state.encode());
            check(state.recoverPresences() == 0 && state.elite(HOME).orElseThrow().fallen() == 69,"Rejoin cannot resurrect the exceptional casualty");
        } catch(IOException impossible) { throw new UncheckedIOException(impossible); }
    }
    public static void sameSpeciesDiplomacy() {
        var base = new MonsterSocietyState(2,0); var a = base.found(HOME,Species.ORC,0); var b = base.found(TARGET,Species.ORC,0);
        try {
            var bytes = new ByteArrayOutputStream();
            try (var out = new DataOutputStream(bytes)) {
                out.writeInt(4); out.writeLong(2); out.writeLong(44); out.writeBoolean(false); out.writeInt(2);
                colony(out,a,6,17,24); colony(out,b,6,17,24);
            }
            var state = run(MonsterSocietyState.decode(bytes.toByteArray()),63,1,true);
            var relation = state.relation(a.id(),b.id()).orElseThrow();
            check(relation.stance() == MonsterDiplomacy.Stance.HOSTILE && relation.meetings() == 3,
                    "Independent orc tribes can develop conflict from sustained actual scarcity");
            check(state.strategy(HOME).orElseThrow().lastRival().equals(b.id()) && state.strategy(TARGET).orElseThrow().lastRival().equals(a.id()),
                    "Same-species conflict preserves distinct faction identities and memory");
            check(state.strategy(HOME).orElseThrow().losses()+state.strategy(TARGET).orElseThrow().losses() == 1,
                    "No species-wide hive or free casualties replace the actual local skirmish");
            check(MonsterDiplomacy.negotiable(Species.DRAGON,Species.DEMON) && !MonsterDiplomacy.negotiable(Species.FUNGAL,Species.ORC),
                    "Negotiation is a species policy, not a forced global alliance");
        } catch(IOException impossible) { throw new UncheckedIOException(impossible); }
    }
    public static void terrainAndCodecBounds() {
        var fertile = new MonsterSocietyState(19,0); fertile.found(HOME,Species.INSECTOID,0);
        var poor = MonsterSocietyState.decode(fertile.encode());
        check(fertile.surveyHabitat(HOME,Habitat.VERDANT,150,0) && poor.surveyHabitat(HOME,Habitat.ARID,50,0),"Actual native surveys accepted");
        check(fertile.habitat(HOME) == Habitat.VERDANT && poor.habitat(HOME) == Habitat.ARID,"Saved terrain evidence replaces seeded fallback");
        check(fertile.suitability(HOME,Species.INSECTOID) > poor.suitability(HOME,Species.INSECTOID),"Measured fertility changes renewable carrying capacity");
        fertile = run(fertile,28,1,true); poor = run(poor,28,1,true);
        check(fertile.summary().population() > poor.summary().population(),"Species growth responds to surveyed habitat");
        var state = fertile;
        rejects(() -> state.surveyHabitat(HOME,Habitat.OPEN,151,state.colony(HOME).orElseThrow().lastDay()));
        var core = state.settlement(HOME).orElseThrow(); byte[] invalid = state.encode();
        byte[] uuid = java.nio.ByteBuffer.allocate(16).putLong(core.id().getMostSignificantBits()).putLong(core.id().getLeastSignificantBits()).array();
        int found = indexOf(invalid,uuid); check(found >= 0,"Settlement identity is saved"); invalid[found] ^= 1;
        rejects(() -> MonsterSocietyState.decode(invalid));
        byte[] unknown = state.encode(); unknown[3] = 13; rejects(() -> MonsterSocietyState.decode(unknown));
        rejects(() -> MonsterSocietyState.decode(Arrays.copyOf(state.encode(),state.encode().length-1)));
        check(state.encode().length <= MAX_BYTES,"Bounded full checkpoint");
    }
    private static int indexOf(byte[] bytes,byte[] pattern) { outer: for (int i=0;i<=bytes.length-pattern.length;i++) { for(int j=0;j<pattern.length;j++) if(bytes[i+j]!=pattern[j])continue outer; return i; } return -1; }
    /** An old-schema mature two-colony world with real prior scouting, avoiding test-only runtime roster setters. */
    private static MonsterSocietyState raidFixture(long seed,Species source,Species victim,int guards) {
        var ids = new MonsterSocietyState(seed,0); var a = ids.found(HOME,source,0); var b = ids.found(TARGET,victim,0);
        try {
            var bytes = new ByteArrayOutputStream();
            try (var out = new DataOutputStream(bytes)) {
                out.writeInt(5);out.writeLong(seed);out.writeLong(44);out.writeBoolean(false);out.writeInt(2);
                colony(out,a,24,16,240); colony(out,b,12,guards,200);
                out.writeInt(1);out.writeInt(0);out.writeInt(0);out.writeInt(1);out.writeInt(0);
                UUID id=UUID.nameUUIDFromBytes(("hg-expedition-1:"+a.id()+":1:0:SCOUT:31").getBytes(StandardCharsets.UTF_8));
                out.writeLong(id.getMostSignificantBits());out.writeLong(id.getLeastSignificantBits());
                out.writeUTF("SCOUT");out.writeUTF("SCOUTED");out.writeLong(31);out.writeLong(33);out.writeUTF("RIVAL");out.writeLong(32);
            }
            return MonsterSocietyState.decode(bytes.toByteArray());
        } catch(IOException impossible) { throw new UncheckedIOException(impossible); }
    }
    private static void colony(DataOutputStream out,Colony c,int workers,int guards,int stock) throws IOException {
        out.writeInt(c.region().x());out.writeInt(c.region().z());out.writeUTF(c.species().name());
        out.writeLong(c.id().getMostSignificantBits());out.writeLong(c.id().getLeastSignificantBits());
        out.writeLong(0);out.writeLong(44);out.writeInt(1);out.writeInt(workers);out.writeInt(guards);out.writeInt(0);
        out.writeInt(stock);out.writeInt(c.species().habitatCapacity());out.writeInt(120);
        out.writeLong(c.id().getMostSignificantBits());out.writeLong(c.id().getLeastSignificantBits());
        out.writeInt(0);out.writeLong(0);out.writeLong(0);out.writeLong(-1);out.writeBoolean(false);out.writeByte(0);
    }
    public static void main(String[] args) {
        exactNativeCensus(); occupationAndWithdrawal(); finiteRecruitment(); coreSurvivorsAndExceptionalIdentity(); fractionalCoreDamage(); projectedExceptionalIdentity(); sameSpeciesDiplomacy(); terrainAndCodecBounds();
        System.out.println("PASS: exact native census, conserved occupation/withdrawal, finite recruitment, living core/diaspora, exceptional identity, surveyed terrain and strict schema10");
    }
}
