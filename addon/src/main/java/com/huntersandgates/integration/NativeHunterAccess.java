package com.huntersandgates.integration;

import java.util.List;
import java.util.Optional;
import java.util.function.ToDoubleFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.api.HunterMana;
import net.solocraft.api.HunterProgress;
import net.solocraft.api.HunterStats;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.api.skill.HunterSkills;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.procedures.SkillSlotHelper;
import net.solocraft.util.MageCombatHelper;

/**
 * Reads the pinned SLR 1.3.3 state and grants contributed skills through its API.
 *
 * <p>SLR remains the owner of awakening, class, rank, stats, mana and skill slots.
 * Missing native state yields no powers; this bridge never creates a second
 * mana pool, assigns a native class, or grants System progression.
 */
public final class NativeHunterAccess {
    public static final int SKILL_SLOTS = 16;

    private NativeHunterAccess() {}

    public static boolean isAvailable(Entity entity) {
        return variables(entity).isPresent();
    }

    public static boolean isAwakened(Entity entity) {
        return isAvailable(entity) && HunterClassRegistry.isAwakened(entity);
    }

    public static boolean isSystemPlayer(Entity entity) {
        return variables(entity).map(value -> value.Player).orElse(false);
    }

    /** Missing native state is not proof of being outside a dungeon. */
    public static boolean isInDungeon(Entity entity) {
        return variables(entity).map(value -> value.dungeoning).orElse(true);
    }

    /** Native hunter controls have a separate mode from Epic Fight's battle mode. */
    public static boolean isCombatMode(Entity entity) {
        return variables(entity).map(value -> value.combatmode).orElse(false);
    }

    public static int skillPage(Entity entity) {
        return variables(entity).map(value -> value.PskillPage >= 2 ? 2 : 1).orElse(1);
    }

    public static ResourceLocation hunterClass(Entity entity) {
        return isAvailable(entity)
                ? HunterClassRegistry.of(entity).id()
                : HunterClassRegistry.NONE.id();
    }

    public static String rank(Entity entity) {
        return isAvailable(entity) ? HunterProgress.rank(entity).trim() : "";
    }

    public static int level(Entity entity) {
        double level = variables(entity).map(value -> value.Level).orElse(0.0);
        return (int) Math.min(Integer.MAX_VALUE, Math.floor(nonNegativeFinite(level)));
    }

    public static double strength(Entity entity) {
        return effective(entity, HunterStats::strength);
    }

    public static double agility(Entity entity) {
        return effective(entity, HunterStats::agility);
    }

    public static double perception(Entity entity) {
        return effective(entity, HunterStats::perception);
    }

    public static double vitality(Entity entity) {
        return effective(entity, HunterStats::vitality);
    }

    public static double intelligence(Entity entity) {
        return effective(entity, HunterStats::intelligence);
    }

    public static double mana(Entity entity) {
        return effective(entity, HunterMana::current);
    }

    public static double maxMana(Entity entity) {
        return effective(entity, HunterMana::maximum);
    }

    public static List<String> learned(Entity entity) {
        return isAvailable(entity) ? HunterSkills.learned(entity) : List.of();
    }

    public static boolean hasLearned(Entity entity, String skillName) {
        return isAvailable(entity) && HunterSkills.hasLearned(entity, skillName);
    }

    /**
     * Grants a registered addon skill once and lets SLR synchronize its list.
     * Returns false for unawakened players, unknown skills and duplicate grants.
     */
    public static boolean learn(Entity entity, String skillName) {
        if (!(entity instanceof ServerPlayer) || !isAwakened(entity)
                || !HunterAbilityRegistry.isContributed(skillName)) {
            return false;
        }
        return HunterSkills.learn(entity, skillName);
    }

    /** Removes a contributed skill and its native slots; caller owns operator authorization. */
    public static boolean forget(Entity entity, String skillName) {
        if (!(entity instanceof ServerPlayer) || !isAvailable(entity)
                || !HunterAbilityRegistry.isContributed(skillName)) {
            return false;
        }
        String canonicalName = HunterAbilityRegistry.byName(skillName).orElseThrow().name();
        var state = variables(entity).orElseThrow();
        boolean cleared = false;
        for (int slot = 1; slot <= SKILL_SLOTS; slot++) {
            if (canonicalName.equals(SkillSlotHelper.getSlot(state, slot))) {
                SkillSlotHelper.setSlot(state, slot, "");
                cleared = true;
            }
        }
        if (canonicalName.equals(state.PselectedPower)) {
            state.PselectedPower = "";
            cleared = true;
        }
        boolean forgotten = HunterSkills.forget(entity, canonicalName);
        if (cleared && !forgotten) state.syncPlayerVariables(entity);
        return forgotten || cleared;
    }

    /** Returns the existing native slot contents, or an empty string for invalid/missing slots. */
    public static String equipped(Entity entity, int slot) {
        if (slot < 1 || slot > SKILL_SLOTS) return "";
        return variables(entity).map(state -> SkillSlotHelper.getSlot(state, slot)).orElse("");
    }

    public static String selectedSkill(Entity entity) {
        return variables(entity).map(state -> state.PselectedPower).orElse("");
    }

    /** Remove only this registered contributed skill's slots, preserving its earned learned entry. */
    public static boolean clearEquippedSkill(Entity entity,String skillName) {
        if(!(entity instanceof ServerPlayer player)||!player.server.isSameThread()||!isAvailable(entity)||!HunterAbilityRegistry.isContributed(skillName))return false;
        var canonical=HunterAbilityRegistry.byName(skillName).orElseThrow().name();
        var state=variables(entity).orElseThrow();boolean changed=false;
        for(int slot=1;slot<=SKILL_SLOTS;slot++)if(canonical.equals(SkillSlotHelper.getSlot(state,slot))){
            SkillSlotHelper.setSlot(state,slot,"");changed=true;
        }
        if(canonical.equals(state.PselectedPower)){state.PselectedPower="";changed=true;}
        if(changed)state.syncPlayerVariables(entity);
        return changed;
    }

    /**
     * Equips a learned, contributed skill into SLR's existing slot. This requires
     * native awakening, not System access; callers enforce their own family rule.
     */
    public static boolean equip(Entity entity, String skillName, int slot) {
        if (slot < 1 || slot > SKILL_SLOTS || !canEquip(entity, skillName)) return false;
        String canonicalName = HunterAbilityRegistry.byName(skillName).orElseThrow().name();
        var state = variables(entity).orElseThrow();
        if (!canonicalName.equals(SkillSlotHelper.getSlot(state, slot))) {
            SkillSlotHelper.setSlot(state, slot, canonicalName);
            state.syncPlayerVariables(entity);
        }
        return true;
    }

    /**
     * Returns this skill's existing slot or fills its first free native slot.
     * Returns zero if unavailable/full. Existing player choices are preserved.
     */
    public static int equipFirstFree(Entity entity, String skillName) {
        if (!canEquip(entity, skillName)) return 0;
        String canonicalName = HunterAbilityRegistry.byName(skillName).orElseThrow().name();
        for (int slot = 1; slot <= SKILL_SLOTS; slot++) {
            if (canonicalName.equals(equipped(entity, slot))) return slot;
        }
        for (int slot = 1; slot <= SKILL_SLOTS; slot++) {
            String existing = equipped(entity, slot);
            if (existing.isBlank() || "empty".equals(existing)) {
                return equip(entity, canonicalName, slot) ? slot : 0;
            }
        }
        return 0;
    }

    private static boolean canEquip(Entity entity, String skillName) {
        return entity instanceof ServerPlayer player && player.isAlive()
                && !player.isRemoved() && !player.isSpectator() && isAwakened(player)
                && HunterAbilityRegistry.isContributed(skillName)
                && HunterSkills.hasLearned(player,
                        HunterAbilityRegistry.byName(skillName).orElseThrow().name());
    }

    /** Keeps native party, pet, shadow-ownership, team and PvP protections. */
    public static boolean isValidTarget(Entity caster, Entity target) {
        if(caster==null||target==null)return false;
        if(!com.huntersandgates.citylife.TrainingService.allowedTarget(caster,target))return false;
        String summonedBy=target.getPersistentData().getString("huntersgates_summoner");
        java.util.UUID imageOwner=target instanceof com.huntersandgates.entity.PowerDecoyEntity image?image.ownerId():null;
        if(caster.getUUID().toString().equals(summonedBy)||caster.getUUID().equals(imageOwner))return false;
        if((imageOwner!=null||!summonedBy.isBlank())&&caster.level() instanceof net.minecraft.server.level.ServerLevel level&&caster instanceof net.minecraft.world.entity.LivingEntity living){
            try{var owner=level.getEntity(imageOwner!=null?imageOwner:java.util.UUID.fromString(summonedBy));if(owner instanceof net.minecraft.world.entity.LivingEntity ally&&com.huntersandgates.platform.PowerTargets.ally(living,ally))return false;}catch(IllegalArgumentException ignored){}
        }
        if(caster instanceof net.solocraft.entity.HunterEntity hunter
                && com.huntersandgates.society.SocietyPowerAccess.isManaged(hunter)
                && (!(target instanceof net.minecraft.world.entity.LivingEntity livingTarget)
                    || !com.huntersandgates.society.SocietyPowerAccess.validTarget(hunter,livingTarget)))return false;
        return caster instanceof net.minecraft.world.entity.LivingEntity living && living.isAlive()
                && !living.isSpectator() && ((caster instanceof ServerPlayer&&isAwakened(caster))
                ||(caster instanceof net.solocraft.entity.HunterEntity hunter&&com.huntersandgates.platform.NpcPowerProfiles.family(hunter).isPresent()))
                && MageCombatHelper.isValidTarget(caster, target);
    }

    /** Uses SLR's attributed magic damage, preserving its damage event pipeline. */
    public static boolean hurt(Entity caster, Entity target, float amount) {
        if(caster instanceof net.solocraft.entity.HunterEntity hunter
                &&com.huntersandgates.society.SocietyPowerAccess.isManaged(hunter)){
            if(!Float.isFinite(amount)||amount<=0||!isValidTarget(caster,target))return false;
            // The native helper resolves owned animals to their player owner. Managed
            // hunters are independent characters and must remain the credited attacker.
            var damageType=net.minecraft.resources.ResourceKey.create(
                    net.minecraft.core.registries.Registries.DAMAGE_TYPE,
                    ResourceLocation.fromNamespaceAndPath("sololeveling","mage"));
            var damage=new net.minecraft.world.damagesource.DamageSource(
                    caster.level().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                            .getHolderOrThrow(damageType),hunter);
            return target.hurt(damage,amount);
        }
        return Float.isFinite(amount) && amount > 0.0f && isValidTarget(caster, target)
                && MageCombatHelper.hurt(caster.level(), caster, target, amount);
    }

    private static double effective(Entity entity, ToDoubleFunction<Entity> getter) {
        return isAvailable(entity) ? nonNegativeFinite(getter.applyAsDouble(entity)) : 0.0;
    }

    private static double nonNegativeFinite(double value) {
        return Double.isFinite(value) ? Math.max(0.0, value) : 0.0;
    }

    private static Optional<SololevelingModVariables.PlayerVariables> variables(Entity entity) {
        if (entity == null) {
            return Optional.empty();
        }
        Optional<SololevelingModVariables.PlayerVariables> state =
                entity.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null);
        return state == null ? Optional.empty() : state;
    }
}
