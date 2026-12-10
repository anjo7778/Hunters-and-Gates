package com.huntersandgates.endgame;

import com.huntersandgates.HuntersGates;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** A temporary physical practice lease, not a dungeon, summon or progression owner.
 * Native melee, armor, durability and damage hooks remain authoritative. The
 * last potentially lethal hit is stopped before a death/kill can be produced. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class SanctuaryCombatPractice {
    public static final int MAX_TICKS=600;
    public static final int MAX_SESSIONS=32;
    public static final String TARGET_TAG="huntersgates:sanctuary_combat_target";
    public enum Mode { TARGET, SPAR }
    public record Report(Mode mode,int hits,double damage,double received,long ticks,String reason){}
    private static final class Session {
        final ServerPlayer owner;
        final ServerLevel level;
        final SanctuaryLedger.Plot plot;
        final Mob target;
        final Mode mode;
        final long started;
        int hits;
        double damage,received;
        Session(ServerPlayer owner,SanctuaryLedger.Plot plot,Mob target,Mode mode){
            this.owner=owner;this.level=owner.serverLevel();this.plot=plot;this.target=target;this.mode=mode;
            this.started=level.getGameTime();
        }
    }
    private static final Map<ServerPlayer,Session> ACTIVE=new IdentityHashMap<>();
    private static final Map<Entity,Session> TARGETS=new IdentityHashMap<>();
    /** Exact owned bodies whose native section-tracking callback has not returned yet. */
    private static final Map<Mob,Session> RETIRING=new IdentityHashMap<>();
    private static final Map<ServerPlayer,Report> REPORTS=new IdentityHashMap<>();
    private static final ThreadLocal<Entity> ADMITTING=new ThreadLocal<>();
    private SanctuaryCombatPractice(){}

    public static boolean active(ServerPlayer player){return ACTIVE.containsKey(player);}
    public static boolean admitting(Entity entity){return entity!=null&&entity==ADMITTING.get();}
    /** Exact transient ownership, including join admission and deferred retirement.
     * This does not grant melee permission; valid(session) remains authoritative. */
    public static boolean ownsPracticeBody(Entity entity){
        if(entity==null||!(entity.level() instanceof ServerLevel level)||level.getServer()==null||!level.getServer().isSameThread())return false;
        return admitting(entity)||TARGETS.containsKey(entity)||RETIRING.containsKey(entity);
    }
    private static boolean marked(Entity entity){return entity!=null&&entity.getPersistentData().getBoolean(TARGET_TAG);}
    private static Session session(Entity entity){
        return entity instanceof ServerPlayer player?ACTIVE.get(player):TARGETS.get(entity);
    }
    private static AABB bounds(SanctuaryLedger.Plot plot){
        return new AABB(plot.x()+3,64,plot.z()-3,plot.x()+10,69,plot.z());
    }
    private static boolean contains(AABB outer,AABB body){
        return body.minX>=outer.minX&&body.maxX<=outer.maxX&&body.minY>=outer.minY
            &&body.maxY<=outer.maxY&&body.minZ>=outer.minZ&&body.maxZ<=outer.maxZ;
    }
    /** The fixed physical floor and clear body volume are checked using loaded
     * chunks only. Neither a command nor a background lease adds chunk tickets. */
    private static boolean trainingFloor(ServerLevel level,SanctuaryLedger.Plot plot){
        for(int x=3;x<=9;x++)for(int z=-3;z<=-1;z++){
            var floor=new BlockPos(plot.x()+x,63,plot.z()+z);
            if(level.getChunkSource().getChunkNow(floor.getX()>>4,floor.getZ()>>4)==null
                    ||!level.getBlockState(floor).is(Blocks.POLISHED_DEEPSLATE))return false;
            for(int y=64;y<69;y++){
                var pos=new BlockPos(floor.getX(),y,floor.getZ());
                if(!level.getBlockState(pos).getCollisionShape(level,pos).isEmpty()
                        ||!level.getFluidState(pos).isEmpty())return false;
            }
        }
        return true;
    }
    private static boolean ownerReady(ServerPlayer player,SanctuaryLedger.Plot plot){
        return player.getServer()!=null&&player.getServer().isSameThread()
            &&player.getServer().getPlayerList().getPlayer(player.getUUID())==player
            &&player.isAlive()&&!player.isRemoved()&&!player.isPassenger()&&!player.isVehicle()
            &&!player.getAbilities().flying&&player.getHealth()>4
            &&contains(bounds(plot),player.getBoundingBox())
            &&PrivateSanctuary.facilitiesPlot(player).filter(plot::equals).isPresent()
            &&trainingFloor(player.serverLevel(),plot);
    }
    private static boolean valid(Session session){
        long now=session.level.getGameTime(),elapsed=now-session.started;
        return ACTIVE.get(session.owner)==session&&TARGETS.get(session.target)==session
            &&session.owner.level()==session.level&&session.target.level()==session.level
            &&now>=session.started&&elapsed>=0&&elapsed<MAX_TICKS&&ownerReady(session.owner,session.plot)
            &&session.target.isAlive()&&!session.target.isRemoved()&&marked(session.target)
            &&session.level.getEntity(session.target.getUUID())==session.target
            &&contains(bounds(session.plot),session.target.getBoundingBox());
    }
    public static boolean start(ServerPlayer player,Mode mode){
        if(player==null||mode==null||ACTIVE.size()+RETIRING.size()>=MAX_SESSIONS||active(player)
                ||SanctuaryFacilities.movementActive(player)||ADMITTING.get()!=null)return false;
        var plot=PrivateSanctuary.facilitiesPlot(player).orElse(null);
        if(plot==null||!ownerReady(player,plot)||player.serverLevel().getGameTime()<0
                ||!player.onGround()||player.isOnFire()||player.isInWater()
                ||player.getActiveEffects().stream().anyMatch(effect->!effect.getEffect().value().isBeneficial()))return false;
        var body=EntityType.HUSK.create(player.serverLevel());if(body==null)return false;
        body.setBaby(false);body.setNoAi(mode==Mode.TARGET);body.setCanPickUpLoot(false);body.setPersistenceRequired();
        body.setCanBreakDoors(false);
        body.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE).setBaseValue(0);
        // Keep native melee/navigation goals but remove autonomous target selection.
        // The exact owner below is the only permitted sparring opponent.
        body.targetSelector.removeAllGoals(goal->true);
        body.goalSelector.removeAllGoals(goal->!(goal instanceof net.minecraft.world.entity.ai.goal.ZombieAttackGoal)
            &&!(goal instanceof net.minecraft.world.entity.ai.goal.LookAtPlayerGoal)
            &&!(goal instanceof net.minecraft.world.entity.ai.goal.RandomLookAroundGoal));
        body.getPersistentData().putBoolean(TARGET_TAG,true);
        body.setCustomName(Component.literal(mode==Mode.SPAR?"Sanctuary sparring partner":"Sanctuary practice target"));
        body.setCustomNameVisible(true);
        if(mode==Mode.TARGET){body.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);body.setHealth(100);}
        body.moveTo(plot.x()+8.5,64,plot.z()-1.5,90,0);
        if(body.getBoundingBox().intersects(player.getBoundingBox())
                ||!player.serverLevel().noCollision(body,body.getBoundingBox())){body.discard();return false;}
        var session=new Session(player,plot,body,mode);
        ACTIVE.put(player,session);TARGETS.put(body,session);
        ADMITTING.set(body);
        try{
            if(!session.level.addFreshEntity(body)){finish(session,"Target admission denied",false);return false;}
        }finally{ADMITTING.remove();}
        if(mode==Mode.SPAR)body.setTarget(player);
        REPORTS.remove(player);
        player.sendSystemMessage(Component.literal("[System] "+(mode==Mode.SPAR?"Native melee sparring":"Melee target practice")
            +" started for up to 30 seconds. Stay on the dark training floor; use sanctuary facilities combat stop to end."
            +" Gear use remains spent; practice has no loot or progression rewards."));
        return true;
    }
    /** Only direct native melee between the exact leased objects is admitted.
     * Projectiles, spells, summons, environmental damage and other players do
     * not inherit combat permission from a tag, owner UUID or nearby position. */
    public static boolean allowsMelee(LivingEntity target,DamageSource source){
        var session=session(target);
        return session!=null&&valid(session)&&pair(session,target,source);
    }
    private static boolean pair(Session session,LivingEntity target,DamageSource source){
        if(source.getEntity()!=source.getDirectEntity())return false;
        var attacker=source.getEntity();
        if(attacker==null||attacker.level()!=target.level()||attacker.distanceToSqr(target)>36)return false;
        if(target==session.target)return attacker==session.owner&&source.is(DamageTypes.PLAYER_ATTACK);
        return target==session.owner&&session.mode==Mode.SPAR&&attacker==session.target&&source.is(DamageTypes.MOB_ATTACK);
    }
    private static void finish(Session session,String reason,boolean report){
        finish(session,reason,report,false);
    }
    private static void finish(Session session,String reason,boolean report,boolean deferBody){
        if(!ACTIVE.remove(session.owner,session))return;
        TARGETS.remove(session.target,session);
        session.target.setNoAi(true);session.target.setTarget(null);
        if(deferBody)RETIRING.put(session.target,session);else session.target.discard();
        long ticks=Math.max(0,Math.min(MAX_TICKS,session.level.getGameTime()-session.started));
        var result=new Report(session.mode,session.hits,session.damage,session.received,ticks,reason);
        if(REPORTS.size()<MAX_SESSIONS||REPORTS.containsKey(session.owner))REPORTS.put(session.owner,result);
        if(report&&!session.owner.isRemoved())show(session.owner,result);
    }
    private static void retireBodies(java.util.function.Predicate<ServerLevel> level){
        for(var session:new ArrayList<>(RETIRING.values()))
            if(level.test(session.level)&&RETIRING.remove(session.target,session))session.target.discard();
    }
    public static boolean stop(ServerPlayer player){
        var session=ACTIVE.get(player);if(session==null)return false;
        finish(session,"Stopped",true);return true;
    }
    static void close(ServerPlayer player){
        var session=ACTIVE.get(player);if(session!=null)finish(session,"Interrupted",false);
        REPORTS.remove(player);
    }
    public static Optional<Report> report(ServerPlayer player){
        return PrivateSanctuary.facilitiesPlot(player).isPresent()?Optional.ofNullable(REPORTS.get(player)):Optional.empty();
    }
    private static void show(ServerPlayer player,Report result){
        player.sendSystemMessage(Component.literal(String.format(java.util.Locale.ROOT,
            "[System] %s: %d recorded hits, %.2f health damage dealt, %.2f received, %d world ticks. No combat rewards issued.",
            result.reason(),result.hits(),result.damage(),result.received(),result.ticks())));
    }
    static LiteralArgumentBuilder<CommandSourceStack> commands(){
        return Commands.literal("combat").executes(c->{
            var player=c.getSource().getPlayerOrException();
            if(PrivateSanctuary.facilitiesPlot(player).isEmpty())return 0;
            player.sendSystemMessage(Component.literal("[System] Stand on the east dark training floor, then use sanctuary facilities combat target | spar | stop | report. Native melee only; 30-second safety limit."));return 1;
        }).then(Commands.literal("target").executes(c->startCommand(c.getSource().getPlayerOrException(),Mode.TARGET)))
          .then(Commands.literal("spar").executes(c->startCommand(c.getSource().getPlayerOrException(),Mode.SPAR)))
          .then(Commands.literal("stop").executes(c->stop(c.getSource().getPlayerOrException())?1:0))
          .then(Commands.literal("report").executes(c->{
              var player=c.getSource().getPlayerOrException();var result=report(player);
              result.ifPresent(r->show(player,r));return result.isPresent()?1:0;
          }));
    }
    private static int startCommand(ServerPlayer player,Mode mode){
        if(start(player,mode))return 1;
        player.sendSystemMessage(Component.literal("[System] Practice unavailable. Stand safely on your clear training floor with more than four health and no other practice in progress."));return 0;
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void incoming(LivingIncomingDamageEvent event){
        var session=session(event.getEntity());
        if(session==null){
            if(marked(event.getEntity())||marked(event.getSource().getEntity())||marked(event.getSource().getDirectEntity()))
                event.setCanceled(true);
            return;
        }
        // Zombie melee can ignite a victim after hurt() returns without a status
        // event. Prevent a player's Fire Aspect from turning this temporary
        // partner into a persistent source of burns on the owner.
        if(event.getSource().getEntity()==session.target)session.target.clearFire();
        if(!Float.isFinite(event.getAmount())||event.getAmount()<=0||!allowsMelee(event.getEntity(),event.getSource())){
            event.setCanceled(true);
            if(!valid(session))finish(session,"Practice boundary lost",true);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void finalDamage(LivingDamageEvent.Pre event){
        var session=session(event.getEntity());
        if(session==null){if(marked(event.getEntity()))event.setNewDamage(0);return;}
        if(!allowsMelee(event.getEntity(),event.getSource())||!Float.isFinite(event.getNewDamage())){event.setNewDamage(0);return;}
        float remaining=event.getEntity().getHealth()-(event.getEntity()==session.owner?1:0);
        if(event.getNewDamage()>0&&event.getNewDamage()>=remaining){
            event.setNewDamage(0);
            finish(session,event.getEntity()==session.owner?"Safety stop before a lethal hit":"Opponent defeated",true);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void damage(LivingDamageEvent.Post event){
        var session=session(event.getEntity());float damage=event.getNewDamage();
        // Read the immutable post-mitigation result even when this very hit took
        // the owner below the safety threshold; the next statement closes it.
        if(session==null||!pair(session,event.getEntity(),event.getSource())||!Float.isFinite(damage)||damage<=0)return;
        if(event.getEntity()==session.target){session.hits=Math.min(10_000,session.hits+1);session.damage=Math.min(1_000_000,session.damage+damage);}
        else session.received=Math.min(1_000_000,session.received+damage);
        if(session.owner.getHealth()<=4)finish(session,"Safety stop at low health",true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void death(LivingDeathEvent event){
        var session=session(event.getEntity());
        if(!marked(event.getEntity())&&session==null)return;
        event.setCanceled(true);
        if(event.getEntity() instanceof ServerPlayer player&&player.getHealth()<=0)player.setHealth(1);
        if(session!=null)finish(session,"Interrupted before death",true);else event.getEntity().discard();
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void drops(LivingDropsEvent event){
        if(marked(event.getEntity())){event.getDrops().clear();event.setCanceled(true);}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void experience(LivingExperienceDropEvent event){
        if(marked(event.getEntity())){event.setDroppedExperience(0);event.setCanceled(true);}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void effect(MobEffectEvent.Applicable event){
        if(marked(event.getEntity())||marked(event.getEffectSource()))event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void target(LivingChangeTargetEvent event){
        if(!marked(event.getEntity()))return;
        var session=TARGETS.get(event.getEntity());
        event.setNewAboutToBeSetTarget(session!=null&&session.mode==Mode.SPAR&&valid(session)?session.owner:null);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void grief(EntityMobGriefingEvent event){
        if(marked(event.getEntity()))event.setCanGrief(false);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST,receiveCanceled=true) public static void join(EntityJoinLevelEvent event){
        // Serialized copies and crash leftovers never reconstruct a live lease,
        // even if their UUID and all saved metadata match the original target.
        if(!event.getLevel().isClientSide()&&marked(event.getEntity())&&!admitting(event.getEntity())){
            event.setCanceled(true);event.getEntity().discard();
        }
    }
    private static boolean contain(Entity entity){
        if(!marked(entity)||entity.level().isClientSide)return true;
        if(RETIRING.containsKey(entity))return false;
        var session=TARGETS.get(entity);
        if(session!=null&&valid(session))return true;
        if(session!=null)finish(session,"Practice ended or boundary lost",true);else entity.discard();
        return false;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void beforeTick(EntityTickEvent.Pre event){
        if(!contain(event.getEntity()))event.setCanceled(true);
        else if(marked(event.getEntity()))event.getEntity().clearFire();
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void afterTick(EntityTickEvent.Post event){contain(event.getEntity());}
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        retireBodies(level->level.getServer()==event.getServer());
        for(var session:new ArrayList<>(ACTIVE.values()))if(session.level.getServer()==event.getServer()&&!valid(session))
            finish(session,session.level.getGameTime()-session.started>=MAX_TICKS?"Time limit reached":"Practice interrupted",true);
    }
    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event){
        // onTrackingEnd executes inside native section iteration. Revoke the lease
        // and melee permission now, but remove only its exact body after iteration.
        var session=session(event.getEntity());if(session!=null)finish(session,"Participant left",false,true);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer player)close(player);
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event){
        for(var session:new ArrayList<>(ACTIVE.values()))if(session.level==event.getLevel())finish(session,"World unloaded",false);
        retireBodies(level->level==event.getLevel());
        REPORTS.keySet().removeIf(player->player.level()==event.getLevel());
    }
    @SubscribeEvent public static void stopping(ServerStoppingEvent event){
        for(var session:new ArrayList<>(ACTIVE.values()))if(session.level.getServer()==event.getServer())finish(session,"World stopped",false);
        retireBodies(level->level.getServer()==event.getServer());
        REPORTS.keySet().removeIf(player->player.getServer()==event.getServer());
    }
}
