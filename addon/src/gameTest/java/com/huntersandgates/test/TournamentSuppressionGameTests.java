package com.huntersandgates.test;

import com.google.gson.JsonPrimitive;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.HumanPotential.Rank;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.tournament.TournamentSavedData;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentState;
import com.huntersandgates.tournament.TournamentSuppression;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.procedures.UseSkillOnKeyPressedProcedure;
import net.solocraft.procedures.ClassPassivesProcedure;
import net.solocraft.util.TemporaryStatBonusManager;

/** Native caps and restoration checks use the real SLR capability and modifier pipeline. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class TournamentSuppressionGameTests {
    private TournamentSuppressionGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 40,batch="class_job_tournamentsuppressiongametests_0a2eccd50bd7")
    public static void nativeCapsPreserveProgressionAndNeverRefillResources(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var actor = fixture.player;
            var nativeState = fixture.state();
            nativeState.Player = true;
            nativeState.Level = 1000;
            nativeState.Intelligence = 20_000;
            nativeState.Strength = 20_000;
            nativeState.Vitality = 20_000;
            nativeState.MP = 200_000;
            actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            actor.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1000);
            actor.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(.7);
            actor.getAttribute(Attributes.ARMOR).setBaseValue(40);
            actor.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(20);
            actor.setHealth(750);
            var foreign = ResourceLocation.fromNamespaceAndPath("huntersgates_test", "external_attack_buff");
            actor.getAttribute(Attributes.ATTACK_DAMAGE).addTransientModifier(new AttributeModifier(foreign, .5,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            UUID match = UUID.randomUUID();
            helper.assertTrue(TournamentSuppression.begin(actor, Rank.E, match), "Eligible player must enter E suppression");
            helper.assertTrue(actor.getMaxHealth() <= 40.001 && actor.getHealth() <= 40.001
                            && actor.getAttributeValue(Attributes.ATTACK_DAMAGE) <= 6.001
                            && actor.getAttributeValue(Attributes.MOVEMENT_SPEED) <= .12001
                            && actor.getArmorValue() <= 4 && actor.getAttributeValue(Attributes.ARMOR_TOUGHNESS) <= .001,
                    "Actual native attributes must obey the division, including preexisting external multipliers");
            helper.assertTrue(TemporaryStatBonusManager.effectiveIntelligence(actor) <= 5
                            && TemporaryStatBonusManager.effectiveStrength(actor) <= 5
                            && HunterMana.maximum(actor) <= 1000 && HunterMana.current(actor) <= 1000
                            && nativeState.Mana == HunterMana.maximum(actor),
                    "The native maximum, HUD cache, current mana and effective stats must obey the real API cap");
            helper.assertTrue(nativeState.Intelligence == 20_000 && nativeState.Strength == 20_000
                            && nativeState.Level == 1000 && nativeState.Player,
                    "Suppression cannot rewrite permanent progression or System access");
            actor.setHealth(7);
            nativeState.MP = 123;
            helper.assertTrue(TournamentSuppression.begin(actor, Rank.E, match), "Reapplying the same lease is idempotent");
            helper.assertTrue(actor.getHealth() == 7 && nativeState.MP == 123, "Repeated admission cannot heal or refill mana");
            TournamentSuppression.end(actor);
            helper.assertTrue(actor.getHealth() == 7 && nativeState.MP == 123
                            && actor.getMaxHealth() == 1000 && TemporaryStatBonusManager.effectiveIntelligence(actor) == 20_000
                            && nativeState.Mana == HunterMana.maximum(actor) && nativeState.Mana > 1000,
                    "Leaving restores native maxima, HUD cache and effective stats while retaining spent resources");
            helper.assertTrue(actor.getAttribute(Attributes.ATTACK_DAMAGE).getModifier(foreign) != null,
                    "Cleanup must preserve another source's attribute modifier");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40,batch="class_job_tournamentsuppressiongametests_f03785a3ac1c")
    public static void malformedAndSavedLeasesCleanUpWithoutRestoringResources(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var actor = fixture.player;
            fixture.state().MP = 25;
            actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
            actor.setHealth(15);
            helper.assertTrue(TournamentSuppression.begin(actor, Rank.E, UUID.randomUUID()), "Fixture lease must start");
            CompoundTag saved = actor.getPersistentData().getCompound(TournamentSuppression.MARKER).copy();
            helper.assertTrue(saved.hasUUID("match") && saved.getString("cap").equals("E"),
                    "Match identity and cap must survive NBT serialization");
            saved.putString("cap", "NOT_A_DIVISION");
            actor.getPersistentData().put(TournamentSuppression.MARKER, saved);
            helper.assertTrue(!TournamentSuppression.limited(actor), "Corrupt rank markers cannot grant an active lease");
            TournamentSuppression.cleanupStale(actor);
            helper.assertTrue(!actor.getPersistentData().contains(TournamentSuppression.MARKER)
                            && actor.getMaxHealth() == 200 && actor.getHealth() == 15 && fixture.state().MP == 25,
                    "Interrupted or corrupt matches remove only owned limits, with no resource restoration");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40,batch="class_job_tournamentsuppressiongametests_9fef761a1300")
    public static void aSecondMatchCannotReplaceAnActiveSuppressionLease(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            UUID original = UUID.randomUUID();
            helper.assertTrue(TournamentSuppression.begin(fixture.player, Rank.E, original), "First match starts");
            helper.assertTrue(!TournamentSuppression.begin(fixture.player, Rank.S, UUID.randomUUID())
                            && !TournamentSuppression.begin(fixture.player, Rank.S, original)
                            && original.equals(TournamentSuppression.matchId(fixture.player))
                            && TournamentSuppression.cap(fixture.player) == Rank.E,
                    "A concurrent match or cap change cannot loosen an active lease");
            TournamentSuppression.end(fixture.player);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40,batch="class_job_tournamentsuppressiongametests_db3727302e7e")
    public static void equipmentAndEnchantmentsFailClosedAboveDivision(GameTestHelper helper) {
        var iron = new ItemStack(Items.IRON_SWORD);
        helper.assertTrue(!TournamentSuppression.itemIssue(iron, EquipmentSlot.MAINHAND, Rank.E).isEmpty()
                        && TournamentSuppression.itemIssue(iron, EquipmentSlot.MAINHAND, Rank.D).isEmpty(),
                "Material gates distinguish E and D equipment");
        var sharpness = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SHARPNESS);
        iron.enchant(sharpness, 5);
        helper.assertTrue(!TournamentSuppression.itemIssue(iron, EquipmentSlot.MAINHAND, Rank.D).isEmpty(),
                "Low-rank material cannot carry a higher-rank enchantment into the division");
        var poisoned = new ItemStack(Items.WOODEN_SWORD);
        poisoned.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder().add(Attributes.ATTACK_DAMAGE,
                new AttributeModifier(ResourceLocation.fromNamespaceAndPath("huntersgates_test", "forged_damage"), 9000,
                        AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND).build());
        helper.assertTrue(!TournamentSuppression.itemIssue(poisoned, EquipmentSlot.MAINHAND, Rank.E).isEmpty(),
                "An approved base item with excessive component attributes is still denied");
        helper.assertTrue(!TournamentSuppression.itemIssue(new ItemStack(Items.END_CRYSTAL), EquipmentSlot.MAINHAND, Rank.X).isEmpty()
                        && !TournamentSuppression.itemIssue(new ItemStack(Items.POTION), EquipmentSlot.OFFHAND, Rank.X).isEmpty(),
                "Unreviewed consumables and destructive items are not admitted by namespace");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40,batch="class_job_tournamentsuppressiongametests_cb6ab6c5b75d")
    public static void pinnedEpicFightAndWomWeaponsKeepNativeEquipment(GameTestHelper helper) {
        for (Rank rank : new Rank[]{Rank.E, Rank.D, Rank.C, Rank.B, Rank.A, Rank.S}) {
            String id = "sololeveling:" + rank.name().toLowerCase(java.util.Locale.ROOT) + "_tier_sword";
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
            helper.assertTrue(item != Items.AIR, "The pinned native rank sword must be registered: " + id);
            String reason = TournamentSuppression.itemIssue(new ItemStack(item), EquipmentSlot.MAINHAND, rank);
            helper.assertTrue(reason.isEmpty(), "A native rank sword retains its actual item in its division: " + id + ": " + reason);
            if (rank != Rank.E) helper.assertTrue(!TournamentSuppression.itemIssue(new ItemStack(item),
                            EquipmentSlot.MAINHAND, Rank.values()[rank.ordinal() - 1]).isEmpty(),
                    "The native weapon's declared rank still prevents entering a lower division: " + id);
        }
        for (String id : new String[]{"epicfight:iron_spear", "wom:iron_staff", "wom:agony", "wom:moonless"}) {
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
            if (item == Items.AIR) continue; // WoM is optional in the minimal native API run.
            ItemStack stack = new ItemStack(item);
            String reason = TournamentSuppression.itemIssue(stack, EquipmentSlot.MAINHAND, Rank.S);
            helper.assertTrue(reason.isEmpty(), "Reviewed pinned moveset must remain usable: " + id + ": " + reason);
            helper.assertTrue(stack.getItem() == item, "Eligibility must not replace native weapon identity or moveset");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40,batch="class_job_tournamentsuppressiongametests_665cfd1efe7b")
    public static void authorityAndUnsafeDirectOperationsAreDenied(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var actor = fixture.player;
            fixture.state().Player = true;
            fixture.state().Level = 1000;
            PowerProfiles.ensureAwakening(actor);
            helper.assertTrue(TournamentSuppression.begin(actor, Rank.E, UUID.randomUUID()), "Suppression starts");
            var starter = PowerCatalog.get().abilities().get("reinforcement_1");
            var authority = PowerCatalog.get().abilities().values().stream().filter(a -> a.tier().equals("authority")).findFirst().orElseThrow();
            helper.assertTrue(TournamentSuppression.allowsAbility(actor, starter)
                            && !TournamentSuppression.allowsAbility(actor, PowerCatalog.get().abilities().get("super_strength_1"))
                            && !TournamentSuppression.allowsAbility(actor, authority)
                            && !PowerCombat.canUseAbility(actor, authority.id()),
                    "A God-level player retains Body Reinforcement, while Seismic Blow's radius five exceeds E's unchanged radius four and Authority remains denied");
            var forged = new PowerCatalog.Step(PowerCatalog.Operator.PROJECTILE,
                    Map.of("damage", new JsonPrimitive(1024), "count", new JsonPrimitive(16)));
            helper.assertTrue(!PowerCombat.canUseStep(actor, starter.id(), forged),
                    "A forged high-power step cannot borrow a starter ability's authorization");
            for (var type : new PowerCatalog.Operator[]{PowerCatalog.Operator.REVIVE, PowerCatalog.Operator.PHASE,
                    PowerCatalog.Operator.PORTAL, PowerCatalog.Operator.ANCHOR, PowerCatalog.Operator.EXTENSION})
                helper.assertTrue(!TournamentSuppression.allowsStep(actor, new PowerCatalog.Step(type, Map.of())),
                        "Nonlethal arena boundaries deny " + type);
            var grouped = new PowerCatalog.Step(PowerCatalog.Operator.BEAM,
                    Map.of("node_count", new JsonPrimitive(4)));
            helper.assertTrue(!TournamentSuppression.allowsStep(actor, grouped)
                            && !PowerCombat.constructBudget(actor, 4)
                            && PowerCombat.constructBudget(actor, 3),
                    "A grouped source cannot exceed the actual E-division construct allowance");
            helper.assertTrue(PowerEngine.damage(actor, 1000) <= 6
                            && TournamentSuppression.limitDamage(actor, Float.POSITIVE_INFINITY) == 0,
                    "Native-stat damage and malformed damage remain bounded");
            TournamentSuppression.end(actor);
            helper.assertTrue(TournamentSuppression.allowsAbility(actor, authority), "Tournament policy ends immediately with the lease");
        }
        helper.succeed();
    }

    @GameTest(template = "formation_arena", setupTicks = 4, timeoutTicks = 60,batch="class_job_tournamentsuppressiongametests_49e087ef7f03")
    public static void newSansExtensionsAndManualReactionsRespectExistingTournamentApproval(GameTestHelper helper) {
        try (var fixture = FormationGameTests.prepare(helper, com.huntersandgates.policy.PowerMastery.MASTER)) {
            var actor = fixture.player;
            fixture.state().Level = 100; fixture.state().prevLevel = 100;
            PowerProfiles.ensureAwakening(actor);
            var ability = PowerCatalog.get().abilities().get("sans_bone_platform");
            helper.assertTrue(ability != null && NativeHunterAccess.hasLearned(actor, ability.name())
                            && com.huntersandgates.platform.PowerEvolution.canUse(actor, ability)
                            && com.huntersandgates.families.sans.SansPassiveRules.qualified(actor, 50,
                                com.huntersandgates.policy.PowerMastery.ADVANCED),
                    "The native actor owns and qualifies for the new technique and reactions before the bout");
            helper.assertTrue(com.huntersandgates.families.sans.SansReactionPreferences.set(actor, "reversal", true),
                    "The owner explicitly enabled Reversal before entry");
            var combat = yesman.epicfight.world.capabilities.EpicFightCapabilities.getServerPlayerPatch(actor);
            helper.assertTrue(combat != null, "The real native stamina owner exists");
            helper.assertTrue(TournamentSuppression.begin(actor, Rank.E, UUID.randomUUID()), "Clean Sans entrant is admitted");
            double mana = HunterMana.current(actor); float stamina = combat.getStamina();
            var position = actor.position();
            var commits = new ArrayList<com.huntersandgates.power.NativeCastCommits.Receipt>();
            try (var watcher = com.huntersandgates.power.NativeCastCommits.observe(actor, 20, commits::add).orElseThrow()) {
                helper.assertTrue(HunterAbilityRegistry.byName(ability.name()).isPresent(), "The actual new root is registered");
                HunterAbilityRegistry.cast(actor, ability.name());
                helper.assertTrue(!com.huntersandgates.families.sans.SansNativeEvade.requestReflex(actor)
                                && !com.huntersandgates.families.sans.SansSpatialReversal.requestReversal(actor),
                        "Direct manual inputs cannot bypass the existing tournament operator approvals");
            }
            helper.assertTrue(commits.isEmpty() && HunterMana.current(actor) == mana && combat.getStamina() == stamina
                            && actor.position().equals(position)
                            && !AbilityCooldowns.isOnCooldown(actor, "huntersgates", ability.id())
                            && !AbilityCooldowns.isOnCooldown(actor, "huntersgates", com.huntersandgates.families.sans.SansNativeEvade.ROOT)
                            && !AbilityCooldowns.isOnCooldown(actor, "huntersgates", com.huntersandgates.families.sans.SansSpatialReversal.REVERSAL),
                    "Rejected extensions and reaction inputs create no receipt, cost, movement or recovery clock");
            helper.assertTrue(!com.huntersandgates.families.sans.SansPassiveRules.awakened(actor)
                            && !TournamentSuppression.allowsAbility(actor, ability)
                            && !TournamentSuppression.allowsAbility(actor, PowerCatalog.get().abilities().get("gaster_blaster")),
                    "The low division suppresses unreviewed extensions, Expert techniques and slot-free passives");
            helper.assertTrue(TournamentSuppression.allowsAbility(actor,PowerCatalog.get().abilities().get("bone_barrage"))
                            && TournamentSuppression.allowsAbility(actor,PowerCatalog.get().abilities().get("reinforcement_1"))
                            && !TournamentSuppression.allowsAbility(actor,PowerCatalog.get().abilities().get("super_strength_1")),
                    "Existing Beginner projectiles and Body Reinforcement retain approval; even a native class starter must fit the division's original geometry limits");
            TournamentSuppression.end(actor);
            helper.assertTrue(com.huntersandgates.families.sans.SansPassiveRules.qualified(actor, 50,
                                com.huntersandgates.policy.PowerMastery.ADVANCED)
                            && NativeHunterAccess.hasLearned(actor, ability.name())
                            && TournamentSuppression.allowsAbility(actor, ability),
                    "Leaving restores ordinary qualification without relearning or replacing progression");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40,batch="class_job_tournamentsuppressiongametests_2d4daa68d32a")
    public static void unreviewedNativeCallbacksAreBlockedBeforeCostsAndResumeAfterTheBout(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var actor = fixture.player;
            String skill = HuntersGatesTestMod.CONTRACT_NAME;
            helper.assertTrue(NativeHunterAccess.learn(actor, skill), "The real native registry skill must be learned");
            fixture.state().MP = HunterMana.maximum(actor);
            fixture.state().PselectedPower = skill;
            helper.assertTrue(TournamentSuppression.begin(actor, Rank.E, UUID.randomUUID()), "Clean entrant is admitted");
            double before = HunterMana.current(actor);
            UseSkillOnKeyPressedProcedure.execute(actor.level(), actor.getX(), actor.getY(), actor.getZ(), actor);
            helper.assertTrue(!HunterAbilityRegistry.cast(actor, skill)
                            && actor.getPersistentData().getInt(HuntersGatesTestMod.EXECUTIONS) == 0
                            && HunterMana.current(actor) == before
                            && !AbilityCooldowns.isOnCooldown(actor, HuntersGatesTestMod.MOD_ID, HuntersGatesTestMod.CONTRACT_PATH),
                    "Both native dispatch and direct API calls must reject unreviewed effects before execution, mana or cooldown");
            TournamentSuppression.end(actor);
            int nativeCost = HunterMana.cost(actor, AbilityCost.LOW);
            helper.assertTrue(nativeCost > 0 && HunterAbilityRegistry.cast(actor, skill)
                            && actor.getPersistentData().getInt(HuntersGatesTestMod.EXECUTIONS) == 1
                            && Math.abs(HunterMana.current(actor) - (before - nativeCost)) < .0001
                            && AbilityCooldowns.isOnCooldown(actor, HuntersGatesTestMod.MOD_ID, HuntersGatesTestMod.CONTRACT_PATH),
                    "Ending the bout restores the actual native callback, mana charge and cooldown behavior");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100,batch="class_job_tournamentsuppressiongametests_7e24fe670e7d")
    public static void nativeFighterEquipmentPassivesPermitEntryWithoutAdmittingPrecastBuffs(GameTestHelper helper) {
        var fixture = TestHunters.awakened(helper);
        var actor = fixture.player;
        actor.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_SWORD));
        actor.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        helper.onEachTick(() -> {
            // Execute the actual native producer on its natural cadence; do not
            // forge the admitted effects or change the world's clock for this test.
            if (helper.getLevel().getGameTime() % 60 != 0) return;
            try {
                ClassPassivesProcedure.execute(helper.getLevel(), actor);
                var strength = actor.getEffect(MobEffects.DAMAGE_BOOST);
                var resistance = actor.getEffect(MobEffects.DAMAGE_RESISTANCE);
                helper.assertTrue(strength != null && resistance != null
                                && strength.getDuration() == 60 && resistance.getDuration() == 60
                                && strength.getAmplifier() == 0 && resistance.getAmplifier() == 0
                                && !strength.isAmbient() && !strength.isVisible() && !strength.showIcon()
                                && !resistance.isAmbient() && !resistance.isVisible() && !resistance.showIcon(),
                        "The pinned native Fighter procedure supplies the exact hidden sword and shield passives");
                helper.assertTrue(TournamentSuppression.equipmentIssue(actor, Rank.E).isEmpty()
                                && TournamentSuppression.begin(actor, Rank.E, UUID.randomUUID()),
                        "A genuine Fighter with an approved sword and shield can enter with its native bounded passives");
                helper.assertTrue(actor.getAttributeValue(Attributes.ATTACK_DAMAGE) <= 6.001
                                && TournamentSuppression.allowsEffect(actor, strength)
                                && TournamentSuppression.allowsEffect(actor, resistance),
                        "The admitted passives remain inside the division's existing effect and damage limits");
                TournamentSuppression.end(actor);
                helper.assertTrue(!actor.hasEffect(MobEffects.DAMAGE_BOOST) && !actor.hasEffect(MobEffects.DAMAGE_RESISTANCE),
                        "Ordinary bout cleanup still removes both native combat effects");

                for (var forbidden : List.of(
                        new MobEffectInstance(MobEffects.DAMAGE_BOOST, 60, 1, false, false),
                        new MobEffectInstance(MobEffects.DAMAGE_BOOST, 61, 0, false, false),
                        new MobEffectInstance(MobEffects.DAMAGE_BOOST, 60, 0),
                        new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 1, false, false),
                        new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 61, 0, false, false),
                        new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 0),
                        new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 0, false, false),
                        new MobEffectInstance(MobEffects.DAMAGE_BOOST, 60, 0, true, false),
                        new MobEffectInstance(MobEffects.DAMAGE_BOOST, 60, 0, false, false, true),
                        new MobEffectInstance(MobEffects.DAMAGE_BOOST, -1, 0, false, false))) {
                    actor.addEffect(forbidden);
                    helper.assertTrue(!TournamentSuppression.equipmentIssue(actor, Rank.E).isEmpty()
                                    && !TournamentSuppression.begin(actor, Rank.E, UUID.randomUUID()),
                            "Stronger, longer, infinite, visible or differently flagged buffs cannot use the passive exception");
                    actor.removeEffect(forbidden.getEffect());
                }

                helper.assertTrue(HunterClassRegistry.assign(actor, HunterClassRegistry.TANKER), "Native class changes for mismatch check");
                actor.addEffect(new MobEffectInstance(strength));
                helper.assertTrue(!TournamentSuppression.equipmentIssue(actor, Rank.E).isEmpty(),
                        "Matching effect flags and gear cannot substitute for the actual native Fighter class");
                actor.removeEffect(MobEffects.DAMAGE_BOOST);
                helper.assertTrue(HunterClassRegistry.assign(actor, HunterClassRegistry.FIGHTER), "Restore the actual native Fighter class");
                actor.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_AXE));
                actor.addEffect(new MobEffectInstance(strength));
                helper.assertTrue(!TournamentSuppression.equipmentIssue(actor, Rank.E).isEmpty(),
                        "An otherwise reviewed weapon must still meet the native mainhand sword-tag condition");
                actor.removeEffect(MobEffects.DAMAGE_BOOST);
                actor.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_SWORD));
                actor.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                actor.addEffect(new MobEffectInstance(resistance));
                helper.assertTrue(!TournamentSuppression.equipmentIssue(actor, Rank.E).isEmpty(),
                        "The shield passive requires an actual reviewed shield in the offhand");
                actor.removeEffect(MobEffects.DAMAGE_RESISTANCE);
                var unreviewed = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("sololeveling", "dragon_shortsword"));
                helper.assertTrue(unreviewed != Items.AIR, "Pinned unreviewed native sword exists");
                actor.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(unreviewed));
                ClassPassivesProcedure.execute(helper.getLevel(), actor);
                helper.assertTrue(actor.hasEffect(MobEffects.DAMAGE_BOOST)
                                && !TournamentSuppression.equipmentIssue(actor, Rank.E).isEmpty()
                                && !TournamentSuppression.begin(actor, Rank.E, UUID.randomUUID()),
                        "A real native passive never makes an unreviewed tagged sword eligible");
                helper.succeed();
            } finally {
                try { TournamentSuppression.end(actor); }
                finally { fixture.close(); }
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40,batch="class_job_tournamentsuppressiongametests_2ee7fde72874")
    public static void suppressionRejectsPrecastEffectsAndCleansOwnedEffects(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var actor = fixture.player;
            actor.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 4));
            helper.assertTrue(!TournamentSuppression.begin(actor, Rank.E, UUID.randomUUID())
                            && actor.hasEffect(MobEffects.DAMAGE_RESISTANCE),
                    "An unbounded preexisting potion is rejected rather than erased as if owned by the tournament");
            actor.removeEffect(MobEffects.DAMAGE_RESISTANCE);
            PowerProfiles.ensureAwakening(actor);
            helper.assertTrue(TournamentSuppression.begin(actor, Rank.S, UUID.randomUUID()), "Clean entrant can start");
            var mantle = PowerCatalog.get().abilities().get("super_strength_2");
            actor.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.END_CRYSTAL));
            helper.assertTrue(!PowerEngine.execute(actor, mantle)
                            && !TournamentSuppression.allowsStep(actor, mantle.steps().getFirst())
                            && PowerRuntime.activeCount(actor) == 0,
                    "A gear swap must block buffs and direct operations before the next enforcement tick");
            actor.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            helper.assertTrue(PowerEngine.execute(actor, mantle), "Native starter buff can be cast inside its allowed division");
            helper.assertTrue(PowerCombat.castSession(actor) != null, "Cast created a tracked session");
            TournamentSuppression.end(actor);
            helper.assertTrue(actor.getAttribute(Attributes.ATTACK_DAMAGE).getModifier(
                            ResourceLocation.fromNamespaceAndPath("huntersgates", "super_strength_2")) == null
                            && actor.getAttribute(Attributes.KNOCKBACK_RESISTANCE).getModifier(
                            ResourceLocation.fromNamespaceAndPath("huntersgates", "super_strength_2")) == null
                            && PowerRuntime.activeCount(actor) == 0,
                    "Finishing removes the cast session's lingering power effects");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40,batch="class_job_tournamentsuppressiongametests_050e6c93ad43")
    public static void endingSuppressionClearsNativeCombatEffectsAndPreservesPrematchUtilities(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var actor = fixture.player;
            actor.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400));
            actor.addEffect(new MobEffectInstance(MobEffects.GLOWING, 400));
            actor.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 400));
            helper.assertTrue(TournamentSuppression.begin(actor, Rank.E, UUID.randomUUID()),
                    "The three benign prematch utilities do not prevent entry");
            helper.assertTrue(actor.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 0))
                            && actor.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 180, 0))
                            && PowerRuntime.activeCount(actor) == 0,
                    "Native-style control and defense effects apply directly without an addon power lease");
            TournamentSuppression.end(actor);
            helper.assertTrue(!actor.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && !actor.hasEffect(MobEffects.DAMAGE_RESISTANCE)
                            && actor.hasEffect(MobEffects.NIGHT_VISION) && actor.hasEffect(MobEffects.GLOWING)
                            && actor.hasEffect(MobEffects.WATER_BREATHING),
                    "Bout cleanup removes direct native combat effects while retaining all admitted prematch utilities");
            actor.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 0));
            actor.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 180, 0));
            TournamentSuppression.end(actor);
            helper.assertTrue(actor.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && actor.hasEffect(MobEffects.DAMAGE_RESISTANCE),
                    "Cleanup without a tournament-owned marker leaves ordinary world effects untouched");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "huntersgates_tournament_potion", timeoutTicks = 40)
    public static void outsiderPotionsAndExistingCloudsCannotHealActiveTournamentVenues(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var server = level.getServer();
        var cacheField = TournamentService.class.getDeclaredField("DATA"); cacheField.setAccessible(true);
        @SuppressWarnings("unchecked") var cache = (Map<MinecraftServer, TournamentSavedData>) cacheField.get(null);
        TournamentSavedData previous = cache.get(server);
        var state = new TournamentState(); cache.put(server, new TournamentSavedData(state));
        var entities = new ArrayList<Entity>();
        try {
            var position = helper.absolutePos(new BlockPos(2, 2, 2));
            var target = EntityType.SHEEP.create(level);
            var opponent = EntityType.SHEEP.create(level);
            var outsider = EntityType.SHEEP.create(level);
            helper.assertTrue(target != null && opponent != null && outsider != null, "Native living fixtures must exist");
            for (var actor : new net.minecraft.world.entity.animal.Sheep[]{target, opponent, outsider}) {
                actor.setNoAi(true); actor.setNoGravity(true); entities.add(actor);
            }
            target.setPos(position.getX() + .5, position.getY(), position.getZ() + .5);
            opponent.setPos(target.getX() + 3, target.getY(), target.getZ());
            outsider.setPos(target.getX(), target.getY() + 20, target.getZ());
            helper.assertTrue(level.addFreshEntity(target) && level.addFreshEntity(opponent) && level.addFreshEntity(outsider),
                    "Potion targets and the outside owner must be real level entities");
            target.setHealth(4);
            var controlPotion = healingSplash(helper, outsider, target); entities.add(controlPotion);
            level.tickNonPassenger(controlPotion);
            helper.assertTrue(controlPotion.isRemoved() && target.getHealth() > 4,
                    "A real outsider-owned instant-heal splash must heal before the venue opens");
            target.setHealth(4);
            var controlCloud = healingCloud(helper, outsider, target); entities.add(controlCloud);
            level.tickNonPassenger(controlCloud);
            helper.assertTrue(!controlCloud.isRemoved() && target.getHealth() > 4,
                    "A real instant-heal cloud must pulse before the venue opens");
            controlCloud.discard(); target.setHealth(4);
            var existingCloud = healingCloud(helper, outsider, target); entities.add(existingCloud);

            var arena = new TournamentState.Arena(level.dimension().location().toString(),
                    position.getX(), position.getY() - 1, position.getZ(), 8);
            var rules = new TournamentState.Rules(TournamentState.Kind.TRAINING, TournamentState.Division.OPEN_SUPPRESSED,
                    TournamentState.Format.INDIVIDUAL, Rank.E, 0, 2, 100, 20);
            UUID event = UUID.randomUUID();
            helper.assertTrue(state.registerArena(new TournamentState.ArenaSite(UUID.randomUUID(), "Potion boundary fixture", arena))
                            && state.create(event, "Potion boundary fixture", rules, arena, 1, 1, 0) != null,
                    "The isolated boundary fixture must open a real active venue");
            for (var entrant : new LivingEntity[]{target, opponent})
                helper.assertTrue(state.enroll(event, new TournamentState.Entrant(entrant.getUUID(), false,
                                "Boundary entrant", 0, null, Rank.E, Rank.E, true, true)), "Boundary entrants must enroll");
            helper.assertTrue(state.start(event, 1) && TournamentSuppression.begin(target, Rank.E, state.activeMatch(event).id())
                            && TournamentService.protectedEntity(target) && !TournamentService.protectedEntity(outsider),
                    "The target is suppressed inside the active venue while the potion owner remains outside");

            var blockedPotion = healingSplash(helper, outsider, target); entities.add(blockedPotion);
            level.tickNonPassenger(blockedPotion);
            helper.assertTrue(blockedPotion.isRemoved() && target.getHealth() == 4,
                    "Impact interception must discard the splash before native instant healing bypasses the damage pipeline");
            level.tickNonPassenger(existingCloud);
            helper.assertTrue(existingCloud.isRemoved() && target.getHealth() == 4,
                    "The cloud created before registration must be discarded before its next native healing pulse");
            outsider.setHealth(4);
            var outsideCloud = healingCloud(helper, outsider, outsider); entities.add(outsideCloud);
            level.tickNonPassenger(outsideCloud);
            helper.assertTrue(!outsideCloud.isRemoved() && outsider.getHealth() > 4,
                    "Ordinary clouds outside the protected volume retain their native healing behavior");
            target.heal(1);
            helper.assertTrue(target.getHealth() == 5,
                    "The narrow potion boundary must not blanket-cancel legitimate native healing inside the venue");
        } finally {
            for (var entity : entities) {
                if (entity instanceof LivingEntity living) TournamentSuppression.end(living);
                entity.discard();
            }
            if (previous == null) cache.remove(server); else cache.put(server, previous);
        }
        helper.succeed();
    }

    private static ThrownPotion healingSplash(GameTestHelper helper, LivingEntity owner, LivingEntity target) {
        var potion = new ThrownPotion(helper.getLevel(), target.getX() - .9, target.getY() + .65, target.getZ());
        potion.setOwner(owner); potion.setNoGravity(true); potion.setDeltaMovement(.8, 0, 0);
        var item = new ItemStack(Items.SPLASH_POTION); item.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.HEALING));
        potion.setItem(item);
        helper.assertTrue(helper.getLevel().addFreshEntity(potion), "The native splash projectile must enter the level");
        return potion;
    }

    private static AreaEffectCloud healingCloud(GameTestHelper helper, LivingEntity owner, LivingEntity target) {
        var cloud = new AreaEffectCloud(helper.getLevel(), target.getX(), target.getY(), target.getZ());
        cloud.setOwner(owner); cloud.setRadius(3); cloud.setWaitTime(0); cloud.setDuration(1000);
        cloud.setPotionContents(new PotionContents(Potions.HEALING)); cloud.tickCount = 4;
        helper.assertTrue(helper.getLevel().addFreshEntity(cloud), "The native healing cloud must enter the level");
        return cloud;
    }

    @GameTest(template = "empty", timeoutTicks = 40,batch="class_job_tournamentsuppressiongametests_a19d84d17d48")
    public static void enormousBaseValuesAndResourceRegenerationStayWithinCaps(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var actor = fixture.player;
            actor.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1_000_000);
            helper.assertTrue(TournamentSuppression.begin(actor, Rank.D, UUID.randomUUID()), "Lease starts with extreme native base stats");
            helper.assertTrue(actor.getAttributeValue(Attributes.ATTACK_DAMAGE) <= 9.001,
                    "Suppression must use the raw modifier pipeline rather than vanilla's already-clamped value");
            fixture.state().MP = 1_000_000;
            actor.setAbsorptionAmount(100);
            actor.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(10);
            TournamentSuppression.maintain(actor);
            helper.assertTrue(fixture.state().MP <= 1500 && actor.getAbsorptionAmount() <= 2
                            && actor.getAttributeValue(Attributes.MOVEMENT_SPEED) <= .14001,
                    "Recalculation and mana restoration from another mod cannot exceed the active cap");
            helper.assertTrue(!TournamentSuppression.allowSummons(actor, 2), "D division denies a second simultaneous summon");
            TournamentSuppression.end(actor);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40,batch="class_job_tournamentsuppressiongametests_552670c06fac")
    public static void temporarySummonsInheritTheSameHealthAndPopulationLimits(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var owner = fixture.player;
            var position = helper.absolutePos(new BlockPos(3, 2, 2));
            owner.setPos(position.getX() + .5, position.getY(), position.getZ() + .5);
            owner.setYRot(0);
            owner.setNoGravity(true);
            helper.getLevel().addNewPlayer(owner);
            fixture.qualifyJob(helper, com.huntersandgates.monarch.MonarchTechniques.CREATION_MANIFESTATION);
            PowerProfiles.ensureAwakening(owner);
            UUID match = UUID.randomUUID();
            helper.assertTrue(TournamentSuppression.begin(owner, Rank.E, match), "Owner receives E limits");
            var spawn = owner.position().add(0, 0, 2);
            helper.assertTrue(PowerCombat.isLoadedAndUnobstructed(helper.getLevel(), owner,
                            new AABB(spawn.subtract(.7, 0, .7), spawn.add(.7, 2.8, .7))),
                    "Fixture must provide the real summon with a loaded, unobstructed volume");
            helper.assertTrue(PowerEngine.execute(owner, PowerCatalog.get().abilities().get("creation_1")),
                    "The real admitted creation technique must spawn its native summon");
            var summons = helper.getLevel().getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(16),
                    entity -> owner.getUUID().toString().equals(entity.getPersistentData().getString("huntersgates_summoner")));
            helper.assertTrue(summons.size() == 1, "Exactly one owned native summon enters the level");
            var summon = summons.getFirst();
            helper.assertTrue(summon.getMaxHealth() <= 40.001 && summon.getHealth() <= 40.001
                            && match.equals(TournamentSuppression.matchId(summon))
                            && TournamentSuppression.summonMovement(owner, .18) <= .12001,
                    "Summoned native defenses and manual summon movement obey their owner's division");
            helper.assertTrue(!TournamentSuppression.allowSummons(owner, 1), "A live E summon consumes the entire population allowance");
            TournamentSuppression.end(owner);
            helper.assertTrue(summon.isRemoved(), "The same end-of-bout cleanup must discard the owned summon");
        }
        helper.succeed();
    }
}
