package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.families.sans.JudgmentNativeAccess;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.*;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.solocraft.util.TemporaryStatBonusManager;

/** Native observation/resource preparation only. A program is not a native
 * cast, controller, colored damage grant or breakable-prison authority. */
public final class RangedBonePlanning {
    public enum Denial { NONE,BAD_CONTEXT,STALE,NO_TARGET,LOCKED_PATTERN,LOCKED_SIZE,LOCKED_COLOR,CAPACITY,RESOURCE,TERRAIN,WORK_BUDGET }
    public record Result(Denial denial,Optional<Prepared> prepared){}
    public static final class Prepared {
        private final ServerPlayer owner;
        private final UUID session;
        private final Vec3 ownerPosition;
        private final RangedPreferences choices;
        private final RangedCombatObservation observed;
        private final RangedManaPlanner.WorkQuote resource;
        private final RangedBoneProgram.Program program;
        private final Map<UUID,net.minecraft.world.entity.LivingEntity> bodies;
        private Prepared(ServerPlayer owner,RangedPreferences choices,RangedCombatObservation observed,RangedManaPlanner.WorkQuote resource,RangedBoneProgram.Program program){
            this.owner=owner;this.choices=choices;this.observed=observed;this.resource=resource;this.program=program;
            session=PowerCombat.castSession(owner);ownerPosition=owner.position();var original=new HashMap<UUID,net.minecraft.world.entity.LivingEntity>();
            for(var id:program.bones().stream().map(RangedBoneProgram.Bone::originalTarget).distinct().toList())observed.resolve(id).ifPresent(body->original.put(id,body));bodies=Map.copyOf(original);
        }
        public RangedManaPlanner.WorkQuote resource(){return resource;}
        public RangedBoneProgram.Program program(){return program;}
        public boolean currentObservation(ServerPlayer p){
            return p==owner&&ownerPosition.distanceToSqr(p.position())<1e-4&&PowerCombat.isCurrentSession(p,session)&&observed.belongsTo(p)
                    &&program.bones().stream().allMatch(b->originalTarget(b.originalTarget()).isPresent());
        }
        public boolean beforePayment(ServerPlayer p,RangedPreferences live){return choices.equals(live)&&resource.current(p,live)&&currentObservation(p);}
        public boolean currentActivation(ServerPlayer p){return currentObservation(p)&&geometry(p,program)==Denial.NONE;}
        public Optional<net.minecraft.world.entity.LivingEntity> originalTarget(UUID id){
            var body=bodies.get(id);return body!=null&&body.level()==owner.level()&&body.isAlive()&&!body.isRemoved()&&owner.serverLevel().getEntity(id)==body?Optional.of(body):Optional.empty();
        }
        public boolean originalFocus(net.minecraft.world.entity.LivingEntity body){return body!=null&&originalTarget(body.getUUID()).filter(p->p==body).isPresent()
                &&observed.targets().stream().anyMatch(t->t.id().equals(body.getUUID())&&t.focused());}
    }
    private RangedBonePlanning(){}
    private static Result deny(Denial reason){return new Result(reason,Optional.empty());}
    public static boolean unlocked(RangedPreferences.BonePattern pattern,RangedDevelopmentLimits development){
        if(pattern==null||development==null)return false;
        return switch(pattern){case ADAPTIVE,BARRAGE->true;case ERUPTION,WAVE->development.ordinal()>=RangedDevelopmentLimits.INTERMEDIATE.ordinal();
            case PRISON,ORBIT->development.ordinal()>=RangedDevelopmentLimits.ADVANCED.ordinal();};
    }
    static List<RangedPreferences.BonePattern> candidates(RangedPreferences.Bones b,RangedDevelopmentLimits stage,List<RangedCombatObservation.Target> targets,List<RangedPreferences.BonePattern> recent,long seed){
        if(b.pattern()!=RangedPreferences.BonePattern.ADAPTIVE)return List.of(b.pattern());
        var options=new ArrayList<RangedPreferences.BonePattern>();
        for(var p:RangedPreferences.BonePattern.values())if(p!=RangedPreferences.BonePattern.ADAPTIVE&&unlocked(p,stage))options.add(p);
        if(b.random()==RangedPreferences.RandomStyle.CHAOTIC){
            Collections.rotate(options,-Math.floorMod(Long.hashCode(seed),options.size()));return List.copyOf(options);
        }
        boolean cluster=targets.stream().anyMatch(t->targets.stream().filter(other->t.position().distanceToSqr(other.position())<=25).count()>=3);
        // Tactical variety uses actual bodies/motion only. Recent successful
        // native casts reduce priority; rejected plans never update history.
        options.sort(Comparator.<RangedPreferences.BonePattern>comparingInt(p->{
            int score=p==RangedPreferences.BonePattern.BARRAGE?2:0;
            if(cluster&&(p==RangedPreferences.BonePattern.WAVE||p==RangedPreferences.BonePattern.ERUPTION))score+=4;
            if(targets.size()==1&&p==RangedPreferences.BonePattern.PRISON)score+=2;
            score-=3*Collections.frequency(recent,p);return score;
        }).reversed().thenComparingInt(p->Math.floorMod(Long.hashCode(seed^p.ordinal()*0x9E3779B97F4A7C15L),1024)));
        return List.copyOf(options);
    }
    public static Result prepare(ServerPlayer owner,RangedPreferences choices,RangedCombatObservation observed,RangedCombatRuntime runtime,
            RangedDevelopmentLimits stage,List<RangedManaForecast.Demand> committed,int emergency,List<RangedPreferences.BonePattern> recent){
        if(owner==null||choices==null||runtime==null||stage==null||recent==null||recent.size()>4||!runtime.live())return deny(Denial.BAD_CONTEXT);
        if(observed==null||!observed.belongsTo(owner))return deny(Denial.STALE);
        var targets=observed.targets();if(targets.stream().anyMatch(RangedCombatObservation.Target::focused))targets=targets.stream().filter(RangedCombatObservation.Target::focused).toList();
        if(targets.isEmpty())return deny(Denial.NO_TARGET);
        if(!RangedWorldWorkBudget.tryUse(owner,owner.getBoundingBox().inflate(64),32+targets.size()*targets.size()/16))return deny(Denial.WORK_BUDGET);
        var b=choices.bones();
        boolean colored=(!JudgmentAwakening.awakened(owner)||JudgmentDevelopment.current(owner).ordinal()>=RangedDevelopmentLimits.ADVANCED.ordinal())&&JudgmentNativeAccess.view(owner).filter(JudgmentNativeAccess.View::soulWarden).isPresent();
        if(!colored&&b.color()!=RangedPreferences.BoneColor.AUTO&&b.color()!=RangedPreferences.BoneColor.WHITE)return deny(Denial.LOCKED_COLOR);
        var kind=switch(b.size()){case AUTO,STANDARD->RangedBoneProgram.Kind.STANDARD;case HEAVY->RangedBoneProgram.Kind.HEAVY;case COLOSSAL->RangedBoneProgram.Kind.COLOSSAL;};
        if(kind==RangedBoneProgram.Kind.HEAVY&&stage.ordinal()<RangedDevelopmentLimits.ADVANCED.ordinal()
                ||kind==RangedBoneProgram.Kind.COLOSSAL&&stage.ordinal()<RangedDevelopmentLimits.MASTER.ordinal())return deny(Denial.LOCKED_SIZE);
        runtime.capacity().tick(owner.server.getTickCount());int free=RangedCombatRuntime.liveLimits(owner,stage).bones()-runtime.capacity().occupied().bones();
        int maximum=Math.min(384,free/kind.points);if(maximum<1)return deny(Denial.CAPACITY);
        Result first=null;
        // At most five distinct unlocked patterns, in tactical/random order.
        // These are read-only proposals under ONE existing owner work budget;
        // native source reservation/payment remains outside preparation.
        for(var pattern:candidates(b,stage,targets,recent,owner.server.getTickCount()^owner.getUUID().getLeastSignificantBits())){
            var result=preparePattern(owner,choices,observed,runtime,stage,committed,emergency,targets,kind,colored,free,maximum,pattern);
            if(result.prepared().isPresent())return result;
            if(first==null)first=result;
            // Unknown/stale/work-limit failures never become clear geometry.
            // Only Auto pattern may try a different shape/its actual workload.
            if(result.denial()!=Denial.TERRAIN&&result.denial()!=Denial.CAPACITY&&result.denial()!=Denial.RESOURCE)return result;
        }
        return first==null?deny(Denial.LOCKED_PATTERN):first;
    }
    private static Result preparePattern(ServerPlayer owner,RangedPreferences choices,RangedCombatObservation observed,RangedCombatRuntime runtime,
            RangedDevelopmentLimits stage,List<RangedManaForecast.Demand> committed,int emergency,List<RangedCombatObservation.Target> targets,
            RangedBoneProgram.Kind kind,boolean colored,int free,int maximum,RangedPreferences.BonePattern pattern){
        if(!unlocked(pattern,stage))return deny(Denial.LOCKED_PATTERN);
        var b=choices.bones();
        boolean manual=b.quantity()>0;double full=UncappedStatChannels.legacyMagic(6,TemporaryStatBonusManager.effectiveIntelligence(owner))*kind.damageMultiplier;
        double unmet=0;var pending=runtime.committedDamage();for(var t:targets)unmet+=Math.max(0,(double)t.health()+t.absorption()-pending.getOrDefault(t.id(),0.0));
        if(!manual&&unmet<=0)return deny(Denial.NO_TARGET);
        int count=manual?b.quantity():(int)Math.max(1,Math.min(maximum,Math.ceil(unmet/Math.max(1,full))));
        if(pattern==RangedPreferences.BonePattern.PRISON){
            var prison=RangedBoneProgram.prisonCount(free,kind,targets.size(),b.quantity());
            if(prison.isEmpty())return deny(Denial.CAPACITY);count=prison.getAsInt();
        }
        if(count>maximum)return deny(Denial.CAPACITY);
        Result first=null;
        // Count Auto can reduce its own workload, including an explicitly
        // selected pattern. Every smaller layout is rebuilt and repriced;
        // no source, debit or work-budget reset occurs between proposals.
        for(int proposed:countCandidates(count,manual,pattern)){
            var result=prepareCount(owner,choices,observed,runtime,stage,committed,emergency,targets,kind,colored,pattern,proposed,pending);
            if(result.prepared().isPresent())return result;
            if(first==null)first=result;
            if(result.denial()!=Denial.TERRAIN&&result.denial()!=Denial.RESOURCE)return result;
        }
        return first==null?deny(Denial.CAPACITY):first;
    }
    static List<Integer> countCandidates(int count,boolean manual,RangedPreferences.BonePattern pattern){
        int unit=pattern==RangedPreferences.BonePattern.PRISON?8:1;
        if(pattern==null||count<unit||count>384||count%unit!=0)throw new IllegalArgumentException("Complete bounded bone workload required");
        if(manual)return List.of(count);
        var result=new ArrayList<Integer>();
        // At most nine proposals through the actual384-point envelope.
        // Prisons reduce whole cages, never their eight required rods.
        for(int groups=count/unit;groups>0;groups=groups==1?0:groups/2)result.add(groups*unit);
        return List.copyOf(result);
    }
    /** Forecast-only assignment for directed unconditional rods. Sort the
     * already observed uncovered health once, then finish each wounded body
     * before opening another. This does not assert a hit, kill or future motion.
     * Fixed/manual counts retain their original first target after coverage;
     * one-body manual focus cannot introduce a different target. */
    static List<Integer> directedAssignments(double[] unmet,double forecast,int count){
        if(unmet==null||unmet.length<1||unmet.length>RangedCombatObservation.MAX_TARGETS||!Double.isFinite(forecast)||forecast<=0||count<1||count>384)
            throw new IllegalArgumentException("Bounded original observed health, native rod forecast and exact count required");
        var remaining=unmet.clone();var order=new ArrayList<Integer>(remaining.length);
        for(int i=0;i<remaining.length;i++){
            if(!Double.isFinite(remaining[i])||remaining[i]<0)throw new IllegalArgumentException("Finite uncovered native health required");
            if(remaining[i]>0)order.add(i);
        }
        order.sort(Comparator.<Integer>comparingDouble(i->remaining[i]).thenComparingInt(i->i));
        var assigned=new ArrayList<Integer>(count);int next=0;
        for(int i=0;i<count;i++){
            while(next<order.size()&&remaining[order.get(next)]==0)next++;
            int selected=next<order.size()?order.get(next):0;assigned.add(selected);
            remaining[selected]=Math.max(0,remaining[selected]-forecast);
        }
        return List.copyOf(assigned);
    }
    private static Result prepareCount(ServerPlayer owner,RangedPreferences choices,RangedCombatObservation observed,RangedCombatRuntime runtime,
            RangedDevelopmentLimits stage,List<RangedManaForecast.Demand> committed,int emergency,List<RangedCombatObservation.Target> targets,
            RangedBoneProgram.Kind kind,boolean colored,RangedPreferences.BonePattern pattern,int count,Map<UUID,Double> pending){
        if(!RangedWorldWorkBudget.tryUse(owner,owner.getBoundingBox().inflate(64),16+count))return deny(Denial.WORK_BUDGET);
        var b=choices.bones();
        var limits=RangedCombatRuntime.liveLimits(owner,stage);
        var priced=RangedManaPlanner.work(owner,choices,runtime.capacity(),limits,RangedManaPlanner.Pool.BONES,count*kind.points,b.outputFraction(),1,emergency,committed,runtime.spending(),UncappedProgressionRules.Band.NOMINAL);
        if(priced.quote().isEmpty())return deny(switch(priced.denial()){
            case WORK_BUDGET->Denial.WORK_BUDGET;
            case BAD_CONTEXT->Denial.BAD_CONTEXT;
            case NO_RECOVERY_WINDOW->Denial.STALE;
            default->Denial.RESOURCE;
        });
        var resource=priced.quote().orElseThrow();var kinds=new ArrayList<RangedBoneProgram.Kind>(count);var colors=new ArrayList<RangedBoneProgram.Color>(count);var assigned=new ArrayList<RangedBoneProgram.Target>(count);
        List<Integer> directed=null;
        if(b.random()==RangedPreferences.RandomStyle.TACTICAL
                &&(pattern==RangedPreferences.BonePattern.BARRAGE||pattern==RangedPreferences.BonePattern.ORBIT)
                &&(b.color()==RangedPreferences.BoneColor.WHITE||b.color()==RangedPreferences.BoneColor.AUTO&&!colored)){
            // Charge this bounded sort and linear assignment to the SAME
            // original owner/world budget. No new target/world query, free
            // computation, source, price, capacity or budget reset.
            int logarithm=32-Integer.numberOfLeadingZeros(targets.size());
            if(!RangedWorldWorkBudget.tryUse(owner,owner.getBoundingBox().inflate(64),2*targets.size()*(logarithm+1)+count))return deny(Denial.WORK_BUDGET);
            // Reuse preparePattern's original paid-source forecast, without
            // another coordinator/source-history scan for each proposal.
            var remaining=new double[targets.size()];
            for(int i=0;i<targets.size();i++){var target=targets.get(i);remaining[i]=Math.max(0,(double)target.health()+target.absorption()-pending.getOrDefault(target.id(),0.0));}
            // Match Program.nativeDamage's original selected-output curve and
            // native float cap exactly. This remains a forecast, never damage.
            double forecast=(float)Math.min(Float.MAX_VALUE,UncappedStatChannels.legacyMagic(6,resource.numerical().outputRawIntelligence())*kind.damageMultiplier);
            directed=directedAssignments(remaining,forecast,count);
        }
        for(int i=0;i<count;i++){
            var target=targets.get(directed!=null?directed.get(i):(pattern==RangedPreferences.BonePattern.PRISON?i/8:i)%(pattern==RangedPreferences.BonePattern.PRISON?Math.min(16,targets.size()):targets.size()));kinds.add(kind);
            colors.add(switch(b.color()){case WHITE->RangedBoneProgram.Color.WHITE;case BLUE->RangedBoneProgram.Color.BLUE;case ORANGE->RangedBoneProgram.Color.ORANGE;
                case MIXED->RangedBoneProgram.Color.values()[i%3];case AUTO->!colored?RangedBoneProgram.Color.WHITE:target.observedVelocity().horizontalDistanceSqr()>.0025?RangedBoneProgram.Color.BLUE:RangedBoneProgram.Color.ORANGE;});
            assigned.add(new RangedBoneProgram.Target(target.id(),target.position(),target.eye(),target.observedVelocity()));
        }
        var program=RangedBoneProgram.layout(owner.position(),owner.getEyePosition(),owner.getLookAngle(),pattern,kinds,colors,assigned,resource.numerical().outputRawIntelligence(),resource.numerical().nativeManaCost());
        var geometry=geometry(owner,program);if(geometry!=Denial.NONE)return deny(geometry);
        var result=new Prepared(owner,choices,observed,resource,program);return result.beforePayment(owner,choices)?new Result(Denial.NONE,Optional.of(result)):deny(Denial.STALE);
    }
    /** Same complete loaded native rod check for every proposal. No payment,
     * body mutation, source, new target observation or work-budget reset. */
    private record SpawnSpace(Vec3 from,Vec3 to,double width){}
    private static Denial geometry(ServerPlayer owner,RangedBoneProgram.Program program){
        var checked=new HashSet<SpawnSpace>();
        for(var bone:program.bones()){
            var space=new SpawnSpace(bone.origin(),bone.tipAt(0),bone.kind().radius*2);
            // Repeated emitters can aim in DIFFERENT directions. Matching
            // origins alone cannot prove another whole rod fits.
            if(!checked.add(space))continue;
            var ray=RangedLoadedBeamTrace.clip(owner,space.from(),space.to(),space.width());
            if(ray.trace().isEmpty())return switch(ray.denial()){
                case WORK_BUDGET,CELL_BOUND,SHAPE_BOUND,NESTED_TRACE->Denial.WORK_BUDGET;
                default->Denial.BAD_CONTEXT;
            };
            if(ray.trace().orElseThrow().obstructed())return Denial.TERRAIN;
        }
        return Denial.NONE;
    }
}
