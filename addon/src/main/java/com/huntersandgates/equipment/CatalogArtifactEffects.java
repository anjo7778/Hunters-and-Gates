package com.huntersandgates.equipment;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.PowerTargets;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.data.DungeonDataManager;
import net.solocraft.entity.DatapackGateEntity;

/** Finite native artifact effects. Read-only preparation never spends charges or creates entities. */
public final class CatalogArtifactEffects {
    public enum Mode { GATE_SCAN, BLINK, TARGET_STATUS, KNOCKBACK, SELF_STATUS, CLEANSE, HEAL, THAW, FIRE_REDUCE, AIR_RESTORE, ALLY_HEAL, ALLY_CLEANSE, ALLY_STATUS, TARGET_FREEZE, TARGET_IGNITE, SOUL_WARD, SUMMON_RALLY, DISPEL }
    public record Effect(Mode mode,Holder<MobEffect> status,int ticks,int amplifier,double amount){
        public Effect{
            if(mode==null||!Double.isFinite(amount)||amount<0||amount>1200||ticks<0||ticks>1200||amplifier<0||amplifier>2)
                throw new IllegalArgumentException("Invalid finite artifact effect");
            if((mode==Mode.SELF_STATUS||mode==Mode.TARGET_STATUS||mode==Mode.ALLY_STATUS)!=(status!=null))
                throw new IllegalArgumentException("Missing or extraneous native status");
            if(status!=null&&ticks<1)throw new IllegalArgumentException("Status needs a real duration");
            boolean valid=switch(mode){
                case GATE_SCAN -> amount>=1&&amount<=128;
                case BLINK -> amount>=1&&amount<=6;
                case TARGET_STATUS,SELF_STATUS -> amount==0;
                case ALLY_STATUS -> amount==0&&status.value().isBeneficial();
                case TARGET_FREEZE,TARGET_IGNITE -> ticks==0&&amplifier==0&&amount>=1&&amount<=200&&amount==Math.floor(amount);
                case KNOCKBACK -> amount>0&&amount<=1.5;
                case CLEANSE -> amount>=1&&amount<=3&&amount==Math.floor(amount);
                case HEAL,ALLY_HEAL -> ticks==0&&amplifier==0&&amount>0&&amount<=8;
                case ALLY_CLEANSE -> ticks==0&&amplifier==0&&amount>=1&&amount<=3&&amount==Math.floor(amount);
                case THAW,FIRE_REDUCE -> ticks==0&&amplifier==0&&amount>=1&&amount<=400&&amount==Math.floor(amount);
                case AIR_RESTORE -> ticks==0&&amplifier==0&&amount>=1&&amount<=300&&amount==Math.floor(amount);
                case SOUL_WARD -> ticks>=20&&ticks<=300&&amplifier==0&&amount==0;
                case SUMMON_RALLY -> ticks==0&&amplifier==0&&amount>0&&amount<=8;
                case DISPEL -> ticks==0&&amplifier==0&&amount>=1&&amount<=2&&amount==Math.floor(amount);
            };
            if(!valid)throw new IllegalArgumentException("Invalid effect magnitude for "+mode);
        }
    }
    private static boolean eligible(ServerPlayer player){
        return UniqueAegisService.survival(player)&&NativeHunterAccess.isAwakened(player)
            &&!PowerOperations.suppressed(player)&&!PowerOperations.phasing(player)
            &&!com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(player);
    }
    public static boolean available(ServerPlayer player,Effect e){
        if(!eligible(player)||e==null)return false;
        return switch(e.mode()){
            case GATE_SCAN -> nearestGate(player,e.amount()).isPresent();
            case BLINK -> destination(player,e.amount()).isPresent();
            case TARGET_STATUS -> {
                var target=PowerTargets.aimed(player,8);
                yield target!=null&&!target.hasEffect(e.status());
            }
            case KNOCKBACK -> PowerTargets.aimed(player,6)!=null;
            case SELF_STATUS -> !player.hasEffect(e.status());
            case CLEANSE,HEAL,THAW,FIRE_REDUCE,AIR_RESTORE -> recoveryAvailable(player,e);
            case ALLY_HEAL,ALLY_CLEANSE -> nearestAfflictedAlly(player,e.mode()).isPresent();
            case ALLY_STATUS -> nearestUnbuffedAlly(player,e).isPresent();
            case TARGET_FREEZE,TARGET_IGNITE -> elementalTarget(player,e)!=null;
            case SOUL_WARD -> SoulAnchorWard.canArm(player);
            case SUMMON_RALLY -> !woundedSummons(player).isEmpty();
            case DISPEL -> dispelTarget(player)!=null;
        };
    }
    public static boolean apply(ServerPlayer player,Effect e){
        if(!eligible(player)||e==null)return false;
        return switch(e.mode()){
            case GATE_SCAN -> {
                var target=nearestGate(player,e.amount()).orElse(null);
                if(target==null)yield false;
                var id=DatapackDungeonGateHandler.binding(target).orElseThrow();
                var rank=NativeExpansionDepositContext.identify(target).map(x->x.pilot().rank()).orElseGet(
                    ()->DatapackDungeonGateHandler.rank(target).map(x->"native carrier "+x.name()).orElse("unrated"));
                BlockPos pos=target.blockPosition();
                player.displayClientMessage(Component.literal("Nearest loaded bound gate: "+id+" ["+rank+"] at "
                    +pos.getX()+", "+pos.getY()+", "+pos.getZ()+" ("+Math.round(player.distanceTo(target))+" blocks)"),false);
                yield true;
            }
            case BLINK -> {
                var dest=destination(player,e.amount()).orElse(null);
                yield dest!=null&&PowerTargets.safeTeleport(player,dest);
            }
            case TARGET_STATUS -> {
                var target=PowerTargets.aimed(player,8);
                yield applyStatus(target,e);
            }
            case KNOCKBACK -> applyKnockback(player,PowerTargets.aimed(player,6),e);
            case SELF_STATUS -> applyStatus(player,e);
            case CLEANSE,HEAL,THAW,FIRE_REDUCE,AIR_RESTORE -> applyRecovery(player,e);
            case ALLY_HEAL -> {
                var ally=nearestAfflictedAlly(player,e.mode()).orElse(null);
                if(ally==null)yield false;
                float before=ally.getHealth();
                ally.heal((float)Math.min(e.amount(),ally.getMaxHealth()-before));
                yield ally.getHealth()>before;
            }
            case ALLY_CLEANSE -> {
                var ally=nearestAfflictedAlly(player,e.mode()).orElse(null);
                if(ally==null)yield false;
                int removed=0;
                for(var effect:ally.getActiveEffects().stream().filter(x->!x.getEffect().value().isBeneficial())
                    .sorted(Comparator.comparingInt(MobEffectInstance::getDuration).reversed()).toList()){
                    if(removed>=(int)e.amount()||!validAlly(player,ally))break;
                    if(ally.removeEffect(effect.getEffect()))removed++;
                }
                yield removed>0;
            }
            case ALLY_STATUS -> {
                var ally=nearestUnbuffedAlly(player,e).orElse(null);
                yield ally!=null&&ally.addEffect(new MobEffectInstance(e.status(),e.ticks(),e.amplifier()));
            }
            case TARGET_FREEZE,TARGET_IGNITE -> applyElemental(elementalTarget(player,e),e);
            case SOUL_WARD -> SoulAnchorWard.arm(player,e.ticks());
            case SUMMON_RALLY -> {
                boolean changed=false;
                for(var summon:woundedSummons(player)){
                    if(!eligible(player)||!com.huntersandgates.platform.PowerRuntime.liveOwnedSummons(player).contains(summon)
                        ||!validAlly(player,summon))continue;
                    float before=summon.getHealth();
                    float missing=summon.getMaxHealth()-before;
                    if(!Float.isFinite(missing)||missing<=0)continue;
                    summon.heal((float)Math.min(e.amount(),missing));
                    changed|=summon.getHealth()>before;
                }
                yield changed;
            }
            case DISPEL -> {
                var foe=dispelTarget(player);
                yield applyDispel(foe,e,()->eligible(player)&&validHostile(player,foe));
            }
        };
    }
    /** Shared finite status operation. Caller must authenticate the recipient and pay the actual item. */
    public static boolean statusAvailable(LivingEntity recipient,Effect effect){
        if(recipient==null||effect==null||!recipient.isAlive()||recipient.isRemoved()||effect.status()==null)return false;
        return (effect.mode()==Mode.SELF_STATUS||effect.mode()==Mode.TARGET_STATUS||effect.mode()==Mode.ALLY_STATUS)
            &&!recipient.hasEffect(effect.status());
    }
    public static boolean applyStatus(LivingEntity recipient,Effect effect){
        return recipient!=null&&!recipient.level().isClientSide&&recipient.getServer()!=null
            &&recipient.getServer().isSameThread()&&statusAvailable(recipient,effect)
            &&recipient.addEffect(new MobEffectInstance(effect.status(),effect.ticks(),effect.amplifier()));
    }
    /** Shared native self-recovery effects; caller owns eligibility, charge debit and cooldown. */
    public static boolean recoveryAvailable(LivingEntity actor,Effect e){
        if(actor==null||e==null||!actor.isAlive())return false;
        return switch(e.mode()){
            case CLEANSE -> actor.getActiveEffects().stream().anyMatch(x->!x.getEffect().value().isBeneficial());
            case HEAL -> actor.getHealth()<actor.getMaxHealth();
            case THAW -> actor.getTicksFrozen()>0;
            case FIRE_REDUCE -> actor.getRemainingFireTicks()>0;
            case AIR_RESTORE -> actor.getMaxAirSupply()>0&&actor.getAirSupply()<actor.getMaxAirSupply();
            default -> false;
        };
    }
    public static boolean applyRecovery(LivingEntity actor,Effect e){
        if(actor==null||actor.level().isClientSide||actor.getServer()==null
                ||!actor.getServer().isSameThread()||!recoveryAvailable(actor,e))return false;
        return switch(e.mode()){
            case CLEANSE -> {
                int removed=0;
                for(var effect:actor.getActiveEffects().stream().filter(x->!x.getEffect().value().isBeneficial())
                    .sorted(Comparator.comparingInt(MobEffectInstance::getDuration).reversed()).toList()){
                    if(removed>=(int)e.amount())break;
                    if(actor.removeEffect(effect.getEffect()))removed++;
                }
                yield removed>0;
            }
            case HEAL -> {
                float before=actor.getHealth();
                if(before>=actor.getMaxHealth())yield false;
                actor.heal((float)e.amount());
                yield actor.getHealth()>before;
            }
            case THAW -> {
                int before=actor.getTicksFrozen();
                if(before<=0)yield false;
                actor.setTicksFrozen(Math.max(0,before-(int)e.amount()));
                yield actor.getTicksFrozen()<before;
            }
            case FIRE_REDUCE -> {
                int before=actor.getRemainingFireTicks();
                if(before<=0)yield false;
                actor.setRemainingFireTicks(Math.max(0,before-(int)e.amount()));
                yield actor.getRemainingFireTicks()<before;
            }
            case AIR_RESTORE -> {
                int before=actor.getAirSupply(),maximum=actor.getMaxAirSupply();
                if(maximum<=0||before>=maximum)yield false;
                actor.setAirSupply((int)Math.min((long)maximum,(long)before+(int)e.amount()));
                yield actor.getAirSupply()>before;
            }
            default -> false;
        };
    }
    private static boolean validHostile(ServerPlayer player,LivingEntity foe){
        return foe!=null&&foe.isAlive()&&!foe.isRemoved()&&foe.level()==player.level()
            &&foe.distanceToSqr(player)<=64&&NativeHunterAccess.isValidTarget(player,foe)
            &&!PowerTargets.ally(player,foe)&&!com.huntersandgates.tournament.TournamentService.protectedEntity(foe)
            &&PowerCombat.hasLoadedLineOfSight(player,foe);
    }
    private static java.util.List<LivingEntity> woundedSummons(ServerPlayer player){
        return com.huntersandgates.platform.PowerRuntime.liveOwnedSummons(player).stream()
            .filter(s->validAlly(player,s)&&Float.isFinite(s.getHealth())&&Float.isFinite(s.getMaxHealth())&&s.getHealth()<s.getMaxHealth())
            .sorted(Comparator.comparingDouble((LivingEntity s)->s.distanceToSqr(player)).thenComparing(LivingEntity::getUUID))
            .limit(4).toList();
    }
    /** Only reviewed finite vanilla combat buffs. No arbitrary innate, persistent or custom power state. */
    private static java.util.List<MobEffectInstance> dispellable(LivingEntity foe){
        var allowed=java.util.Set.of(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED,
            net.minecraft.world.effect.MobEffects.DAMAGE_BOOST,net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE,
            net.minecraft.world.effect.MobEffects.REGENERATION,net.minecraft.world.effect.MobEffects.ABSORPTION);
        return foe.getActiveEffects().stream().filter(e->allowed.contains(e.getEffect())&&e.getDuration()>0&&e.getDuration()<=1200)
            .sorted(Comparator.comparingInt(MobEffectInstance::getDuration).reversed()
                .thenComparing(e->net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getKey(e.getEffect().value()).toString()))
            .toList();
    }
    /** Share the reviewed finite vanilla buff whitelist, never arbitrary power state. */
    public static int dispellableCount(LivingEntity foe){
        return foe==null||!foe.isAlive()||foe.isRemoved()?0:dispellable(foe).size();
    }
    public static boolean applyDispel(LivingEntity foe,Effect e,java.util.function.BooleanSupplier stillAuthorized){
        if(foe==null||e==null||e.mode()!=Mode.DISPEL||stillAuthorized==null
                ||foe.level().isClientSide||foe.getServer()==null||!foe.getServer().isSameThread()
                ||!foe.isAlive()||foe.isRemoved()||!stillAuthorized.getAsBoolean())return false;
        int removed=0;
        for(var effect:dispellable(foe)){
            if(removed>=(int)e.amount()||!stillAuthorized.getAsBoolean())break;
            var current=foe.getEffect(effect.getEffect());
            if(current==effect&&foe.removeEffect(effect.getEffect()))removed++;
        }
        return removed>0;
    }
    public static boolean applyKnockback(LivingEntity actor,LivingEntity foe,Effect e){
        if(actor==null||foe==null||actor==foe||e==null||e.mode()!=Mode.KNOCKBACK
                ||!actor.isAlive()||!foe.isAlive()||foe.isRemoved()||actor.level()!=foe.level()
                ||actor.level().isClientSide||actor.getServer()==null||!actor.getServer().isSameThread()
                ||actor.distanceToSqr(foe)>36)return false;
        Vec3 before=foe.getDeltaMovement();
        foe.knockback(e.amount(),actor.getX()-foe.getX(),actor.getZ()-foe.getZ());
        return foe.getDeltaMovement().distanceToSqr(before)>1e-8;
    }
    private static LivingEntity dispelTarget(ServerPlayer player){
        var foe=PowerTargets.aimed(player,8);
        return validHostile(player,foe)&&!dispellable(foe).isEmpty()?foe:null;
    }
    private static LivingEntity elementalTarget(ServerPlayer player,Effect e){
        var foe=PowerTargets.aimed(player,8);
        if(!validHostile(player,foe))return null;
        return elementalAvailable(foe,e)?foe:null;
    }
    /** Caller authenticates the actual hostile recipient before this native effect. */
    public static boolean elementalAvailable(LivingEntity foe,Effect e){
        if(foe==null||e==null||!foe.isAlive()||foe.isRemoved())return false;
        return switch(e.mode()){
            case TARGET_FREEZE -> foe.canFreeze()&&foe.getTicksFrozen()<foe.getTicksRequiredToFreeze();
            case TARGET_IGNITE -> !foe.fireImmune()&&!foe.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE)
                &&foe.getRemainingFireTicks()<e.amount();
            default -> false;
        };
    }
    public static boolean applyElemental(LivingEntity foe,Effect e){
        if(!elementalAvailable(foe,e)||foe.level().isClientSide||foe.getServer()==null
                ||!foe.getServer().isSameThread())return false;
        if(e.mode()==Mode.TARGET_FREEZE){
            int before=foe.getTicksFrozen();
            foe.setTicksFrozen((int)Math.min((long)foe.getTicksRequiredToFreeze(),(long)before+(int)e.amount()));
            return foe.getTicksFrozen()>before;
        }
        int before=foe.getRemainingFireTicks();
        foe.setRemainingFireTicks((int)e.amount());
        return foe.getRemainingFireTicks()>before;
    }
    private static Optional<LivingEntity> nearestUnbuffedAlly(ServerPlayer player,Effect e){
        return player.serverLevel().getEntitiesOfClass(LivingEntity.class,player.getBoundingBox().inflate(8),
            ally->validAlly(player,ally)&&!ally.hasEffect(e.status())
                &&(!e.status().equals(net.minecraft.world.effect.MobEffects.ABSORPTION)||ally.getAbsorptionAmount()<=0))
            .stream().min(Comparator.comparingDouble((LivingEntity ally)->ally.distanceToSqr(player)).thenComparing(LivingEntity::getUUID));
    }
    private static boolean validAlly(ServerPlayer player,LivingEntity ally){
        return ally!=player&&ally.isAlive()&&!ally.isRemoved()&&!ally.isSpectator()
            &&!(ally instanceof net.minecraft.world.entity.player.Player p&&p.isCreative())
            &&ally.level()==player.level()&&ally.distanceToSqr(player)<=64
            &&!com.huntersandgates.tournament.TournamentService.protectedEntity(ally)
            &&PowerTargets.ally(player,ally)&&PowerCombat.hasLoadedLineOfSight(player,ally);
    }
    /** Only actual native allies in loaded, visible, eight-block range. Never self or protected participants. */
    private static Optional<LivingEntity> nearestAfflictedAlly(ServerPlayer player,Mode mode){
        if(!eligible(player)||(mode!=Mode.ALLY_HEAL&&mode!=Mode.ALLY_CLEANSE))return Optional.empty();
        return player.serverLevel().getEntitiesOfClass(LivingEntity.class,player.getBoundingBox().inflate(8),
            ally->validAlly(player,ally)&&(mode==Mode.ALLY_HEAL
                ?Float.isFinite(ally.getHealth())&&Float.isFinite(ally.getMaxHealth())&&ally.getHealth()<ally.getMaxHealth()
                :ally.getActiveEffects().stream().anyMatch(e->!e.getEffect().value().isBeneficial())))
            .stream().min(Comparator.comparingDouble((LivingEntity ally)->ally.distanceToSqr(player)).thenComparing(LivingEntity::getUUID));
    }
    /** Only native bound datapack gates currently present in this dimension's entity index. */
    public static Optional<DatapackGateEntity> nearestGate(ServerPlayer player,double range){
        if(player==null||!Double.isFinite(range)||range<1||range>128||player.getServer()==null||!player.getServer().isSameThread())return Optional.empty();
        return player.serverLevel().getEntitiesOfClass(DatapackGateEntity.class,player.getBoundingBox().inflate(range),
            gate->!gate.isRemoved()&&gate.distanceToSqr(player)<=range*range
                &&DatapackDungeonGateHandler.rank(gate).isPresent()
                &&DatapackDungeonGateHandler.binding(gate).filter(id->DungeonDataManager.snapshot().dungeon(id).isPresent()).isPresent())
            .stream().min(Comparator.comparingDouble((DatapackGateEntity gate)->player.distanceToSqr(gate)).thenComparing(DatapackGateEntity::getUUID));
    }
    /** Swept-body, same-level movement; no collision bypass, loaded-chunk generation, or vehicle teleport. */
    public static Optional<Vec3> destination(ServerPlayer player,double distance){
        return player==null?Optional.empty():sweptDestination(player,player.getLookAngle(),distance);
    }
    /** Exact shared swept-body check for an explicitly prepared horizontal direction. */
    public static Optional<Vec3> sweptDestination(LivingEntity actor,Vec3 heading,double distance){
        if(actor==null||heading==null||!Double.isFinite(distance)||distance<1||distance>6||actor.isPassenger()
            ||!(actor.level() instanceof net.minecraft.server.level.ServerLevel level)
            ||!level.getServer().isSameThread())return Optional.empty();
        var direction=heading.multiply(1,0,1);
        if(!Double.isFinite(direction.lengthSqr())||direction.lengthSqr()<.001)return Optional.empty();
        direction=direction.normalize();
        int steps=(int)Math.ceil(distance/.25);
        for(int i=1;i<=steps;i++){
            var body=actor.getBoundingBox().move(direction.scale(Math.min(distance,i*.25)));
            if(!PowerCombat.isLoadedAndUnobstructed(level,actor,body.deflate(.01)))return Optional.empty();
        }
        Vec3 target=actor.position().add(direction.scale(distance));
        return level.getWorldBorder().isWithinBounds(BlockPos.containing(target))
            &&PowerTargets.standable(actor,target)?Optional.of(target):Optional.empty();
    }
    private CatalogArtifactEffects(){}
}
