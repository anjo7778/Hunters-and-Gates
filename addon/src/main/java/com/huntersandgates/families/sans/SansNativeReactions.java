package com.huntersandgates.families.sans;

import com.huntersandgates.platform.extensions.NativePercentRules;
import com.huntersandgates.policy.PowerMastery;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import yesman.epicfight.api.event.EpicFightEventHooks;
import yesman.epicfight.api.event.EventContext;
import yesman.epicfight.api.event.types.entity.DealDamageEvent;
import yesman.epicfight.api.event.types.entity.TakeDamageEvent;
import yesman.epicfight.api.event.types.player.SkillConsumeEvent;
import yesman.epicfight.api.utils.AttackResult;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.SkillCategories;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/** Reactions to resolved native combat. No reaction invents an attack or grants
 * a native guard skill; native source, custody and current generation are rechecked. */
public final class SansNativeReactions {
    private static final String COUNTER="sans_skeletal_counter";
    private record Guard(long tick,OsteoforgeManifestation.Request source) {}
    private record Counter(OsteoforgeManifestation.Request source,long expires) {}
    private static final Map<TakeDamageEvent.Income,Guard> GUARDS=new WeakHashMap<>();
    private static final Map<ServerPlayer,Counter> COUNTERS=new WeakHashMap<>();
    private static final Set<UUID> PAYING=new java.util.HashSet<>();
    private static boolean registered;
    private SansNativeReactions() {}

    static void register(IEventBus bus) {
        if(registered)return;bus.addListener(SansNativeReactions::setup);
        NeoForge.EVENT_BUS.register(SansNativeReactions.class);registered=true;
    }
    private static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(()->{
            EpicFightEventHooks.Entity.TAKE_DAMAGE_INCOME.registerContextAwareEvent(SansNativeReactions::beforeGuard,
                    "huntersgates:sans_reaction_before",Integer.MAX_VALUE);
            EpicFightEventHooks.Entity.TAKE_DAMAGE_INCOME.registerContextAwareEvent(SansNativeReactions::afterGuard,
                    "huntersgates:sans_reaction_after",Integer.MIN_VALUE);
            EpicFightEventHooks.Entity.DELIVER_DAMAGE_PRE.registerEvent(SansNativeReactions::counterHit,
                    "huntersgates:sans_counter",-1000);
            EpicFightEventHooks.Player.CONSUME_SKILL.registerEvent(SansNativeReactions::stamina,
                    "huntersgates:sans_native_stamina",Integer.MIN_VALUE);
        });
    }
    private static boolean current(ServerPlayer p,OsteoforgeManifestation.Request r) {
        return r!=null&&r.owner().equals(p.getUUID())&&OsteoforgeManifestation.current(p)
                .filter(c->c.manifested()&&c.getUUID().equals(r.source())&&c.generation()==r.generation()
                        &&c.form().orElse(null)==r.form()).isPresent();
    }
    private static void beforeGuard(TakeDamageEvent.Income event,EventContext context) {
        if(event.isCanceled()||!(event.getEntityPatch() instanceof ServerPlayerPatch patch)
                ||!Float.isFinite(event.getDamage())||event.getDamage()<=0||GUARDS.size()>=128)return;
        var p=patch.getOriginal();
        if(!SansPassiveRules.awakened(p))return;
        var source=OsteoforgeManifestation.request(p.getMainHandItem()).filter(r->current(p,r)).orElse(null);
        GUARDS.put(event,new Guard(p.level().getGameTime(),source));
    }
    private static void afterGuard(TakeDamageEvent.Income event,EventContext context) {
        var observed=GUARDS.remove(event);
        if(observed==null||!event.isCanceled()||event.getResult()!=AttackResult.ResultType.BLOCKED
                ||!(event.getEntityPatch() instanceof ServerPlayerPatch patch)
                ||!(event.getDamageSource().getEntity() instanceof LivingEntity attacker))return;
        var p=patch.getOriginal();
        if(p.level().getGameTime()!=observed.tick()||!com.huntersandgates.integration.NativeHunterAccess.isValidTarget(p,attacker))return;
        SansSpatialReversal.defended(p,attacker);
        if(event.isParried()&&current(p,observed.source())&&SansPassiveRules.qualified(p,18,PowerMastery.BEGINNER)
                &&SansReactionPreferences.enabled(p,"counter")&&!AbilityCooldowns.isOnCooldown(p,"huntersgates",COUNTER)
                &&payAutomatic(p,2)){
            COUNTERS.put(p,new Counter(observed.source(),observed.tick()+40));
            AbilityCooldowns.set(p,"huntersgates",COUNTER,160);
        }
    }
    static boolean payAutomatic(ServerPlayer p,double percent) {
        int reserve=SansAutomaticControls.reserve(p);
        return pay(p,percent,reserve);
    }
    static boolean payManual(ServerPlayer p,double percent) {return pay(p,percent,0);}
    private static boolean pay(ServerPlayer p,double percent,int reserve) {
        if(!SansPassiveRules.awakened(p)||HunterMana.isFree(p)||!PAYING.add(p.getUUID()))return false;
        try{
            double maximum=HunterMana.maximum(p);int cost=NativePercentRules.quote(maximum,percent);
            return cost>0&&NativePercentRules.affordable(HunterMana.current(p),maximum,cost,reserve)
                    &&com.huntersandgates.power.NativeManaPayments.spend(p,cost);
        }finally{PAYING.remove(p.getUUID());}
    }
    private static void counterHit(DealDamageEvent.Pre event) {
        if(!(event.getEntityPatch() instanceof ServerPlayerPatch patch))return;
        var p=patch.getOriginal();var counter=COUNTERS.get(p);if(counter==null)return;
        if(p.level().getGameTime()>=counter.expires()||!current(p,counter.source())
                ||!SansPassiveRules.qualified(p,18,PowerMastery.BEGINNER)||!SansReactionPreferences.enabled(p,"counter")){
            COUNTERS.remove(p);return;
        }
        var source=event.getDamageSource();float amount=event.getModifiedDamage();
        if(source==null||source.getAnimation()==null||source.getDirectEntity()!=p||source.getEntity()!=p
                ||source.getUsedItem()==null||!ItemStack.matches(source.getUsedItem(),p.getMainHandItem())
                ||!com.huntersandgates.integration.NativeHunterAccess.isValidTarget(p,event.getTarget())
                ||!Float.isFinite(amount)||amount<=0||amount>Float.MAX_VALUE/1.25f)return;
        // This is the already-committed original melee hit, before native health
        // resolution. One token is consumed even if a later protection rejects it.
        COUNTERS.remove(p);event.setModifiedDamage(amount*1.25f);
    }
    private static void stamina(SkillConsumeEvent event) {
        if(event.isCanceled()||event.getResourceType()!=Skill.Resource.STAMINA
                ||!(event.getEntityPatch() instanceof ServerPlayerPatch patch)||event.getSkill()==null
                ||!Float.isFinite(event.getAmount())||event.getAmount()<=0)return;
        var category=event.getSkill().getCategory();
        boolean guard=category==SkillCategories.GUARD;
        if(!guard&&category!=SkillCategories.BASIC_ATTACK&&category!=SkillCategories.WEAPON_INNATE)return;
        var p=patch.getOriginal();if(!SansPassiveRules.awakened(p))return;
        float reduction=SansCombatStates.battleTrance(p)?.15f:0;
        if(guard&&SansPassiveRules.qualified(p,20,PowerMastery.BEGINNER))reduction+=.10f;
        if(reduction>0)event.setAmount(event.getAmount()*(1-Math.min(.25f,reduction)));
    }
    public static void clear(ServerPlayer p){COUNTERS.remove(p);SansNativeEvade.clear(p);SansSpatialReversal.clear(p);}
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(event.getEntity() instanceof ServerPlayer p){var v=COUNTERS.get(p);
            if(v!=null&&(p.level().getGameTime()>=v.expires()||!p.isAlive()||!current(p,v.source())))COUNTERS.remove(p);}
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){if(event.getEntity() instanceof ServerPlayer p)clear(p);}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event){if(event.getEntity() instanceof ServerPlayer p)clear(p);}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){GUARDS.clear();COUNTERS.clear();PAYING.clear();}
}
