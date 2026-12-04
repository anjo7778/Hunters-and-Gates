package com.huntersandgates.equipment;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.evolution.time.LivingTimeServer;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentSuppression;
import com.mojang.logging.LogUtils;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Optional ward experience observes committed native absorption, never creates damage or loot. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class AegisEvolutionEvents {
    private record Witness(UniqueAegisLedger ledger,UniqueAegisLedger.Claim claim,ServerLevel level,
                           MobEffectInstance effect,long started,int duration) {}
    private static final Map<LivingEntity,Witness> WARDS=new WeakHashMap<>();
    private AegisEvolutionEvents(){}

    /** Only the original successful paid activation/rotated bearer transaction calls this seam. */
    static void arm(LivingEntity actor,UniqueAegisLedger ledger,UniqueAegisLedger.Claim claim,int duration){
        try{
            WARDS.remove(actor);
            if(!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||!ledger.evolutionEnabled()||ledger.current().filter(claim::equals).isEmpty()
                ||actor.getAbsorptionAmount()<=0)return;
            var effect=actor.getEffect(MobEffects.ABSORPTION);
            if(effect==null||effect.getAmplifier()!=UniqueAegisService.AMPLIFIER||effect.getDuration()!=duration)return;
            WARDS.put(actor,new Witness(ledger,claim,level,effect,level.getGameTime(),duration));
        }catch(RuntimeException invalid){
            LogUtils.getLogger().warn("Optional Aegis growth witness withheld",invalid);
        }
    }

    @SubscribeEvent public static void afterDamage(LivingDamageEvent.Post event){
        var actor=event.getEntity();
        if(!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        var w= WARDS.get(actor);
        if(w==null)return;
        try{
            var server=level.getServer();
            long now=level.getGameTime();
            if(w.level()!=level||now<w.started()||now-w.started()>w.duration()
                ||!actor.isAlive()||actor.isRemoved()||actor.getEffect(MobEffects.ABSORPTION)!=w.effect()
                ||w.effect().getAmplifier()!=UniqueAegisService.AMPLIFIER
                ||UniqueAegisLedger.get(server)!=w.ledger()||!w.ledger().evolutionEnabled()
                ||w.ledger().current().filter(w.claim()::equals).isEmpty()){
                WARDS.remove(actor);return;
            }
            if(TournamentService.protectedEntity(actor)||TournamentSuppression.limited(actor)
                ||PowerOperations.suppressed(actor)||PowerOperations.phasing(actor)
                ||actor instanceof ServerPlayer p&&!UniqueAegisService.survival(p))return;
            // First pilot admits only a hostile mob's original attack or its own projectile.
            // No self-inflicted, friendly, player, environmental, or summoned-source credit.
            if(!(event.getSource().getEntity() instanceof Mob mob)||!(mob instanceof Enemy)
                ||mob==actor||!mob.isAlive()||mob.isRemoved()||mob.level()!=level
                ||mob.getTarget()!=actor||mob.isAlliedTo(actor)||actor.isAlliedTo(mob)
                ||mob.getPersistentData().contains("huntersgates_summoner"))return;
            var direct=event.getSource().getDirectEntity();
            if(direct!=mob&&(!(direct instanceof Projectile projectile)||projectile.getOwner()!=mob))return;
            float absorbed=event.getReduction(DamageContainer.Reduction.ABSORPTION);
            if(w.ledger().observeGuard(w.claim(),absorbed)){
                WARDS.remove(actor);
                if(actor instanceof ServerPlayer p){
                    var growth=w.ledger().evolution();
                    p.displayClientMessage(Component.literal("Eternal Aegis: "+growth.stage()+" | successful wards "+growth.guardedActivations()
                        +" | next ward "+growth.durationTicks(true)/20+"s"),false);
                }
            }
        }catch(RuntimeException invalid){
            WARDS.remove(actor);
            LogUtils.getLogger().warn("Optional Aegis growth observation withheld",invalid);
        }
    }

    private static void clear(MinecraftServer server){WARDS.keySet().removeIf(actor->actor.getServer()==server);}
    @SubscribeEvent public static void departed(EntityLeaveLevelEvent event){
        if(event.getLevel() instanceof ServerLevel&&event.getEntity() instanceof LivingEntity actor)WARDS.remove(actor);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){clear(event.getServer());}

    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        var root=Commands.literal("hunteraegisevolution").requires(LivingTimeServer::canEdit)
            .executes(ctx->status(ctx.getSource()));
        root.then(Commands.literal("status").executes(ctx->status(ctx.getSource())));
        root.then(Commands.literal("enable").executes(ctx->configure(ctx.getSource(),true)));
        root.then(Commands.literal("disable").executes(ctx->configure(ctx.getSource(),false)));
        event.getDispatcher().register(root);
    }
    private static int configure(CommandSourceStack source,boolean enabled){
        try{
            var ledger=UniqueAegisLedger.get(source.getServer());
            if(ledger.evolutionEnabled()!=enabled){
                ledger.configureEvolution(enabled);clear(source.getServer());
            }
            return status(source);
        }catch(RuntimeException invalid){source.sendFailure(Component.literal("Artifact records need recovery."));return 0;}
    }
    private static int status(CommandSourceStack source){
        var ledger=UniqueAegisLedger.get(source.getServer());
        if(!ledger.healthy()){source.sendFailure(Component.literal("Artifact records need recovery."));return 0;}
        var growth=ledger.evolution();boolean enabled=ledger.evolutionEnabled();
        source.sendSuccess(()->Component.literal("Aegis evolution "+(enabled?"enabled":"disabled")
            +" | "+growth.stage()+" | successful wards "+growth.guardedActivations()
            +" | ward duration "+growth.durationTicks(enabled)/20+"s. Original ownership and cooldown unchanged."),false);
        return 1;
    }
}
