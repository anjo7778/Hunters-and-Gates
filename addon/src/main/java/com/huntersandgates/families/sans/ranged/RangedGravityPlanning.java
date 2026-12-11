package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.UncappedProgressionRules;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** Read-only original-body and common native mana preparation. No RNG action
 * selection, control interval, motion, native payment or damage is created. */
public final class RangedGravityPlanning {
    public enum Denial { NONE,CONTEXT,STALE,NO_TARGET,COUNT,DURATION,LOCKED,RESOURCE,MASS,WORK_BUDGET }
    public record Result(Denial denial,Optional<Prepared> prepared){}
    public static int targetLimit(RangedDevelopmentLimits stage){return switch(stage){case BEGINNER->1;case INTERMEDIATE->2;case ADVANCED->4;case MASTER->6;case MONARCH->8;case PARTIAL_AUTHORITY->12;default->16;};}
    public static final class Prepared {
        private final ServerPlayer owner;private final UUID session;private final Vec3 ownerPosition;
        private final RangedCombatObservation observation;private final RangedManaPlanner.WorkQuote resource;
        private final RangedGravityProgram program;private final Map<UUID,LivingEntity> bodies;
        private Prepared(ServerPlayer owner,RangedCombatObservation observation,RangedManaPlanner.WorkQuote resource,RangedGravityProgram program,Map<UUID,LivingEntity> bodies){
            this.owner=owner;this.observation=observation;this.resource=resource;this.program=program;this.bodies=Map.copyOf(bodies);
            session=PowerCombat.castSession(owner);ownerPosition=owner.position();
        }
        public RangedManaPlanner.WorkQuote resource(){return resource;}public RangedGravityProgram program(){return program;}
        public Optional<LivingEntity> originalTarget(UUID id){var body=bodies.get(id);return body!=null&&body.isAlive()&&!body.isRemoved()&&body.level()==owner.level()&&owner.serverLevel().getEntity(id)==body?Optional.of(body):Optional.empty();}
        public boolean currentObservation(ServerPlayer p){return p==owner&&ownerPosition.distanceToSqr(p.position())<1e-4&&PowerCombat.isCurrentSession(p,session)&&observation.belongsTo(p)
                &&program.targets().stream().allMatch(t->originalTarget(t.id()).isPresent());}
        public boolean originalFocus(LivingEntity body){return body!=null&&originalTarget(body.getUUID()).filter(b->b==body).isPresent()&&observation.targets().stream().anyMatch(t->t.id().equals(body.getUUID())&&t.focused());}
    }
    private RangedGravityPlanning(){}
    private static Result deny(Denial denial){return new Result(denial,Optional.empty());}
    public static Result prepare(ServerPlayer owner,RangedPreferences choices,RangedCombatObservation observed,RangedCombatRuntime runtime,RangedDevelopmentLimits stage,int emergency){
        if(owner==null||choices==null||observed==null||runtime==null||stage==null||!runtime.live())return deny(Denial.CONTEXT);
        if(!observed.belongsTo(owner))return deny(Denial.STALE);
        var choice=choices.gravity();var targets=observed.targets();
        if(targets.stream().anyMatch(RangedCombatObservation.Target::focused))targets=targets.stream().filter(RangedCombatObservation.Target::focused).toList();
        if(targets.isEmpty())return deny(Denial.NO_TARGET);
        if(choice.action()==RangedPreferences.GravityAction.CRUSH&&stage.ordinal()<RangedDevelopmentLimits.INTERMEDIATE.ordinal()
                ||choice.action()==RangedPreferences.GravityAction.GRIP&&stage.ordinal()<RangedDevelopmentLimits.ADVANCED.ordinal())return deny(Denial.LOCKED);
        int maximum=targetLimit(stage);
        int count=choice.targets()==0?Math.min(maximum,targets.size()):choice.targets();
        if(count<1||count>maximum||count>targets.size())return deny(Denial.COUNT);
        targets=targets.subList(0,count);int duration=choice.durationTicks()==0?switch(choice.action()){case WELL->24;case REPULSION->6;case CRUSH->32;case GRIP->20;}:choice.durationTicks();
        if(duration<4||choice.action()==RangedPreferences.GravityAction.CRUSH&&duration<16)return deny(Denial.DURATION);
        var priced=RangedManaPlanner.work(owner,choices,runtime.capacity(),new RangedCapacityLedger.Limits(stage.blasterPoints,stage.bonePoints),RangedManaPlanner.Pool.UTILITY,
                count,choice.intensity(),Math.max(1,duration/20.0),emergency,runtime.manaDemands(),runtime.spending(),UncappedProgressionRules.Band.NOMINAL);
        if(priced.quote().isEmpty())return deny(priced.denial()==RangedManaPlanner.Denial.WORK_BUDGET?Denial.WORK_BUDGET:Denial.RESOURCE);
        var resource=priced.quote().orElseThrow();var bodies=new LinkedHashMap<UUID,LivingEntity>();var workload=new ArrayList<RangedGravityProgram.Target>();Vec3 center=Vec3.ZERO;
        for(var observedTarget:targets){
            var body=observed.resolve(observedTarget.id()).orElse(null);if(body==null)return deny(Denial.STALE);
            var box=body.getBoundingBox();double mass=box.getXsize()*box.getYsize()*box.getZsize();var attribute=body.getAttribute(Attributes.KNOCKBACK_RESISTANCE);double resistance=attribute==null?0:attribute.getValue();
            double soul=Math.max(NativeHunterAccess.intelligence(body),NativeHunterAccess.strength(body)*.5);
            if(!Double.isFinite(mass)||mass<=0||mass>512||!Double.isFinite(soul)||soul<0||!Double.isFinite(resistance)||resistance<0||resistance>1)return deny(Denial.MASS);
            workload.add(new RangedGravityProgram.Target(body.getUUID(),mass,soul,resistance));bodies.put(body.getUUID(),body);center=center.add(body.position());
        }
        center=choice.action()==RangedPreferences.GravityAction.REPULSION?owner.position():center.scale(1.0/count);
        if(choice.action()==RangedPreferences.GravityAction.WELL){
            var toward=owner.position().subtract(center).multiply(1,0,1);
            if(toward.lengthSqr()>4)center=center.add(toward.normalize().scale(Math.min(1.5,toward.length()*.25)));
        }
        var program=new RangedGravityProgram(choice.action(),workload,center,owner.getLookAngle().normalize(),6,duration,resource.numerical().outputRawIntelligence(),resource.numerical().nativeManaCost());
        if(program.targets().stream().noneMatch(t->program.acceleration(t)>0&&!bodies.get(t.id()).noPhysics&&!(bodies.get(t.id()) instanceof net.minecraft.world.entity.Mob mob&&mob.isNoAi())&&!com.huntersandgates.platform.extensions.NewControlAdmission.immune(bodies.get(t.id()))))return deny(Denial.NO_TARGET);
        var prepared=new Prepared(owner,observed,resource,program,bodies);return prepared.currentObservation(owner)&&resource.current(owner,choices)?new Result(Denial.NONE,Optional.of(prepared)):deny(Denial.STALE);
    }
}
