package com.huntersandgates.tournament;

import com.huntersandgates.platform.HumanPotential.Rank;
import com.huntersandgates.equipment.GearProfiles;
import com.huntersandgates.equipment.EquipmentReinforcement;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.tournament.network.TournamentNetwork;
import java.util.*;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.api.hunter.HunterClassRegistry;

/**
 * Temporary, server-owned division limits. Native rank, level, stats and skill
 * progression are never rewritten. Ending suppression removes only our own
 * modifiers and cannot restore spent health, absorption or mana.
 */
public final class TournamentSuppression {
    public static final String MARKER = "huntersgates_tournament_limit";
    private static final ResourceLocation MODIFIER = ResourceLocation.fromNamespaceAndPath("huntersgates", "tournament_limit");
    private static final Set<String> PREMATCH_EFFECTS = Set.of("minecraft:night_vision", "minecraft:glowing", "minecraft:water_breathing");
    private static final TagKey<net.minecraft.world.item.Item> NATIVE_FIGHTER_SWORDS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("minecraft", "nsword"));
    private static final Set<PowerCatalog.Operator> UNSAFE = EnumSet.of(
            PowerCatalog.Operator.REVIVE, PowerCatalog.Operator.PORTAL,
            PowerCatalog.Operator.ANCHOR, PowerCatalog.Operator.PHASE,
            PowerCatalog.Operator.EXTENSION);
    private static final Set<String> SAFE_ENCHANTMENTS = Set.of("sharpness", "smite", "bane_of_arthropods",
            "knockback", "sweeping_edge", "unbreaking", "mending", "protection", "projectile_protection",
            "blast_protection", "fire_protection", "feather_falling", "respiration", "aqua_affinity",
            "depth_strider", "soul_speed", "swift_sneak", "power", "punch", "infinity", "quick_charge",
            "piercing", "multishot", "loyalty", "impaling", "binding_curse", "vanishing_curse");
    // Exact reviewed ordinary melee and armor items only.
    // New profiles and active artifacts are not automatically admitted.
    private static final Set<String> REVIEWED_PHASE6_GEAR = Set.of(
            "huntersgates:argentite_sword", "huntersgates:argentite_dagger", "huntersgates:mithril_sword",
            "huntersgates:adamantite_greatsword", "huntersgates:orichalcum_runeblade", "huntersgates:aetherium_blade",
            "huntersgates:abyssium_reaver", "huntersgates:astralite_edge", "huntersgates:voidsteel_saber",
            "huntersgates:primordium_greatblade",
            "huntersgates:argentite_battleaxe", "huntersgates:mithril_waraxe", "huntersgates:adamantite_cleaver",
            "huntersgates:orichalcum_executioner", "huntersgates:aetherium_battleaxe", "huntersgates:abyssium_waraxe",
            "huntersgates:astralite_cleaver", "huntersgates:voidsteel_executioner", "huntersgates:primordium_worldsplitter",
            "huntersgates:argentite_spear", "huntersgates:mithril_lance", "huntersgates:adamantite_halberd",
            "huntersgates:orichalcum_glaive", "huntersgates:aetherium_spear", "huntersgates:abyssium_lance",
            "huntersgates:astralite_halberd", "huntersgates:voidsteel_glaive", "huntersgates:primordium_skyspike",
            "huntersgates:argentite_katana", "huntersgates:mithril_moonblade", "huntersgates:adamantite_crimson_edge",
            "huntersgates:orichalcum_sunblade", "huntersgates:aetherium_storm_katana", "huntersgates:abyssium_nightfang",
            "huntersgates:astralite_starcleaver", "huntersgates:voidsteel_eclipse", "huntersgates:primordium_heavens_edge",
            "huntersgates:argentite_mace", "huntersgates:mithril_warhammer", "huntersgates:adamantite_maul",
            "huntersgates:orichalcum_sun_mace", "huntersgates:aetherium_thunderhammer", "huntersgates:abyssium_gravity_maul",
            "huntersgates:astralite_comet_mace", "huntersgates:voidsteel_dreadhammer", "huntersgates:primordium_earthshaker",
            "huntersgates:runefrost_helmet", "huntersgates:runefrost_chestplate", "huntersgates:runefrost_leggings", "huntersgates:runefrost_boots",
            "huntersgates:runeblaze_helmet", "huntersgates:runeblaze_chestplate", "huntersgates:runeblaze_leggings", "huntersgates:runeblaze_boots",
            "huntersgates:adamantite_guardian_helmet", "huntersgates:adamantite_guardian_chestplate", "huntersgates:adamantite_guardian_leggings", "huntersgates:adamantite_guardian_boots",
            "huntersgates:orichalcum_arcanist_helmet", "huntersgates:orichalcum_arcanist_chestplate", "huntersgates:orichalcum_arcanist_leggings", "huntersgates:orichalcum_arcanist_boots");
    private static final Map<String, Rank> REVIEWED_EQUIPMENT = equipment();
    private static final List<Holder<Attribute>> ATTRIBUTES = List.of(Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE,
            Attributes.MOVEMENT_SPEED, Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS, Attributes.ATTACK_SPEED,
            Attributes.KNOCKBACK_RESISTANCE, Attributes.ENTITY_INTERACTION_RANGE);

    public record Limits(double health, double damage, double mana, double stat, double speed,
                         double armor, double toughness, double absorption, int summons, int constructs,
                         int enchantmentLevel) {}

    private static final double[] HEALTH = {40, 60, 90, 130, 180, 240, 320, 420, 550, 720, 960};
    private static final double[] DAMAGE = {6, 9, 13, 18, 24, 32, 42, 54, 70, 90, 120};
    private static final double[] MANA = {1000, 1500, 2500, 4000, 6500, 10000, 16000, 25000, 40000, 65000, 100000};
    private static final double[] STATS = {5, 10, 25, 50, 100, 200, 400, 800, 1600, 3200, 6400};
    private static final double[] TOUGHNESS = {0, 0, 2, 3, 4, 6, 8, 10, 12, 16, 20};
    private static final double[] ABSORPTION = {0, 2, 4, 6, 8, 12, 16, 20, 28, 36, 48};

    private TournamentSuppression() {}

    public static Limits limits(Rank rank) {
        Objects.requireNonNull(rank, "rank");
        int index = rank.ordinal();
        return new Limits(HEALTH[index], DAMAGE[index], MANA[index], STATS[index], .12 + index * .02,
                Math.min(40, 4 + index * 4), TOUGHNESS[index], ABSORPTION[index], Math.min(4, 1 + index / 2),
                Math.min(12, 3 + index), Math.min(5, index));
    }

    /** Invalid and stale serialized entries never create an unrestricted active lease. */
    public static Rank cap(Entity actor) {
        if (actor == null || !actor.getPersistentData().contains(MARKER, Tag.TAG_COMPOUND)) return null;
        CompoundTag tag = actor.getPersistentData().getCompound(MARKER);
        if (tag.getInt("schema") != 1 || !tag.hasUUID("match")) return null;
        try { return Rank.valueOf(tag.getString("cap")); }
        catch (IllegalArgumentException invalid) { return null; }
    }

    public static boolean limited(Entity actor) { return cap(actor) != null; }

    public static UUID matchId(Entity actor) {
        return limited(actor) ? actor.getPersistentData().getCompound(MARKER).getUUID("match") : null;
    }

    /** The match service is the sole caller that may issue or change a suppression lease. */
    public static boolean begin(LivingEntity actor, Rank rank, UUID match) {
        if (actor == null || rank == null || match == null || !(actor.level() instanceof ServerLevel level)
                || !level.getServer().isSameThread() || !actor.isAlive() || actor.isRemoved()) return false;
        if (limited(actor)) {
            if (!match.equals(matchId(actor)) || rank != cap(actor)) return false;
            maintain(actor);
            TournamentNetwork.sync(actor);
            return equipmentIssue(actor, rank).isEmpty();
        }
        String issue = equipmentIssue(actor, rank);
        if (!issue.isEmpty()) { message(actor, issue); return false; }
        // Discard precast projectiles, summons, barriers and reactions before the
        // first round. Old StepLeases cannot become valid again after leaving.
        PowerCombat.clear(actor);
        removeModifiers(actor);
        CompoundTag marker = new CompoundTag();
        marker.putInt("schema", 1);
        marker.putUUID("match", match);
        marker.putString("cap", rank.name());
        actor.getPersistentData().put(MARKER, marker);
        maintain(actor);
        TournamentNetwork.sync(actor);
        return true;
    }

    public static void maintain(LivingEntity actor) {
        Rank rank = cap(actor);
        if (rank == null || actor.level().isClientSide) return;
        Limits limit = limits(rank);
        apply(actor, Attributes.MAX_HEALTH, limit.health());
        apply(actor, Attributes.ATTACK_DAMAGE, limit.damage());
        apply(actor, Attributes.MOVEMENT_SPEED, limit.speed());
        apply(actor, Attributes.ARMOR, limit.armor());
        apply(actor, Attributes.ARMOR_TOUGHNESS, limit.toughness());
        apply(actor, Attributes.ATTACK_SPEED, 4 + rank.ordinal() * .3);
        apply(actor, Attributes.KNOCKBACK_RESISTANCE, .2 + rank.ordinal() * .05);
        apply(actor, Attributes.ENTITY_INTERACTION_RANGE, 3 + rank.ordinal() * .1);
        float health = actor.getHealth();
        if (!Float.isFinite(health) || health > actor.getMaxHealth()) actor.setHealth(Float.isFinite(health) ? actor.getMaxHealth() : 1);
        float absorption = actor.getAbsorptionAmount();
        if (!Float.isFinite(absorption) || absorption > limit.absorption())
            actor.setAbsorptionAmount(Float.isFinite(absorption) ? (float) limit.absorption() : 0);
        var motion = actor.getDeltaMovement();
        double horizontal = Math.sqrt(motion.x * motion.x + motion.z * motion.z);
        double maxMotion = limit.speed() * 3; // sprinting/dodging remain available inside the division
        if (!Double.isFinite(horizontal)) actor.setDeltaMovement(0, Double.isFinite(motion.y) ? motion.y : 0, 0);
        else if (horizontal > maxMotion) actor.setDeltaMovement(motion.x * maxMotion / horizontal,
                motion.y, motion.z * maxMotion / horizontal);
        clampMana(actor);
    }

    /** Returns true only for effects that are reviewed for a bounded sanctioned bout. */
    public static boolean allowsEffect(LivingEntity actor, MobEffectInstance effect) {
        if (!limited(actor)) return true;
        if (effect == null) return false;
        ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect().value());
        if (id == null || !id.getNamespace().equals("minecraft")) return false;
        int maxAmplifier = Math.min(2, cap(actor).ordinal() / 3);
        return switch (id.getPath()) {
            case "night_vision", "glowing", "blindness", "darkness", "weakness", "slowness", "mining_fatigue",
                    "hunger", "nausea", "poison", "wither", "slow_falling", "fire_resistance", "water_breathing" ->
                    effect.getAmplifier() <= Math.max(1, maxAmplifier) && effect.getDuration() <= 1200;
            case "strength", "speed", "jump_boost", "regeneration", "resistance", "absorption", "health_boost" ->
                    effect.getAmplifier() <= maxAmplifier && effect.getDuration() <= 1200;
            default -> false;
        };
    }

    public static void end(LivingEntity actor) {
        if (actor == null || actor.level().isClientSide) return;
        boolean owned = actor.getPersistentData().contains(MARKER);
        float health = actor.getHealth();
        float absorption = actor.getAbsorptionAmount();
        if (owned) {
            PowerCombat.clear(actor);
            // Entry admits only the three benign effects below. Other effects
            // arose during the bout, including native CONTROL/DEFENSE effects
            // that were applied directly and have no PowerCombat lease.
            for (MobEffectInstance effect : List.copyOf(actor.getActiveEffects())) {
                ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect().value());
                if (id == null || !PREMATCH_EFFECTS.contains(id.toString())) actor.removeEffect(effect.getEffect());
            }
        }
        actor.getPersistentData().remove(MARKER);
        removeModifiers(actor);
        // No resource snapshot is restored. A wounded participant remains wounded.
        if (Float.isFinite(health) && actor.getHealth() > health) actor.setHealth(health);
        if (Float.isFinite(absorption) && actor.getAbsorptionAmount() > absorption) actor.setAbsorptionAmount(absorption);
        if (owned && actor instanceof ServerPlayer) {
            var nativeState = actor.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null);
            if (nativeState != null) nativeState.ifPresent(state -> {
                state.Mana = net.solocraft.api.HunterMana.maximum(actor);
                state.syncPlayerVariables(actor);
            });
        }
        TournamentNetwork.sync(actor);
    }

    /** The match service calls this when a saved actor has no live match after login/restart. */
    public static void cleanupStale(LivingEntity actor) { end(actor); }

    /** Mixin boundary for native effective stats; permanent capability fields remain untouched. */
    public static double limitNativeStat(Entity actor, double value) {
        Rank rank = cap(actor);
        return rank == null ? value : finiteClamp(value, limits(rank).stat());
    }

    /** Mixin boundary includes native flat mana bonuses, including Monarch hearts. */
    public static double limitManaMaximum(Entity actor, double value) {
        Rank rank = cap(actor);
        return rank == null ? value : finiteClamp(value, limits(rank).mana());
    }

    public static void clampMana(LivingEntity actor) {
        if (!(actor instanceof ServerPlayer) || !limited(actor)) return;
        var optional = actor.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null);
        if (optional == null || optional.isEmpty()) return;
        var nativeState = optional.get();
        double max = limitManaMaximum(actor, net.solocraft.api.HunterMana.maximum(actor));
        double next = finiteClamp(nativeState.MP, max);
        if (Double.compare(next, nativeState.MP) != 0 || Double.compare(max, nativeState.Mana) != 0) {
            nativeState.MP = next;
            nativeState.Mana = max;
            nativeState.syncPlayerVariables(actor);
        }
    }

    public static float limitDamage(LivingEntity actor, float damage) {
        Rank rank = cap(actor);
        return rank == null ? damage : (float) finiteClamp(damage, limits(rank).damage());
    }

    public static int summonLimit(LivingEntity actor) { return limited(actor) ? limits(cap(actor)).summons() : 4; }
    public static int constructLimit(LivingEntity actor) { return limited(actor) ? limits(cap(actor)).constructs() : 12; }

    /** Called only for our temporary, owner-tagged summon after its successful level join. */
    public static void inheritSummonLimit(LivingEntity owner, LivingEntity summon) {
        if (!limited(owner) || summon == null || owner.level() != summon.level()
                || !summon.getPersistentData().getBoolean("huntersgates_temporary_summon")
                || !owner.getUUID().toString().equals(summon.getPersistentData().getString("huntersgates_summoner"))) return;
        summon.getPersistentData().put(MARKER, owner.getPersistentData().getCompound(MARKER).copy());
        maintain(summon);
    }

    public static double summonMovement(LivingEntity owner, double movement) {
        return limited(owner) ? finiteClamp(movement, limits(cap(owner)).speed()) : movement;
    }

    public static boolean allowSummons(LivingEntity actor, int requested) {
        if (!limited(actor)) return true;
        if (requested < 1 || requested > summonLimit(actor) || !(actor.level() instanceof ServerLevel level)) return false;
        String owner = actor.getUUID().toString();
        int existing = level.getEntitiesOfClass(LivingEntity.class, actor.getBoundingBox().inflate(96),
                entity -> entity.isAlive() && owner.equals(entity.getPersistentData().getString("huntersgates_summoner"))).size();
        return existing + requested <= summonLimit(actor);
    }

    public static boolean allowsAbility(LivingEntity actor, String id) {
        if (!limited(actor)) return true;
        return allowsAbility(actor, id == null ? null : PowerCatalog.get().abilities().get(id));
    }

    /** All native cast entry points must use an explicitly reviewed technique in a sanctioned bout. */
    public static boolean allowsNativeSkill(Entity actor, String name) {
        if (!limited(actor)) return true;
        if (!(actor instanceof LivingEntity living) || name == null) return false;
        var ability = net.solocraft.api.skill.HunterAbilityRegistry.byName(name).orElse(null);
        return ability != null && ability.id().getNamespace().equals("huntersgates")
                && allowsAbility(living, ability.id().getPath());
    }

    public static void refusedNativeSkill(Entity actor) {
        if (actor instanceof ServerPlayer player)
            player.displayClientMessage(Component.literal("That technique is not eligible for this tournament division. Use an approved power or your weapon moveset."), true);
    }

    public static boolean allowsAbility(LivingEntity actor, PowerCatalog.Ability ability) {
        if (!limited(actor)) return true;
        if (ability == null || ability.tier().equals("authority") || !equipmentIssue(actor, cap(actor)).isEmpty()) return false;
        int allowedMastery = Math.min(4, cap(actor).ordinal());
        return ability.requiredMastery().ordinal() <= allowedMastery
                && ability.steps().stream().allMatch(step -> allowsStep(actor, step));
    }

    public static boolean allowsStep(LivingEntity actor, PowerCatalog.Step step) {
        if (!limited(actor)) return true;
        if (step == null || UNSAFE.contains(step.type()) || !equipmentIssue(actor, cap(actor)).isEmpty()) return false;
        int index = cap(actor).ordinal();
        if (step.type() == PowerCatalog.Operator.DOMAIN && index < Rank.B.ordinal()) return false;
        if (step.type() == PowerCatalog.Operator.SUMMON
                && com.huntersandgates.monarch.MonarchRetainers.admissionCount(actor, step) > summonLimit(actor)) return false;
        // Grouped controllers do not turn many simultaneous weapons into one
        // sanctioned construct. New extension handlers need a separate review.
        if (step.integer("node_count", 0) > constructLimit(actor)) return false;
        if (step.type() == PowerCatalog.Operator.COPY && step.text("mode", "").equals("steal")) return false;
        if (step.type() == PowerCatalog.Operator.CONTROL && Set.of("execute", "seal", "suppress").contains(step.text("mode", ""))) return false;
        if (step.number("range", 0) > Math.min(32, 12 + index * 2)
                || step.number("radius", 0) > Math.min(12, 4 + index)
                || step.integer("duration_ticks", 1) > 400
                || step.integer("resistance", 0) > Math.min(3, 1 + index / 3)
                || step.number("reflection", 0) > .5) return false;
        return true;
    }

    /** Concrete denial used at entry and on equipment changes; inventory is never confiscated. */
    public static String equipmentIssue(LivingEntity actor, Rank rank) {
        if (actor == null || rank == null) return "Tournament equipment could not be verified.";
        if (actor instanceof ServerPlayer player) {
            var nativeState = player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null);
            if (player.getAbilities().flying || player.getAbilities().invulnerable || player.noPhysics
                    || net.solocraft.api.vessel.VesselState.isSpiritualized(player)
                    || nativeState != null && nativeState.isPresent() && nativeState.get().inv)
                return "End flight, invulnerability and native authority forms before entering a tournament.";
        }
        for (Holder<Attribute> type : ATTRIBUTES) {
            AttributeInstance attribute = actor.getAttribute(type);
            if (attribute != null && !Double.isFinite(rawValue(attribute)))
                return "A combat attribute is invalid. Remove the conflicting equipment or effect before entering.";
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = actor.getItemBySlot(slot);
            String reason = itemIssue(stack, slot, rank);
            if (!reason.isEmpty()) return reason;
        }
        if (!limited(actor)) for (MobEffectInstance effect : actor.getActiveEffects()) {
            ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect().value());
            if ((id == null || !PREMATCH_EFFECTS.contains(id.toString())) && !reviewedNativeFighterPassive(actor, effect, rank))
                return "Wait for active potions and power effects to end before entering a tournament.";
        }
        return "";
    }

    /** Pinned ClassPassivesProcedure refreshes only these exact Fighter effects every 60 ticks. */
    private static boolean reviewedNativeFighterPassive(LivingEntity actor, MobEffectInstance effect, Rank rank) {
        if (!(actor instanceof ServerPlayer) || effect.getAmplifier() != 0
                || effect.getDuration() < 1 || effect.getDuration() > 60
                || effect.isAmbient() || effect.isVisible() || effect.showIcon()
                || HunterClassRegistry.of(actor) != HunterClassRegistry.FIGHTER) return false;
        var nativeState = actor.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null);
        if (nativeState == null || nativeState.isEmpty()
                || nativeState.get().Classes != HunterClassRegistry.FIGHTER.legacyId()) return false;
        if (effect.getEffect().equals(MobEffects.DAMAGE_BOOST)) {
            ItemStack sword = actor.getMainHandItem();
            return sword.is(NATIVE_FIGHTER_SWORDS) && itemIssue(sword, EquipmentSlot.MAINHAND, rank).isEmpty();
        }
        if (effect.getEffect().equals(MobEffects.DAMAGE_RESISTANCE)) {
            ItemStack shield = actor.getOffhandItem();
            return shield.getItem() instanceof ShieldItem && itemIssue(shield, EquipmentSlot.OFFHAND, rank).isEmpty();
        }
        return false;
    }

    public static String itemIssue(ItemStack stack, EquipmentSlot slot, Rank rank) {
        if (stack.isEmpty()) return "";
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        Rank needed = REVIEWED_EQUIPMENT.get(key.toString());
        var profile = GearProfiles.find(stack).orElse(null);
        if (profile != null || REVIEWED_PHASE6_GEAR.contains(key.toString())) {
            // Phase 6 grade is a minimum division, not the actor's actual Hunter rank.
            // Do not let an optional generic item tag lower this reviewed minimum or
            // admit an active artifact. Native attribute/enchantment checks still apply.
            if (profile == null || !REVIEWED_PHASE6_GEAR.contains(profile.id()) || !profile.reinforceable())
                return stack.getHoverName().getString() + " is not reviewed for tournament use.";
            int evolution = EquipmentReinforcement.evolution(stack);
            if (EquipmentReinforcement.level(stack) < 0 || evolution < 0)
                return stack.getHoverName().getString() + " has invalid enhancement data.";
            if (evolution > 0)
                return stack.getHoverName().getString() + " is evolved gear pending tournament balance review.";
            var socket = com.huntersandgates.equipment.EquipmentRunestones.socket(stack);
            if (!socket.valid() || socket.rune() != null)
                return stack.getHoverName().getString() + " has unreviewed runestone enhancement.";
            try { needed = Rank.valueOf(profile.grade()); }
            catch (IllegalArgumentException invalid) {
                return stack.getHoverName().getString() + " has no supported tournament division.";
            }
        } else {
            // A pack can explicitly review other equipment per division. Namespace alone
            // is never accepted as proof that arbitrary modded gear obeys the rules.
            for (Rank candidate : Rank.values()) {
                TagKey<net.minecraft.world.item.Item> tag = TagKey.create(Registries.ITEM,
                        ResourceLocation.fromNamespaceAndPath("huntersgates", "tournament/" + candidate.name().toLowerCase(Locale.ROOT)));
                if (stack.is(tag) && (needed == null || candidate.ordinal() < needed.ordinal())) needed = candidate;
            }
        }
        if (needed == null) return stack.getHoverName().getString() + " is not reviewed for tournament use. Equip an approved weapon or armor piece.";
        if (needed.ordinal() > rank.ordinal()) return stack.getHoverName().getString() + " requires the " + needed + " division or higher.";
        int enchantmentLimit = limits(rank).enchantmentLevel();
        for (var entry : EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet()) {
            var enchantmentKey = entry.getKey().unwrapKey().map(value -> value.location()).orElse(null);
            if (enchantmentKey == null || !enchantmentKey.getNamespace().equals("minecraft")
                    || !SAFE_ENCHANTMENTS.contains(enchantmentKey.getPath()))
                return stack.getHoverName().getString() + " has an enchantment that is not reviewed for nonlethal matches.";
            if (entry.getIntValue() > Math.min(enchantmentLimit, entry.getKey().value().getMaxLevel()))
                return "The " + rank + " division allows enchantments up to level " + enchantmentLimit + ".";
        }
        String[] issue = {""};
        stack.forEachModifier(slot, (attribute, modifier) -> {
            if (!issue[0].isEmpty()) return;
            double amount = modifier.amount();
            if (!Double.isFinite(amount) || !reviewedAttribute(attribute)) {
                issue[0] = stack.getHoverName().getString() + " has an unreviewed attribute modifier.";
                return;
            }
            double maximum = equipmentAttributeMaximum(attribute, rank);
            if (modifier.operation() != AttributeModifier.Operation.ADD_VALUE) maximum = .5;
            if (amount > maximum) issue[0] = stack.getHoverName().getString() + " exceeds the " + rank + " division's equipment limit.";
        });
        return issue[0];
    }

    private static boolean reviewedAttribute(Holder<Attribute> attribute) {
        return ATTRIBUTES.contains(attribute) || attribute.equals(Attributes.ATTACK_KNOCKBACK)
                || attribute.equals(Attributes.BLOCK_INTERACTION_RANGE);
    }

    private static double equipmentAttributeMaximum(Holder<Attribute> attribute, Rank rank) {
        Limits limit = limits(rank);
        if (attribute.equals(Attributes.ATTACK_DAMAGE)) return limit.damage();
        if (attribute.equals(Attributes.ARMOR)) return limit.armor();
        if (attribute.equals(Attributes.ARMOR_TOUGHNESS)) return limit.toughness();
        if (attribute.equals(Attributes.MAX_HEALTH)) return limit.health();
        if (attribute.equals(Attributes.MOVEMENT_SPEED)) return limit.speed();
        if (attribute.equals(Attributes.KNOCKBACK_RESISTANCE)) return .2 + rank.ordinal() * .05;
        if (attribute.equals(Attributes.ATTACK_KNOCKBACK)) return 1 + rank.ordinal() * .1;
        if (attribute.equals(Attributes.ENTITY_INTERACTION_RANGE) || attribute.equals(Attributes.BLOCK_INTERACTION_RANGE)) return 1;
        return 4;
    }

    private static Map<String, Rank> equipment() {
        Map<String, Rank> result = new HashMap<>();
        for (String material : List.of("wooden", "stone", "golden", "iron", "diamond", "netherite")) {
            Rank rank = switch (material) { case "wooden", "stone" -> Rank.E; case "golden", "iron" -> Rank.D; case "diamond" -> Rank.C; default -> Rank.B; };
            for (String kind : List.of("sword", "axe", "pickaxe", "shovel", "hoe")) result.put("minecraft:" + material + "_" + kind, rank);
            for (String kind : List.of("tachi", "longsword", "spear", "greatsword", "dagger")) result.put("epicfight:" + material + "_" + kind, rank);
            result.put("wom:" + material + "_staff", rank);
            result.put("wom:" + material + "_greataxe", rank);
        }
        for (String material : List.of("leather", "golden", "chainmail", "iron", "diamond", "netherite")) {
            Rank rank = switch (material) { case "leather" -> Rank.E; case "golden", "chainmail", "iron" -> Rank.D; case "diamond" -> Rank.C; default -> Rank.B; };
            for (String slot : List.of("helmet", "chestplate", "leggings", "boots")) result.put("minecraft:" + material + "_" + slot, rank);
        }
        for (String item : List.of("shield", "bow", "crossbow", "arrow")) result.put("minecraft:" + item, Rank.E);
        result.put("minecraft:trident", Rank.B);
        result.put("minecraft:turtle_helmet", Rank.D);
        // The pinned native tablet only opens its authenticated network screen;
        // players must be able to hold it while entering or using bout controls.
        result.put("hunter_society:hunter_tablet", Rank.E);
        // The pinned SLR tier swords and these daggers are plain LegacySwordItem
        // weapons: ordinary damage/speed modifiers, with no active-use callback.
        // Native NPCs keep the same item and weapon style when drawing them.
        for (Rank rank : List.of(Rank.E, Rank.D, Rank.C, Rank.B, Rank.A, Rank.S))
            result.put("sololeveling:" + rank.name().toLowerCase(Locale.ROOT) + "_tier_sword", rank);
        result.put("sololeveling:dagger_karambit_e", Rank.E);
        for (String item : List.of("dagger_knight_d", "sword_curved_d", "sword_warrior_d"))
            result.put("sololeveling:" + item, Rank.D);
        for (String item : List.of("dagger_chain_c", "sword_twinwing_c"))
            result.put("sololeveling:" + item, Rank.C);
        for (String item : List.of("dagger_golden_b", "sword_enriched_b", "sword_nature_b"))
            result.put("sololeveling:" + item, Rank.B);
        for (String item : List.of("dagger_duolity_a", "dagger_heat_a"))
            result.put("sololeveling:" + item, Rank.A);
        result.put("sololeveling:katana_s", Rank.S);
        result.put("epicfight:bokken", Rank.E);
        result.put("epicfight:uchigatana", Rank.C);
        for (String item : List.of("stray_hat", "stray_robe", "stray_pants", "glove")) result.put("epicfight:" + item, Rank.D);
        // Pinned WoM melee movesets are retained; rank/damage/attribute limits
        // apply around their native combos rather than replacing animations.
        result.put("wom:agony", Rank.S);
        result.put("wom:moonless", Rank.S);
        return Map.copyOf(result);
    }

    private static void apply(LivingEntity actor, Holder<Attribute> type, double maximum) {
        AttributeInstance attribute = actor.getAttribute(type);
        if (attribute == null) return;
        attribute.removeModifier(MODIFIER);
        double raw = rawValue(attribute);
        if (!Double.isFinite(raw) || raw > maximum) {
            double factor = Double.isFinite(raw) && raw > 0 ? maximum / raw - 1 : -1;
            attribute.addTransientModifier(new AttributeModifier(MODIFIER, Math.max(-1, Math.min(0, factor)),
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    /** Compute before vanilla's RangedAttribute clamp so enormous stats cannot defeat a ratio limiter. */
    private static double rawValue(AttributeInstance attribute) {
        double base = attribute.getBaseValue();
        for (AttributeModifier modifier : attribute.getModifiers())
            if (!modifier.id().equals(MODIFIER) && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) base += modifier.amount();
        double value = base;
        for (AttributeModifier modifier : attribute.getModifiers())
            if (!modifier.id().equals(MODIFIER) && modifier.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE) value += base * modifier.amount();
        for (AttributeModifier modifier : attribute.getModifiers())
            if (!modifier.id().equals(MODIFIER) && modifier.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL) value *= 1 + modifier.amount();
        return value;
    }

    private static void removeModifiers(LivingEntity actor) {
        for (Holder<Attribute> type : ATTRIBUTES) {
            AttributeInstance attribute = actor.getAttribute(type);
            if (attribute != null) attribute.removeModifier(MODIFIER);
        }
    }

    private static double finiteClamp(double value, double maximum) {
        return Double.isFinite(value) ? Math.max(0, Math.min(maximum, value)) : 0;
    }

    private static void message(LivingEntity actor, String text) {
        if (actor instanceof ServerPlayer player) player.displayClientMessage(Component.literal(text), false);
    }
}
