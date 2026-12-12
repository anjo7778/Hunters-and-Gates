package com.huntersandgates.policy;

import com.huntersandgates.monarch.MonarchAuthorityRules;
import com.huntersandgates.monarch.MonarchAuthorityRules.Mechanic;
import com.huntersandgates.monarch.MonarchAuthorityTrials;
import java.util.*;
import net.minecraft.nbt.*;

/** A versioned original native expedition/chamber history, separate from retained
 * legacy fragment attempts and Judgment's inheritance. Decoding is not a writer. */
public final class MonarchAuthorityJourney {
    public static final int SCHEMA=1, MAX_OBSERVATIONS=32;
    public enum Kind { DISCOVERY, ATTUNEMENT, PARTIAL, COMPLETE, DIVINE }
    public enum State { RESERVED, ARMED, DEFEATED, RETURNED, FAILED_RETURN_PENDING, FAILED_RETURNED }
    public record Paid(UUID event,UUID target,UUID cast,String ability,Mechanic mechanic,double magnitude,int mana,long at,boolean fatal){
        public Paid{
            identity(event);identity(target);identity(cast);
            if(ability==null||!ability.matches("[a-z][a-z0-9_]{0,79}")||mechanic==null||!Double.isFinite(magnitude)
                    ||magnitude<=0||magnitude>1_000_000||mana<1||at<0)throw invalid("Invalid native paid Monarch outcome");
        }
    }
    public record Defeat(UUID target,UUID event,UUID paidEvent,long at,long confirmedAt){
        public Defeat{identity(target);identity(event);identity(paidEvent);if(at<0||confirmedAt<=at)throw invalid("Unconfirmed original opponent death");}
    }
    public record Return(UUID actor,UUID attempt,UUID receipt,long at,long revision){
        public Return{identity(actor);identity(attempt);identity(receipt);if(at<0||revision<1)throw invalid("Invalid original Monarch return");}
    }
    private final UUID owner,attempt,session,fragment,transaction,issueReceipt,parent,parentReceipt,instance;
    private final String monarch,claim,dimension;
    private final Kind kind;
    private final State state;
    private final long admittedAt,armedAt,updatedAt,reservedRevision,revision;
    private final double homeX,homeY,homeZ;
    private final float homeYaw,homePitch;
    private final List<UUID> roster;
    private final List<Paid> useful;
    private final List<Paid> fatal;
    private final List<Defeat> defeats;
    private final Return returned;

    private MonarchAuthorityJourney(UUID owner,UUID attempt,UUID session,String monarch,String claim,Kind kind,
            UUID fragment,UUID transaction,UUID issueReceipt,UUID parent,UUID parentReceipt,
            long admittedAt,long armedAt,long updatedAt,long reservedRevision,long revision,
            double homeX,double homeY,double homeZ,float homeYaw,float homePitch,State state,String dimension,UUID instance,
            List<UUID> roster,List<Paid> useful,List<Paid> fatal,List<Defeat> defeats,Return returned){
        this.owner=identity(owner);this.attempt=identity(attempt);this.session=identity(session);
        if(!MonarchAuthorityRules.IDENTITIES.contains(monarch)||claim==null||claim.isBlank()||claim.length()>128
                ||kind==null||state==null||admittedAt<0||armedAt < -1||updatedAt<admittedAt||reservedRevision<1||revision<reservedRevision
                ||!Double.isFinite(homeX)||!Double.isFinite(homeY)||!Double.isFinite(homeZ)
                ||Math.abs(homeX)>29_999_000||Math.abs(homeZ)>29_999_000||Math.abs(homeY)>30_000_000
                ||!Float.isFinite(homeYaw)||!Float.isFinite(homePitch))throw invalid("Invalid original Monarch journey");
        this.monarch=monarch;this.claim=claim;this.kind=kind;this.fragment=identity(fragment);
        this.transaction=identity(transaction);this.issueReceipt=identity(issueReceipt);this.parent=parent;this.parentReceipt=parentReceipt;
        if((parent==null)!=(parentReceipt==null)||kind==Kind.DISCOVERY!=(parent==null))throw invalid("Missing exact Monarch parent");
        if(parent!=null){identity(parent);identity(parentReceipt);}
        this.admittedAt=admittedAt;this.armedAt=armedAt;this.updatedAt=updatedAt;this.reservedRevision=reservedRevision;this.revision=revision;
        this.homeX=homeX;this.homeY=homeY;this.homeZ=homeZ;this.homeYaw=homeYaw;this.homePitch=homePitch;this.state=state;
        if(dimension==null||dimension.length()>160||!dimension.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))throw invalid("Invalid original journey dimension");
        this.dimension=dimension;this.instance=identity(instance);this.roster=List.copyOf(roster);
        this.useful=List.copyOf(useful);this.fatal=List.copyOf(fatal);this.defeats=List.copyOf(defeats);this.returned=returned;
        if(roster.size()>8||new HashSet<>(roster).size()!=roster.size()||useful.size()>MAX_OBSERVATIONS||fatal.size()>8||defeats.size()>8)
            throw invalid("Unbounded original encounter");
        roster.forEach(MonarchAuthorityJourney::identity);
        boolean won=state==State.DEFEATED||state==State.RETURNED;
        if((state==State.RETURNED||state==State.FAILED_RETURNED)!=(returned!=null))throw invalid("Incomplete physical return");
        if(state==State.RESERVED&&(armedAt!=-1||!roster.isEmpty())||state==State.ARMED&&armedAt<admittedAt)
            throw invalid("Premature encounter roster");
        if(!won&&(!useful.isEmpty()||!fatal.isEmpty()||!defeats.isEmpty()))throw invalid("Premature native award evidence");
        if(won){
            if(kind==Kind.ATTUNEMENT){if(!roster.isEmpty()||!useful.isEmpty()||!fatal.isEmpty()||!defeats.isEmpty())throw invalid("Attunement cannot impersonate combat");}
            else{
                if(armedAt<admittedAt||roster.isEmpty()||fatal.size()!=roster.size()||defeats.size()!=roster.size()
                        ||kind!=Kind.DISCOVERY&&roster.size()!=MonarchAuthorityRules.opponents(kind))throw invalid("Incomplete original native roster");
                validateGoals(monarch,kind,useful,armedAt,updatedAt);
                var deaths=new HashSet<UUID>();var targets=new HashSet<UUID>();var paid=new HashMap<UUID,Paid>();
                for(var p:fatal){if(!p.fatal()||p.at()<armedAt||p.at()>updatedAt||!roster.contains(p.target())||paid.put(p.event(),p)!=null)throw invalid("Foreign fatal native outcome");}
                for(var d:defeats){var p=paid.get(d.paidEvent());if(p==null||!p.target().equals(d.target())||p.at()!=d.at()
                        ||d.confirmedAt()>updatedAt||!targets.add(d.target())||!deaths.add(d.event()))throw invalid("Death does not match original fatal paid action");}
                if(!targets.equals(Set.copyOf(roster)))throw invalid("Missing original opponent death");
            }
        }
        if(returned!=null&&(!owner.equals(returned.actor())||!attempt.equals(returned.attempt())||returned.at()!=updatedAt
                ||returned.at()<admittedAt||returned.revision()!=revision||returned.revision()<=reservedRevision))throw invalid("Foreign or premature native return");
        originalEvents();
    }
    public UUID owner(){return owner;} public UUID attempt(){return attempt;} public UUID session(){return session;}
    public String monarch(){return monarch;} public String claim(){return claim;} public Kind kind(){return kind;} public State state(){return state;}
    public UUID fragment(){return fragment;} public UUID transaction(){return transaction;} public UUID issueReceipt(){return issueReceipt;}
    public Optional<UUID> parent(){return Optional.ofNullable(parent);} public Optional<UUID> parentReceipt(){return Optional.ofNullable(parentReceipt);}
    public String dimension(){return dimension;} public UUID instance(){return instance;}
    public long admittedAt(){return admittedAt;} public long armedAt(){return armedAt;} public long updatedAt(){return updatedAt;}
    public long reservedRevision(){return reservedRevision;} public long revision(){return revision;}
    public double homeX(){return homeX;} public double homeY(){return homeY;} public double homeZ(){return homeZ;}
    public float homeYaw(){return homeYaw;} public float homePitch(){return homePitch;}
    public List<UUID> roster(){return roster;} public List<Paid> useful(){return useful;} public List<Paid> fatal(){return fatal;}
    public List<Defeat> defeats(){return defeats;} public Optional<Return> returned(){return Optional.ofNullable(returned);}
    public boolean returnedVictory(){return state==State.RETURNED;}
    public boolean returnPending(){return state!=State.RETURNED&&state!=State.FAILED_RETURNED;}
    public static void validateGoals(String monarch,Kind kind,List<Paid> observed,long armedAt,long now){
        var goals=MonarchAuthorityRules.goals(monarch,kind);
        if(goals.isEmpty()||observed.size()!=goals.size())throw invalid("Missing distinct authored Monarch mechanics");
        var events=new HashSet<UUID>();
        for(int i=0;i<goals.size();i++){
            var g=goals.get(i);var p=observed.get(i);long previous=i==0?armedAt:observed.get(i-1).at();
            if(!events.add(p.event())||!g.ability().equals(p.ability())||g.mechanic()!=p.mechanic()||p.magnitude()<g.minimum()
                    ||p.at()<previous||p.at()>now||p.at()-previous>g.maximumGap()
                    ||g.targetReference()>=0&&(observed.get(g.targetReference()).target().equals(p.target())!=g.sameTarget())
                    ||g.castReference()>=0&&(observed.get(g.castReference()).cast().equals(p.cast())!=g.sameCast()))
                throw invalid("Unpaid, unordered or foreign Monarch mechanic");
        }
    }
    Set<UUID> originalEvents(){
        var result=new HashSet<UUID>();if(!result.add(attempt))throw invalid("Reused journey identity");
        // Fragment/transaction/parent/session/cast identities may legitimately be
        // retained by later stages; useful/fatal duplicate observations must agree.
        var paid=new HashMap<UUID,Paid>();
        for(var p:useful){if(paid.put(p.event(),p)!=null)throw invalid("Replayed useful native action");}
        for(var p:fatal){var prior=paid.putIfAbsent(p.event(),p);if(prior!=null&&!prior.equals(p))throw invalid("Changed useful/fatal action");}
        for(var id:paid.keySet())if(!result.add(id))throw invalid("Replayed paid event");
        for(var d:defeats)if(!result.add(d.event()))throw invalid("Replayed native death");
        if(returned!=null&&!result.add(returned.receipt()))throw invalid("Replayed native return");
        return Set.copyOf(result);
    }
    static MonarchAuthorityJourney advance(MonarchAuthorityTrials.NativeChange c,MonarchAuthorityJourney before,long revision){
        if(c==null)throw invalid("Original private Monarch writer required");
        if(c.operation()==MonarchAuthorityTrials.Change.RESERVE){
            if(before!=null)throw invalid("Duplicate original reservation");
            return new MonarchAuthorityJourney(c.owner(),c.attempt(),c.session(),c.monarch(),c.claim(),c.kind(),c.fragment(),c.transaction(),c.issueReceipt(),
                    c.parent(),c.parentReceipt(),c.now(),-1,c.now(),revision,revision,c.homeX(),c.homeY(),c.homeZ(),c.homeYaw(),c.homePitch(),
                    State.RESERVED,c.dimension(),c.instance(),List.of(),List.of(),List.of(),List.of(),null);
        }
        if(before==null||!before.owner.equals(c.owner())||!before.attempt.equals(c.attempt())||!before.monarch.equals(c.monarch())
                ||!before.returnPending()||c.now()<before.updatedAt)throw invalid("Foreign original journey transition");
        State next;UUID session=before.session,instance=before.instance;String dimension=before.dimension;
        long armedAt=before.armedAt;var roster=before.roster;var useful=before.useful;var fatal=before.fatal;var defeats=before.defeats;Return returned=null;
        switch(c.operation()){
            case ARM->{if(before.state!=State.RESERVED||before.kind==Kind.ATTUNEMENT)throw invalid("No original reserved encounter");
                next=State.ARMED;session=c.session();instance=c.instance();dimension=c.dimension();roster=c.roster();armedAt=c.now();}
            case DEFEAT->{if(before.state!=(before.kind==Kind.ATTUNEMENT?State.RESERVED:State.ARMED))throw invalid("No current original encounter");
                next=State.DEFEATED;roster=c.roster();useful=c.useful();fatal=c.fatal();defeats=c.defeats();}
            case FAIL->{if(before.state!=State.RESERVED&&before.state!=State.ARMED)throw invalid("Terminal journey cannot fail again");next=State.FAILED_RETURN_PENDING;}
            case RETURN->{if(before.state!=State.DEFEATED&&before.state!=State.FAILED_RETURN_PENDING)throw invalid("No confirmed original terminal journey");
                returned=new Return(c.owner(),c.attempt(),c.returnReceipt(),c.now(),revision);next=before.state==State.DEFEATED?State.RETURNED:State.FAILED_RETURNED;}
            default->throw invalid("Unknown native Monarch transition");
        }
        return new MonarchAuthorityJourney(before.owner,before.attempt,session,before.monarch,before.claim,before.kind,
                before.fragment,before.transaction,before.issueReceipt,before.parent,before.parentReceipt,before.admittedAt,armedAt,c.now(),
                before.reservedRevision,revision,before.homeX,before.homeY,before.homeZ,before.homeYaw,before.homePitch,next,dimension,instance,
                roster,useful,fatal,defeats,returned);
    }
    static MonarchAuthorityJourney read(CompoundTag t){
        keys(t,Set.of("schema","baseline","owner","attempt","session","monarch","claim","kind","fragment","transaction","issue_receipt",
                "admitted_at","armed_at","updated_at","reserved_revision","revision","home","state","dimension","instance","roster","useful","fatal","defeats"),Set.of("parent","parent_receipt","returned"));
        if(integer(t,"schema")!=SCHEMA||integer(t,"baseline")!=MonarchAuthorityRules.BASELINE)throw invalid("Unknown Monarch journey schema");
        var home=compound(t,"home");keys(home,Set.of("x","y","z","yaw","pitch"),Set.of());
        var roster=new ArrayList<UUID>();for(var r:entries(t,"roster",8)){keys(r,Set.of("body"),Set.of());roster.add(uuid(r,"body"));}
        var useful=payments(t,"useful");var fatal=payments(t,"fatal");var defeats=new ArrayList<Defeat>();
        for(var d:entries(t,"defeats",8)){keys(d,Set.of("target","event","paid_event","at","confirmed_at"),Set.of());
            defeats.add(new Defeat(uuid(d,"target"),uuid(d,"event"),uuid(d,"paid_event"),number(d,"at"),number(d,"confirmed_at")));}
        Return returned=null;if(t.contains("returned")){var r=compound(t,"returned");keys(r,Set.of("actor","attempt","receipt","at","revision"),Set.of());
            returned=new Return(uuid(r,"actor"),uuid(r,"attempt"),uuid(r,"receipt"),number(r,"at"),number(r,"revision"));}
        return new MonarchAuthorityJourney(uuid(t,"owner"),uuid(t,"attempt"),uuid(t,"session"),string(t,"monarch"),string(t,"claim"),Kind.valueOf(string(t,"kind")),
                uuid(t,"fragment"),uuid(t,"transaction"),uuid(t,"issue_receipt"),optional(t,"parent"),optional(t,"parent_receipt"),
                number(t,"admitted_at"),number(t,"armed_at"),number(t,"updated_at"),number(t,"reserved_revision"),number(t,"revision"),
                decimal(home,"x"),decimal(home,"y"),decimal(home,"z"),floating(home,"yaw"),floating(home,"pitch"),State.valueOf(string(t,"state")),
                string(t,"dimension"),uuid(t,"instance"),roster,useful,fatal,defeats,returned);
    }
    CompoundTag write(){
        var t=new CompoundTag();t.putInt("schema",SCHEMA);t.putInt("baseline",MonarchAuthorityRules.BASELINE);
        t.putUUID("owner",owner);t.putUUID("attempt",attempt);t.putUUID("session",session);t.putString("monarch",monarch);t.putString("claim",claim);t.putString("kind",kind.name());
        t.putUUID("fragment",fragment);t.putUUID("transaction",transaction);t.putUUID("issue_receipt",issueReceipt);if(parent!=null){t.putUUID("parent",parent);t.putUUID("parent_receipt",parentReceipt);}
        t.putLong("admitted_at",admittedAt);t.putLong("armed_at",armedAt);t.putLong("updated_at",updatedAt);t.putLong("reserved_revision",reservedRevision);t.putLong("revision",revision);
        var h=new CompoundTag();h.putDouble("x",homeX);h.putDouble("y",homeY);h.putDouble("z",homeZ);h.putFloat("yaw",homeYaw);h.putFloat("pitch",homePitch);t.put("home",h);
        t.putString("state",state.name());t.putString("dimension",dimension);t.putUUID("instance",instance);
        var rs=new ListTag();for(var id:roster){var r=new CompoundTag();r.putUUID("body",id);rs.add(r);}t.put("roster",rs);
        t.put("useful",payments(useful));t.put("fatal",payments(fatal));var ds=new ListTag();for(var d:defeats){var x=new CompoundTag();
            x.putUUID("target",d.target());x.putUUID("event",d.event());x.putUUID("paid_event",d.paidEvent());x.putLong("at",d.at());x.putLong("confirmed_at",d.confirmedAt());ds.add(x);}t.put("defeats",ds);
        if(returned!=null){var r=new CompoundTag();r.putUUID("actor",returned.actor());r.putUUID("attempt",returned.attempt());r.putUUID("receipt",returned.receipt());r.putLong("at",returned.at());r.putLong("revision",returned.revision());t.put("returned",r);}return t;
    }
    private static List<Paid> payments(CompoundTag t,String name){var out=new ArrayList<Paid>();for(var p:entries(t,name,MAX_OBSERVATIONS)){
        keys(p,Set.of("event","target","cast","ability","mechanic","magnitude","mana","at","fatal"),Set.of());
        require(p,"fatal",Tag.TAG_BYTE);if(p.getByte("fatal")!=0&&p.getByte("fatal")!=1)throw invalid("Invalid paid fatal flag");
        out.add(new Paid(uuid(p,"event"),uuid(p,"target"),uuid(p,"cast"),string(p,"ability"),Mechanic.valueOf(string(p,"mechanic")),decimal(p,"magnitude"),integer(p,"mana"),number(p,"at"),p.getBoolean("fatal")));}return List.copyOf(out);}
    private static ListTag payments(List<Paid> values){var out=new ListTag();for(var p:values){var t=new CompoundTag();t.putUUID("event",p.event());t.putUUID("target",p.target());t.putUUID("cast",p.cast());
        t.putString("ability",p.ability());t.putString("mechanic",p.mechanic().name());t.putDouble("magnitude",p.magnitude());t.putInt("mana",p.mana());t.putLong("at",p.at());t.putBoolean("fatal",p.fatal());out.add(t);}return out;}
    private static UUID identity(UUID id){AuthorityLedger.identity(id);return id;}
    private static UUID uuid(CompoundTag t,String k){if(!t.hasUUID(k))throw invalid("Missing native journey identity");return identity(t.getUUID(k));}
    private static UUID optional(CompoundTag t,String k){return t.contains(k)?uuid(t,k):null;}
    private static long number(CompoundTag t,String k){require(t,k,Tag.TAG_LONG);return t.getLong(k);}
    private static int integer(CompoundTag t,String k){require(t,k,Tag.TAG_INT);return t.getInt(k);}
    private static double decimal(CompoundTag t,String k){require(t,k,Tag.TAG_DOUBLE);return t.getDouble(k);}
    private static float floating(CompoundTag t,String k){require(t,k,Tag.TAG_FLOAT);return t.getFloat(k);}
    private static String string(CompoundTag t,String k){require(t,k,Tag.TAG_STRING);var s=t.getString(k);if(s.length()>160)throw invalid("Oversized journey field");return s;}
    private static CompoundTag compound(CompoundTag t,String k){require(t,k,Tag.TAG_COMPOUND);return t.getCompound(k);}
    private static List<CompoundTag> entries(CompoundTag t,String k,int max){require(t,k,Tag.TAG_LIST);var list=t.getList(k,Tag.TAG_COMPOUND);
        if(t.get(k) instanceof ListTag raw&&(raw.size()!=list.size()||raw.size()>max))throw invalid("Invalid bounded journey list");var out=new ArrayList<CompoundTag>();for(int i=0;i<list.size();i++)out.add(list.getCompound(i));return out;}
    private static void require(CompoundTag t,String k,int type){if(t==null||!t.contains(k,type))throw invalid("Malformed journey field: "+k);}
    private static void keys(CompoundTag t,Set<String> mandatory,Set<String> optional){if(t==null||!t.getAllKeys().containsAll(mandatory))throw invalid("Incomplete journey record");
        var accepted=new HashSet<>(mandatory);accepted.addAll(optional);if(!accepted.containsAll(t.getAllKeys()))throw invalid("Unknown journey record field");}
    private static IllegalArgumentException invalid(String s){return new IllegalArgumentException(s);}
}
