package com.huntersandgates.families.earth.gametest;

import com.huntersandgates.families.earth.FaultField;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

public final class EarthNativeProbe implements FamilyGameTestProbe {
    private static final org.slf4j.Logger LOGGER=com.mojang.logging.LogUtils.getLogger();
    private record Observation(float targetHealth,long gameTick,String actor,String target){}
    public String familyId(){return "earth";}
    public boolean supports(PowerCatalog.Ability ability){return ability.id().equals("earth_fault_line")||ability.id().equals("earth_terraced_battlefield");}
    public Object capture(Context context){return new Observation(context.target().getHealth(),context.helper().getLevel().getGameTime(),
            entityState(context.actor()),entityState(context.target()));}
    public int maximumObservationTicks(PowerCatalog.Ability ability){return 34;}
    public void verify(Context context,Object before){
        var observation=(Observation)before;
        var fields=context.helper().getLevel().getEntitiesOfClass(FaultField.class,context.actor().getBoundingBox().inflate(20),
                field->field.ownedBy(context.actor())&&field.sourceAbility().equals(context.ability().id()));
        String diagnostic=diagnostic(context,observation,fields);
        LOGGER.info("EARTH_NATIVE final observation: {}",diagnostic);
        context.helper().assertTrue(fields.size()==1,"One native cast creates one canonical Earth controller; "+diagnostic);
        var field=fields.getFirst(); int expected=context.ability().steps().getFirst().integer("node_count",0);
        context.helper().assertTrue(field.leaseValid()&&field.cells().size()==expected,"Every stone terrace retains loaded connected support and a source lease; "+diagnostic);
        context.helper().assertTrue(field.hits()>0&&context.target().getHealth()<observation.targetHealth(),"The actual grounded field strikes the native eligible target; "+diagnostic);
    }
    private static String diagnostic(Context context,Observation before,List<FaultField> fields){
        long now=context.helper().getLevel().getGameTime();
        return "ability="+context.ability().id()+", npc="+context.npc()+", cast/callbackTick="+before.gameTick()+"/"+now
                +", worldElapsed="+(now-before.gameTick())+", targetHealth="+before.targetHealth()+"->"+context.target().getHealth()
                +", nativeTargetValid="+NativeHunterAccess.isValidTarget(context.actor(),context.target())
                +", loadedLineOfSight="+PowerCombat.hasLoadedLineOfSight(context.actor(),context.target())
                +", beforeActor={"+before.actor()+"}, beforeTarget={"+before.target()+"}"
                +", actor={"+entityState(context.actor())+"}, target={"+entityState(context.target())+"}"
                +", controllers="+fields.stream().map(field->fieldState(context,field)).toList();
    }
    private static String entityState(LivingEntity entity){
        var level=entity.level();var support=BlockPos.containing(entity.position().add(0,-.08,0));
        boolean supportLoaded=level.hasChunkAt(support);var block=supportLoaded?level.getBlockState(support):null;
        return "position="+entity.position()+", velocity="+entity.getDeltaMovement()+", ticks="+entity.tickCount
                +", entityTicking="+(level instanceof ServerLevel server&&server.isPositionEntityTicking(entity.blockPosition()))
                +", alive="+entity.isAlive()+", removed="+entity.isRemoved()+", noGravity="+entity.isNoGravity()+", onGround="+entity.onGround()
                +", health="+entity.getHealth()+", absorption="+entity.getAbsorptionAmount()+", invulnerableTime="+entity.invulnerableTime
                +", support="+support+", supportLoaded="+supportLoaded+", supportBlock="+block
                +", supportSturdy="+(block!=null&&block.isFaceSturdy(level,support,Direction.UP));
    }
    private static String fieldState(Context context,FaultField field){
        var target=context.target();var cells=field.cells();
        return "{id="+field.getId()+", controllerAge="+field.controllerAge()+", ticks="+field.tickCount
                +", entityTicking="+context.helper().getLevel().isPositionEntityTicking(field.blockPosition())
                +", lease="+field.leaseValid()+", hits="+field.hits()+", held="+field.heldCount()+", position="+field.position()
                +", targetHeightDelta="+(target.getY()-field.getY())
                +", nearestCellDistanceSqr="+cells.stream().mapToDouble(cell->target.position().distanceToSqr(cell.position())).min().orElse(Double.NaN)
                +", cells="+cells.stream().map(cell->"{position="+cell.position()+", phase="+cell.phase()
                        +", targetDistanceSqr="+target.position().distanceToSqr(cell.position())+"}").toList()+"}";
    }
}
