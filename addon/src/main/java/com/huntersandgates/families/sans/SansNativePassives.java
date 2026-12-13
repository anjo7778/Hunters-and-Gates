package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.extensions.NativePercentRules;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.network.SololevelingModVariables;

/** Named native attribute/regen modifiers; no secondary resource pools or periodic healing loop. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class SansNativePassives {
    private static final ResourceLocation STAGE=ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"sans_job_stage");
    private static final ResourceLocation REGEN=ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"sans_native_regeneration");
    private static final Map<ServerPlayer,Recovery> RECOVERY=new WeakHashMap<>();
    private static final Map<ServerPlayer,Rescue> RESCUES=new WeakHashMap<>();
    private static final Map<ServerPlayer,Double> MANA_STAGE=new WeakHashMap<>();
    private record Recovery(boolean below,long until) {}
    private record Rescue(DamageSource source,long tick,UUID session,boolean immortal,int quote) {}
    private SansNativePassives() {}

    /** Remove this legacy owner's named transient modifiers and pending rescue.
     * Native MP, cooldowns, health and saved job certificates are not restored,
     * filled or re-authored here. Its ordinary tick recalculates native maxima. */
    public static void retireForRangedMigration(ServerPlayer p){
        if(p==null||!p.serverLevel().getServer().isSameThread()
                ||PowerCombat.familyAdmissionOpen(p,com.huntersandgates.power.PowerFamily.SANS))
            throw new IllegalStateException("Legacy passive cleanup requires held Sans retirement");
        RECOVERY.remove(p);RESCUES.remove(p);MANA_STAGE.put(p,Double.NaN);
        modifier(p.getAttribute(Attributes.MAX_HEALTH),STAGE,0);
        if(ModList.get().isLoaded("epicfight"))EpicAttributes.retire(p);
    }
    public static double maximumMana(Entity actor,double original) {
        if(!Double.isFinite(original)||original<=0)return original;
        double bonus;
        if(actor instanceof ServerPlayer p)bonus=SansPassiveRules.stage(p).mana();
        else if(actor instanceof Player p&&p.level().isClientSide){
            // Read the native replicated stage modifier; qualification remains
            // server-owned and the locally recomputed Mana cache is not authority.
            var attribute=p.getAttribute(Attributes.MAX_HEALTH);
            var stage=attribute==null?null:attribute.getModifier(STAGE);
            if(stage==null||stage.operation()!=AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)return original;
            bonus=SansManaProjection.bonus(stage.amount());
            if(bonus==0)return original;
        }else return original;
        double result=original*(1+bonus);
        return com.huntersandgates.tournament.TournamentSuppression.limitManaMaximum(actor,Double.isFinite(result)?result:original);
    }
    public static double manaRegenBonus(ServerPlayer p) {
        return Math.min(.5, SansPassiveRules.stage(p).regeneration()
                +(SansPassiveRules.qualified(p,15,PowerMastery.BEGINNER)?.10:0));
    }
    public static float healthRegen(LivingEntity actor,float nativeAmount) {
        if(!(actor instanceof ServerPlayer p)||!SansPassiveRules.awakened(p)||nativeAmount<=0)return nativeAmount;
        var recovery=RECOVERY.get(p);
        double adaptive=recovery!=null&&p.serverLevel().getGameTime()<recovery.until()? .20:0;
        return (float)(nativeAmount*(1+Math.min(.5,.10+SansPassiveRules.stage(p).regeneration()+adaptive)));
    }
    /** Called only around the original native regeneration procedure's actual gain. */
    public static void afterManaRegen(Entity actor,double before) {
        if(!(actor instanceof ServerPlayer p)||!Double.isFinite(before))return;
        var state=p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null);
        if(state==null||state.isEmpty())return;
        double after=state.get().MP,bonus=manaRegenBonus(p);
        if(bonus<=0||!Double.isFinite(after)||after<=before)return;
        double next=Math.min(HunterMana.maximum(p),after+(after-before)*bonus);
        if(Double.isFinite(next)&&next>after){state.get().MP=next;state.get().syncPlayerVariables(p);}
    }
    public static int incomingControl(LivingEntity target,String mode,int ticks) {
        if(target instanceof ServerPlayer player&&com.huntersandgates.families.sans.ranged.RangedJobTrial.adopted(player)){
            if(!com.huntersandgates.platform.extensions.NewControlAdmission.hard(mode)
                    ||!com.huntersandgates.families.sans.ranged.RangedManifestationEligibility.qualified(player))return ticks;
            return com.huntersandgates.families.sans.ranged.RangedManifestationRules.resistedControl(ticks,
                    com.huntersandgates.families.sans.ranged.RangedManifestationController.observedIntensity(player).orElse(null));
        }
        return target instanceof ServerPlayer p&&com.huntersandgates.platform.extensions.NewControlAdmission.hard(mode)
                &&SansPassiveRules.qualified(p,40,PowerMastery.INTERMEDIATE)?Math.max(1,(int)Math.floor(ticks*.85)):ticks;
    }
    public static float magicDamage(LivingEntity actor,float damage,PowerEngine.StepLease lease) {
        if(!(actor instanceof ServerPlayer p)||lease==null||!lease.valid(actor)||!SansPassiveRules.awakened(p))return damage;
        var ability=PowerCatalog.get().abilities().get(lease.abilityId());
        if(ability==null||!ability.family().equals("sans"))return damage;
        double bonus=SansPassiveRules.stage(p).magic()+(SansCombatStates.overdrive(p)?.20:0)+(SansCombatStates.authority(p)?.25:0);
        if(lease.abilityId().equals("sans_karmic_retribution")&&SansPassiveRules.qualified(p,80,PowerMastery.MASTER)
                &&NativeCastCommits.paidPlayerLease(p,lease))bonus+=.10;
        return (float)Math.min(Float.MAX_VALUE,damage*(1+bonus));
    }
    private static void modifier(AttributeInstance attribute,ResourceLocation id,double value) {
        if(attribute==null)return;var existing=attribute.getModifier(id);
        if(existing!=null&&existing.amount()==value)return;
        if(existing!=null)attribute.removeModifier(id);
        if(value!=0)attribute.addTransientModifier(new AttributeModifier(id,value,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if(!(event.getEntity() instanceof ServerPlayer p))return;
        long now=p.serverLevel().getGameTime();
        boolean below=p.getHealth()>0&&p.getHealth()<p.getMaxHealth()*.35;
        var old=RECOVERY.get(p);long until=old==null?0:old.until();
        if(below&&(old==null||!old.below())&&SansPassiveRules.qualified(p,58,PowerMastery.ADVANCED)
                &&!AbilityCooldowns.isOnCooldown(p,HuntersGates.ID,"sans_adaptive_recovery")) {
            until=now+120;AbilityCooldowns.set(p,HuntersGates.ID,"sans_adaptive_recovery",400);
        }
        if(SansPassiveRules.awakened(p))RECOVERY.put(p,new Recovery(below,until));else RECOVERY.remove(p);
        var rescue=RESCUES.get(p);if(rescue!=null&&rescue.tick()<now)RESCUES.remove(p);
        if(p.tickCount%20!=0)return;
        var stage=SansPassiveRules.stage(p);
        modifier(p.getAttribute(Attributes.MAX_HEALTH),STAGE,stage.health());
        if(p.getHealth()>p.getMaxHealth())p.setHealth(p.getMaxHealth());
        if(ModList.get().isLoaded("epicfight"))EpicAttributes.update(p,stage);
        var state=p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null);
        if(state!=null&&state.isPresent()&&Double.compare(MANA_STAGE.getOrDefault(p,0.0),stage.mana())!=0) {
            double maximum=HunterMana.maximum(p);
            if(Double.isFinite(maximum)&&maximum>0&&(state.get().Mana!=maximum||state.get().MP>maximum)) {
                state.get().Mana=maximum;state.get().MP=Math.min(state.get().MP,maximum);state.get().syncPlayerVariables(p);
            }
            if(stage.mana()==0)MANA_STAGE.remove(p);else MANA_STAGE.put(p,stage.mana());
        }
        com.huntersandgates.tournament.TournamentSuppression.maintain(p);
    }
    private static final class EpicAttributes {
        static void retire(ServerPlayer p){
            modifier(p.getAttribute(yesman.epicfight.registry.entries.EpicFightAttributes.MAX_STAMINA),STAGE,0);
            modifier(p.getAttribute(yesman.epicfight.registry.entries.EpicFightAttributes.STAMINA_REGEN),REGEN,0);
        }
        static void update(ServerPlayer p, SansPassiveRules.StageBonus stage) {
            modifier(p.getAttribute(yesman.epicfight.registry.entries.EpicFightAttributes.MAX_STAMINA),STAGE,stage.stamina());
            double regen=Math.min(.5,stage.regeneration()+(SansPassiveRules.qualified(p,32,PowerMastery.INTERMEDIATE)?.10:0));
            modifier(p.getAttribute(yesman.epicfight.registry.entries.EpicFightAttributes.STAMINA_REGEN),REGEN,regen);
            var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getServerPlayerPatch(p);
            if(patch!=null&&patch.getStamina()>patch.getMaxStamina())patch.setStamina(patch.getMaxStamina());
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void candidate(LivingIncomingDamageEvent event) {
        if(!(event.getEntity() instanceof ServerPlayer p)||event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                ||!SansReactionPreferences.enabled(p,"survival")||!SansPassiveRules.qualified(p,90,PowerMastery.MASTER)
                ||AbilityCooldowns.isOnCooldown(p,HuntersGates.ID,"sans_last_breath")||HunterMana.isFree(p))return;
        int quote=NativePercentRules.quote(HunterMana.maximum(p),10);
        if(quote>0)RESCUES.put(p,new Rescue(event.getSource(),p.serverLevel().getGameTime(),PowerCombat.castSession(p),SansQualification.newTranscendent(p),quote));
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void rescue(LivingDeathEvent event) {
        if(!(event.getEntity() instanceof ServerPlayer p))return;
        var candidate=RESCUES.remove(p);
        if(candidate==null||!SansPassiveRules.qualifiedAtDeath(p,90,PowerMastery.MASTER)
                ||candidate.source()!=event.getSource()||candidate.tick()!=p.serverLevel().getGameTime()
                ||!PowerCombat.isCurrentSession(p,candidate.session())||!SansReactionPreferences.enabled(p,"survival")
                ||p.isRemoved()||com.huntersandgates.tournament.TournamentSuppression.limited(p)
                ||event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                ||AbilityCooldowns.isOnCooldown(p,HuntersGates.ID,"sans_last_breath"))return;
        int quote=candidate.quote();
        if(quote<1||HunterMana.isFree(p)||!HunterMana.canAfford(p,quote)||!HunterMana.spend(p,quote))return;
        AbilityCooldowns.set(p,HuntersGates.ID,"sans_last_breath",4800);
        p.setHealth(Math.max(1,p.getMaxHealth()*(candidate.immortal()?.25f:.15f)));event.setCanceled(true);
        if(candidate.immortal()) {p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);PowerOperations.cleanseMovement(p);}
    }
}
