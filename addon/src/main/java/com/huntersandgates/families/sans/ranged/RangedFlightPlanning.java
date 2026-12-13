package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.power.PowerCombat;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.HunterMana;

/** One read-only personal movement quote through the existing native bank.
 * Flight uses the original attribute/input owner and never loads terrain. */
public final class RangedFlightPlanning {
    public record Choice(float speed,RangedManaPlanner.WorkQuote resource){}
    public static final class Prepared {
        private final ServerPlayer owner;
        private final ServerLevel level;
        private final PowerCatalog.Ability original;
        private final Choice choice;
        private Prepared(ServerPlayer owner,PowerCatalog.Ability original,Choice choice){
            this.owner=owner;level=owner.serverLevel();this.original=original;this.choice=choice;
        }
        public RangedManaPlanner.WorkQuote resource(){return choice.resource();}
        public float speed(){return choice.speed();}
        public boolean retained(ServerPlayer actor){return actor==owner&&actor.serverLevel()==level&&available(actor,original);}
        public boolean currentObservation(ServerPlayer actor){return retained(actor)&&!actor.mayFly()&&!actor.isNoGravity()
                &&supported(actor,RangedEarnedDevelopment.current(actor));}
    }
    private RangedFlightPlanning(){}
    public static boolean available(ServerPlayer owner,PowerCatalog.Ability original){
        return owner!=null&&owner.server.isSameThread()&&owner.isAlive()&&!owner.isRemoved()
                &&!owner.isCreative()&&!owner.isSpectator()&&!owner.isInvulnerable()&&!owner.noPhysics
                &&original!=null&&RangedFlightRules.ROOT.equals(original.id())&&original.family().equals("sans")
                &&PowerCatalog.get().abilities().get(original.id())==original&&HunterAdvancements.permits(owner,original)
                &&RangedJobTrial.adopted(owner)&&RangedLearningEligibility.utilityUnlocked(owner,original.id());
    }
    public static Optional<Prepared> prepare(ServerPlayer owner,PowerCatalog.Ability original,RangedPreferences choices,
            RangedCombatRuntime runtime,RangedDevelopmentLimits development){
        if(!available(owner,original)||owner.mayFly()||owner.isNoGravity()||!RangedFlightController.canAdmit(owner)
                ||!supported(owner,development))return Optional.empty();
        return choose(owner,choices,runtime,development,null).map(choice->new Prepared(owner,original,choice));
    }
    static Optional<Choice> choose(ServerPlayer owner,RangedPreferences choices,RangedCombatRuntime runtime,
            RangedDevelopmentLimits development,LeasedFamilyController existing){
        if(owner==null||choices==null||runtime==null||!runtime.live()||development==null||!supported(owner,development))return Optional.empty();
        int emergency=HunterMana.cost(owner,AbilityCost.LOW);if(emergency<1||HunterMana.isFree(owner))return Optional.empty();
        float speed=RangedFlightRules.speed(development,owner.getAttributeValue(Attributes.MOVEMENT_SPEED));
        return RangedManaPlanner.motion(owner,choices,runtime.capacity(),RangedEarnedDevelopment.limits(owner,development),
                RangedFlightRules.workload(speed),emergency,runtime.spending(),runtime.manaDemands(existing)).quote()
                .map(quote->new Choice(speed,quote));
    }
    static boolean supported(ServerPlayer owner,RangedDevelopmentLimits development){
        if(owner==null||development==null||owner.isPassenger()||owner.isVehicle()||owner.isNoGravity()||owner.isInWater()||owner.isInLava()
                ||owner.isFallFlying()||owner.isSleeping()||PowerOperations.externalMotionBlocked(owner)
                ||!owner.serverLevel().getWorldBorder().isWithinBounds(owner.getBoundingBox())
                ||owner.getBoundingBox().maxY>=owner.level().getMaxBuildHeight()
                ||!PowerCombat.isLoadedAndUnobstructed(owner.serverLevel(),owner,owner.getBoundingBox()))return false;
        if(!RangedWorldWorkBudget.tryUse(owner,owner.getBoundingBox(),16+RangedFlightRules.maximumHeight(development)))return false;
        var view=PowerCombat.loadedTerrainView(owner.serverLevel());var feet=BlockPos.containing(owner.position());
        for(int down=1;down<=RangedFlightRules.maximumHeight(development);down++){
            var pos=feet.below(down);
            if(pos.getY()<owner.level().getMinBuildHeight()||owner.serverLevel().getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)==null)return false;
            if(view.getBlockState(pos).isFaceSturdy(view,pos,Direction.UP))return true;
        }
        return false;
    }
}
