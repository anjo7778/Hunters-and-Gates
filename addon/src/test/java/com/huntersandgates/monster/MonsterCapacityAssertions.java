package com.huntersandgates.monster;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import com.huntersandgates.monster.intelligence.group.ColonyIntelligence;
import static com.huntersandgates.monster.MonsterSocietyState.*;

/** Exercises simultaneous bounded ledgers, not only a typical low-history ecology save. */
public final class MonsterCapacityAssertions {
    private static UUID uuid(String value) { return UUID.nameUUIDFromBytes(value.getBytes(StandardCharsets.UTF_8)); }
    private static void writeUuid(DataOutputStream out,UUID id) throws IOException { out.writeLong(id.getMostSignificantBits());out.writeLong(id.getLeastSignificantBits()); }
    private static void check(boolean value,String message) { if (!value) throw new AssertionError(message); }
    public static void saturatedCheckpoint() {
        try {
            long seed=70; var ids=new MonsterSocietyState(seed,0); List<Colony> colonies=new ArrayList<>();
            for(int n=0;n<MAX_COLONIES;n++) colonies.add(ids.found(new Region(n,0),n%2==0?Species.GOBLIN:Species.ORC,0));
            var bytes=new ByteArrayOutputStream();
            try(var out=new DataOutputStream(bytes)) {
                out.writeInt(7);out.writeLong(seed);out.writeLong(200);out.writeBoolean(false);out.writeInt(MAX_COLONIES);
                for(Colony c:colonies) {
                    out.writeInt(c.region().x());out.writeInt(0);out.writeUTF(c.species().name());writeUuid(out,c.id());
                    out.writeLong(0);out.writeLong(200);out.writeInt(1);out.writeInt(32);out.writeInt(16);out.writeInt(0);
                    out.writeInt(500);out.writeInt(c.species().habitatCapacity());out.writeInt(120);writeUuid(out,c.id());
                    out.writeInt(0);out.writeLong(0);out.writeLong(0);out.writeLong(-1);out.writeBoolean(false);
                    out.writeByte(MAX_ELITE_GENERATIONS);
                    for(int g=0;g<MAX_ELITE_GENERATIONS;g++) {
                        long emerged=28+28*g;
                        writeUuid(out,uuid("hg-elite-1:"+c.id()+":"+emerged));out.writeUTF(eliteTrait(c.species()).name());
                        out.writeLong(emerged);out.writeLong(g==MAX_ELITE_GENERATIONS-1?-1:emerged+7);
                    }
                }
                out.writeInt(MAX_COLONIES);
                for(Colony c:colonies) mission(out,c,false);
                out.writeInt(MAX_COLONIES);
                for(Colony c:colonies) mission(out,c,true);
                out.writeInt(MonsterDiplomacy.MAX_RELATIONS);
                int pairs=0;
                outer:for(int a=0;a<colonies.size();a++) for(int b=a+1;b<colonies.size();b++) {
                    UUID first=colonies.get(a).id(),second=colonies.get(b).id();if(first.compareTo(second)>0){UUID swap=first;first=second;second=swap;}
                    writeUuid(out,first);writeUuid(out,second);out.writeInt(6);out.writeLong(7);out.writeLong(196);out.writeLong(28);out.writeLong(336);
                    if(++pairs==MonsterDiplomacy.MAX_RELATIONS)break outer;
                }
            }
            MonsterSocietyState state=MonsterSocietyState.decode(bytes.toByteArray());
            while(state.completedDay()<201)state.advance(201,32);
            for(Colony c:state.colonies()) {
                Region home=c.region();state.surveyHabitat(home,Habitat.OPEN,150,201);
                // Ordinary and exceptional survivors both retain independent profiles; all observations are bounded.
                for(int round=0;round<3;round++) {
                    var lease=state.reservePresence(home).orElseThrow();
                    check(state.observePresence(home,lease.id(),home.x()*REGION_SIZE+8,8),"Observed maximum sentry history");
                    state.updatePresenceHealth(home,lease.id(),.65F);
                    if (round==0) {
                        UUID witness=state.presenceVitals(home).orElseThrow().individualId();
                        for (int fact=0;fact<32;fact++) {
                            long tick=201*24_000L+fact;
                            state.configureIntelligenceClock(Optional.of(new ColonyIntelligence.Clock(tick,201)));
                            var report=new ColonyIntelligence.Report(uuid("capacity-intelligence:"+c.id()+":"+fact),
                                    witness,uuid("capacity-opponent:"+fact%10),"a".repeat(127)+(fact%10),tick,95,true);
                            check(state.reportPresenceKnowledge(home,lease.id(),witness,report,tick),"Actual representative supplies saturated bounded group knowledge");
                        }
                    }
                    check(state.settlePresence(home,lease.id(),true),"Return maximum profile survivor");
                }
            }
            for(int n=0;n<MonsterPresences.MAX_ACTIVE;n++)check(state.reservePresence(new Region(n,0)).isPresent(),"Maximum simultaneous projections");
            var disasters=state.disasters();
            String maximumSourceName=new String(Character.toChars(0x1F409)).repeat(64);
            var nameBytes=new ByteArrayOutputStream();
            try(var out=new DataOutputStream(nameBytes)){out.writeUTF(maximumSourceName);}
            check(maximumSourceName.codePointCount(0,maximumSourceName.length())==64&&nameBytes.size()==386,
                    "Maximum legal source names include supplementary code points and modified-UTF storage cost");
            for(int i=0;i<MonsterDisasters.MAX_INCIDENTS;i++) {
                UUID incident=uuid("capacity-incident:"+i);
                var anchor=new MonsterDisasters.BlockAnchor(i*256,64,-256);
                List<UUID> members=new ArrayList<>();
                for(int n=0;n<MonsterDisasters.MAX_MEMBERS/MonsterDisasters.MAX_INCIDENTS;n++) {
                    UUID member=uuid("capacity-member:"+i+":"+n);members.add(member);
                    check(disasters.observeEscape(incident,member,Species.GOBLIN,7,maximumSourceName,anchor,201),"Maximum real source identities");
                }
                List<UUID> responders=new ArrayList<>();for(int r=0;r<MonsterDisasters.MAX_RESPONDERS;r++)responders.add(uuid("capacity-responder:"+i+":"+r));
                disasters.response(incident,responders,false,201);
                for(UUID member:members)check(disasters.confirmDeath(incident,member,201),"Maximum individually confirmed losses");
            }
            disasters.refresh(state,201);
            // Destroy each real core: one leader dies, exceptional/home survivors retain bounded departure records.
            for(Colony c:state.colonies()) {
                var core=state.settlement(c.region()).orElseThrow();
                check(state.damageSettlement(c.region(),core.id(),core.maxIntegrity(),201),"Maximum living-core histories");
            }
            saturateObjectives(state);
            byte[] encoded=state.encode(); var restored=MonsterSocietyState.decode(encoded);
            check(encoded.length>4_000_000 && encoded.length<MAX_BYTES,"Former 4MB ceiling would reject the jointly saturated ledgers; the finite revised bound admits them");
            check(Arrays.equals(encoded,restored.encode()),"Saturated histories and active projections round-trip exactly");
            check(restored.factionRelations()==MonsterDiplomacy.MAX_RELATIONS && restored.knownSightings().size()==MAX_COLONIES
                    && restored.campaigns().diaspora().size()==MAX_COLONIES && restored.disasters().incidents().size()==MonsterDisasters.MAX_INCIDENTS
                    && restored.intelligence().groups()==MAX_COLONIES
                    && restored.objectives().individuals()==MAX_COLONIES*MAX_ELITE_GENERATIONS,
                    "Independent capacities coexist without dropping historical records");
            for(Colony colony:restored.colonies())for(Elite elite:restored.eliteHistory(colony.region()))
                check(restored.objectives().history(elite.id()).size()==EliteObjectives.MAX_HISTORY
                        &&restored.objectives().current(elite.id()).orElseThrow().terminal(),
                        "Every retained generation keeps its bounded completed objective history");
            check(restored.recoverPresences()==MonsterPresences.MAX_ACTIVE && restored.recoverPresences()==0,"Maximum late survivors recover once after their cores fell");
            System.out.println("Saturated checkpoint: "+encoded.length+" bytes; 1024 colonies and bounded group memories, 4096 exceptional identities with five objective records each, 2048 relations, 2048 raid/scout records, 1024 sightings and diasporas, 2048 native members/losses, 4096 responders");
        } catch(IOException impossible) { throw new UncheckedIOException(impossible); }
    }
    /** Saved completed histories may coexist for all retained generations, including dead predecessors. */
    private static void saturateObjectives(MonsterSocietyState state)throws IOException {
        var bytes=new ByteArrayOutputStream();
        try(var out=new DataOutputStream(bytes)) {
            out.writeInt(MAX_COLONIES*MAX_ELITE_GENERATIONS);
            for(Colony colony:state.colonies())for(Elite elite:state.eliteHistory(colony.region())) {
                out.writeByte(EliteObjectives.MAX_HISTORY);
                for(int index=0;index<=EliteObjectives.MAX_HISTORY;index++) {
                    long began=elite.emerged()*24_000L+index*2;
                    writeUuid(out,elite.id());out.writeInt(colony.region().x());out.writeInt(colony.region().z());
                    out.writeLong(index+1);out.writeUTF("PURSUE_INTRUDER");out.writeUTF("COMPLETED");out.writeBoolean(true);
                    writeUuid(out,uuid("capacity-objective:"+elite.id()+":"+index));
                    out.writeInt(colony.region().x()*REGION_SIZE+8);out.writeInt(64);out.writeInt(8);
                    out.writeLong(began);out.writeLong(began);out.writeLong(began+1);
                    out.writeDouble(225);out.writeDouble(144);out.writeFloat(1);out.writeFloat(.65F);
                    out.writeInt(1);out.writeLong(began+1);
                }
            }
        }
        try(var in=new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            state.objectives().read(in,state);
            check(in.available()==0,"Saturated objective ledger is completely decoded");
        }
    }
    private static void mission(DataOutputStream out,Colony c,boolean raid) throws IOException {
        int x=c.region().x(), target=x%2==0?x+1:x-1;long departed=raid?171:185;
        out.writeInt(x);out.writeInt(0);out.writeInt(target);out.writeInt(0);
        writeUuid(out,uuid("hg-expedition-1:"+c.id()+":"+target+":0:"+(raid?"RAID":"SCOUT")+":"+departed));
        out.writeUTF(raid?"RAID":"SCOUT");out.writeUTF(raid?"RAIDED":"SCOUTED");out.writeLong(departed);out.writeLong(departed+2);
        out.writeUTF("RIVAL");out.writeLong(departed+1);out.writeLong(raid?158:-1);out.writeUTF(raid?"DISRUPTED":"NONE");
        out.writeByte(raid?1:0);out.writeByte(raid?2:0);out.writeByte(raid?6:0);
    }
    public static void main(String[] args) { saturatedCheckpoint(); }
}
