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
    private static RangedPreferences.BonePattern choose(RangedPreferences.Bones b,RangedDevelopmentLimits stage,List<RangedCombatObservation.Target> targets,List<RangedPreferences.BonePattern> recent,long seed){
        if(b.pattern()!=RangedPreferences.BonePattern.ADAPTIVE)return b.pattern();
        var options=new ArrayList<RangedPreferences.BonePattern>();
        for(var p:RangedPreferences.BonePattern.values())if(p!=RangedPreferences.BonePattern.ADAPTIVE&&unlocked(p,stage))options.add(p);
        if(b.random()==RangedPreferences.RandomStyle.CHAOTIC)return options.get(Math.floorMod(Long.hashCode(seed),options.size()));
        boolean cluster=targets.stream().anyMatch(t->targets.stream().filter(other->t.position().distanceToSqr(other.position())<=25).count()>=3);
        // Tactical variety uses actual bodies/motion only. Recent successful
        // native casts reduce priority; rejected plans never update history.
        options.sort(Comparator.<RangedPreferences.BonePattern>comparingInt(p->{
            int score=p==RangedPreferences.BonePattern.BARRAGE?2:0;
            if(cluster&&(p==RangedPreferences.BonePattern.WAVE||p==RangedPreferences.BonePattern.ERUPTION))score+=4;
            if(targets.size()==1&&p==RangedPreferences.BonePattern.PRISON)score+=2;
            score-=3*Collections.frequency(recent,p);return score;
        }).reversed().thenComparingInt(p->Math.floorMod(Long.hashCode(seed^p.ordinal()*0x9E3779B97F4A7C15L),1024)));
        return options.getFirst();
    }
    public static Result prepare(ServerPlayer owner,RangedPreferences choices,RangedCombatObservation observed,RangedCombatRuntime runtime,
            RangedDevelopmentLimits stage,List<RangedManaForecast.Demand> committed,int emergency,List<RangedPreferences.BonePattern> recent){
        if(owner==null||choices==null||runtime==null||stage==null||recent==null||recent.size()>4||!runtime.live())return deny(Denial.BAD_CONTEXT);
        if(observed==null||!observed.belongsTo(owner))return deny(Denial.STALE);
        var targets=observed.targets();if(targets.stream().anyMatch(RangedCombatObservation.Target::focused))targets=targets.stream().filter(RangedCombatObservation.Target::focused).toList();
        if(targets.isEmpty())return deny(Denial.NO_TARGET);
        if(!RangedWorldWorkBudget.tryUse(owner,owner.getBoundingBox().inflate(64),32+targets.size()*targets.size()/16))return deny(Denial.WORK_BUDGET);
        var b=choices.bones();var pattern=choose(b,stage,targets,recent,owner.server.getTickCount()^owner.getUUID().getLeastSignificantBits());
        if(!unlocked(pattern,stage))return deny(Denial.LOCKED_PATTERN);
        boolean colored=JudgmentNativeAccess.view(owner).filter(JudgmentNativeAccess.View::soulWarden).isPresent();
        if(!colored&&b.color()!=RangedPreferences.BoneColor.AUTO&&b.color()!=RangedPreferences.BoneColor.WHITE)return deny(Denial.LOCKED_COLOR);
        var kind=switch(b.size()){case AUTO,STANDARD->RangedBoneProgram.Kind.STANDARD;case HEAVY->RangedBoneProgram.Kind.HEAVY;case COLOSSAL->RangedBoneProgram.Kind.COLOSSAL;};
        if(kind==RangedBoneProgram.Kind.HEAVY&&stage.ordinal()<RangedDevelopmentLimits.ADVANCED.ordinal()
                ||kind==RangedBoneProgram.Kind.COLOSSAL&&stage.ordinal()<RangedDevelopmentLimits.MASTER.ordinal())return deny(Denial.LOCKED_SIZE);
        runtime.capacity().tick(owner.server.getTickCount());int free=RangedEarnedDevelopment.limits(owner,stage).bones()-runtime.capacity().occupied().bones();
        int maximum=Math.min(384,free/kind.points);if(maximum<1)return deny(Denial.CAPACITY);
        boolean manual=b.quantity()>0;double full=UncappedStatChannels.legacyMagic(6,TemporaryStatBonusManager.effectiveIntelligence(owner))*kind.damageMultiplier;
        double unmet=0;var pending=runtime.committedDamage();for(var t:targets)unmet+=Math.max(0,(double)t.health()+t.absorption()-pending.getOrDefault(t.id(),0.0));
        if(!manual&&unmet<=0)return deny(Denial.NO_TARGET);
        int count=manual?b.quantity():(int)Math.max(1,Math.min(maximum,Math.ceil(unmet/Math.max(1,full))));
        if(pattern==RangedPreferences.BonePattern.PRISON){
            var prison=RangedBoneProgram.prisonCount(free,kind,targets.size(),b.quantity());
            if(prison.isEmpty())return deny(Denial.CAPACITY);count=prison.getAsInt();
        }
        if(count>maximum)return deny(Denial.CAPACITY);
        var limits=RangedEarnedDevelopment.limits(owner,stage);
        var priced=RangedManaPlanner.work(owner,choices,runtime.capacity(),limits,RangedManaPlanner.Pool.BONES,count*kind.points,b.outputFraction(),1,emergency,committed,runtime.spending(),UncappedProgressionRules.Band.NOMINAL);
        if(priced.quote().isEmpty())return deny(priced.denial()==RangedManaPlanner.Denial.WORK_BUDGET?Denial.WORK_BUDGET:Denial.RESOURCE);
        var resource=priced.quote().orElseThrow();var kinds=new ArrayList<RangedBoneProgram.Kind>(count);var colors=new ArrayList<RangedBoneProgram.Color>(count);var assigned=new ArrayList<RangedBoneProgram.Target>(count);
        for(int i=0;i<count;i++){
            var target=targets.get((pattern==RangedPreferences.BonePattern.PRISON?i/8:i)%(pattern==RangedPreferences.BonePattern.PRISON?Math.min(16,targets.size()):targets.size()));kinds.add(kind);
            colors.add(switch(b.color()){case WHITE->RangedBoneProgram.Color.WHITE;case BLUE->RangedBoneProgram.Color.BLUE;case ORANGE->RangedBoneProgram.Color.ORANGE;
                case MIXED->RangedBoneProgram.Color.values()[i%3];case AUTO->!colored?RangedBoneProgram.Color.WHITE:target.observedVelocity().horizontalDistanceSqr()>.0025?RangedBoneProgram.Color.BLUE:RangedBoneProgram.Color.ORANGE;});
            assigned.add(new RangedBoneProgram.Target(target.id(),target.position(),target.eye(),target.observedVelocity()));
        }
        var program=RangedBoneProgram.layout(owner.position(),owner.getEyePosition(),owner.getLookAngle(),pattern,kinds,colors,assigned,resource.numerical().outputRawIntelligence(),resource.numerical().nativeManaCost());
        var checked=new HashSet<Vec3>();
        for(var bone:program.bones())if(checked.add(bone.origin())){
            var ray=RangedLoadedBeamTrace.clip(owner,bone.origin(),bone.origin().add(0,.01,0),bone.kind().radius*2);
            if(ray.trace().isEmpty())return deny(ray.denial()==RangedLoadedBeamTrace.Denial.WORK_BUDGET?Denial.WORK_BUDGET:Denial.TERRAIN);
            if(ray.trace().orElseThrow().obstructed())return deny(Denial.TERRAIN);
        }
        var result=new Prepared(owner,choices,observed,resource,program);return result.beforePayment(owner,choices)?new Result(Denial.NONE,Optional.of(result)):deny(Denial.STALE);
    }
}
