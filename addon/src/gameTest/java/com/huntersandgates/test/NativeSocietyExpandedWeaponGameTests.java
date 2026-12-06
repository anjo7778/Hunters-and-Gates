package com.huntersandgates.test;

import com.huntersandgates.equipment.BattleAxeContent;
import com.huntersandgates.equipment.BluntWeaponContent;
import com.huntersandgates.equipment.KatanaContent;
import com.huntersandgates.equipment.PolearmContent;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.combat.HunterSkillLibrary;
import com.nexshey.huntersociety.equipment.HunterEquipmentManager;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.fml.loading.FMLPaths;
import net.solocraft.entity.HunterEntity;

/** Separate paid-item native branch coverage and natural AI observations.
 * Production ownership must automatically select the actual paid lot. Natural
 * AI gets its original 700-tick maximum, and must issue a real damaging roll.
 * Dedicated controlled cases cover both native outcomes for every item/role.
 * No test implementation deals damage or replaces a native return.
 * Native SLHS skills do not consume weapon durability, so these cases prove
 * preservation of pre-existing wear, not invented per-hit durability costs. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyExpandedWeaponGameTests {
    @GameTest(template = "empty", batch = "native_axe_fighter_d", timeoutTicks = 800)
    public static void nativeFighterUsesPaidWornBattleaxeWithoutReplacingItsCustody(GameTestHelper helper) {
        run(helper, "argentite_battleaxe", "Fighter");
    }

    @GameTest(template = "empty", batch = "native_axe_fighter_x", timeoutTicks = 800)
    public static void nativeFighterUsesPaidWornXGradeBattleaxeWithoutRankGrant(GameTestHelper helper) {
        run(helper, "primordium_worldsplitter", "Fighter");
    }

    @GameTest(template = "empty", batch = "native_axe_tanker_d", timeoutTicks = 800)
    public static void nativeTankerUsesPaidWornBattleaxeWithoutReplacingItsCustody(GameTestHelper helper) {
        run(helper, "argentite_battleaxe", "Tanker");
    }

    @GameTest(template = "empty", batch = "native_axe_tanker_x", timeoutTicks = 800)
    public static void nativeTankerUsesPaidWornXGradeBattleaxeWithoutRankGrant(GameTestHelper helper) {
        run(helper, "primordium_worldsplitter", "Tanker");
    }

    @GameTest(template = "empty", batch = "native_axe_roles", timeoutTicks = 80)
    public static void paidExpandedMeleeOwnershipPreservesUnsupportedNativeLoadouts(GameTestHelper helper) {
        NativeSocietyEncounterGameTests.prepareNativeBridge(helper);
        try (var f = new NativeSocietyCommerceGameTests.Fixture(helper);
             var seller = TestHunters.unawakened(helper)) {
            for (String itemId : List.of("primordium_worldsplitter", "primordium_skyspike", "primordium_heavens_edge", "primordium_earthshaker")) {
              for (String kind : List.of("Mage", "Healer", "Ranger", "Assassin", "canonical", "offhand", "wrong_style", "unassigned")) {
                var profile = f.hunter("Restricted melee " + kind, 1000,
                        List.of("Mage", "Healer", "Ranger", "Assassin").contains(kind) ? kind : "Fighter");
                HunterEquipmentManager.ensureLoadout(profile);
                if (kind.equals("canonical")) profile.canonical = true;
                if (kind.equals("offhand")) profile.offWeaponId = "minecraft:iron_sword";
                if (kind.equals("wrong_style")) profile.weaponStyle = "UNARMED";
                if (kind.equals("unassigned")) profile.weaponLoadoutAssigned = false;
                String main = profile.mainWeaponId, off = profile.offWeaponId, style = profile.weaponStyle;
                int originalLevel = profile.level;
                String originalRank = profile.rank;
                var original = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("huntersgates:" + itemId)));
                original.setDamageValue(137);
                CustomData.update(DataComponents.CUSTOM_DATA, original, tag -> tag.putString("serial", "restricted:" + itemId + ":" + kind));
                var lot = f.sellToNpc(seller, profile, original);
                helper.assertTrue(!lot.equipped && lot.status == CommerceState.LotStatus.STORED
                                && ItemStack.matches(original, ItemStack.parseOptional(f.server.registryAccess(), lot.stack))
                                && profile.mainWeaponId.equals(main) && profile.offWeaponId.equals(off) && profile.weaponStyle.equals(style)
                                && profile.level == originalLevel && profile.rank.equals(originalRank) && profile.marketGold == 980,
                        "Paid ownership preserves the original item and unsupported native loadout without granting rank: " + itemId + ":" + kind);
              }
            }
        }
        helper.succeed();
    }

    static void run(GameTestHelper helper, String itemId, String role) {
        run(helper, itemId, role, null);
    }

    static void runControlled(GameTestHelper helper, String itemId, String role, boolean expectedHit) {
        run(helper, itemId, role, expectedHit);
    }

    private static void run(GameTestHelper helper, String itemId, String role, Boolean expectedHit) {
        NativeSocietyEncounterGameTests.prepareNativeBridge(helper);
        var level = helper.getLevel();
        var f = new NativeSocietyCommerceGameTests.Fixture(helper);
        var seller = TestHunters.unawakened(helper);
        var observer = TestHunters.unawakened(helper);
        var target = EntityType.HUSK.create(level);
        String scenario = expectedHit == null ? "native_ai" : expectedHit ? "controlled_hit" : "controlled_miss";
        var receipt = new ContractReceipt(helper.testInfo.getTestName(), itemId, role, scenario);
        boolean[] closed = {false};
        @SuppressWarnings("unchecked")
        Consumer<LivingDamageEvent.Post>[] damageListener = new Consumer[]{null};
        Runnable close = () -> {
            if (closed[0]) return;
            closed[0] = true;
            if (damageListener[0] != null) NeoForge.EVENT_BUS.unregister(damageListener[0]);
            f.entities.forEach(NativeWeaponRollObservation::untrack);
            try {
                if (target != null) target.discard();
                f.close();
            } finally {
                level.removePlayerImmediately(observer.player, Entity.RemovalReason.DISCARDED);
                observer.close();
                seller.close();
            }
        };
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { close.run(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) {
                receipt.failed(info.getError());
                close.run();
            }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { close.run(); }
        });
        try {
            receipt.initialize();
            helper.assertTrue(target != null, "The real native hostile target exists");
            var original = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("huntersgates", itemId)));
            int nativeDamage = nativeMeleeDamage(itemId);
            helper.assertTrue(BattleAxeContent.isBattleAxe(original) || PolearmContent.isPolearm(original)
                            || KatanaContent.isKatana(original) || BluntWeaponContent.isBluntWeapon(original),
                    "The registered first-party item belongs to the exact ordinary native melee family under review");
            original.setDamageValue(137);
            original.set(DataComponents.CUSTOM_NAME, Component.literal("Paid worn " + itemId));
            CustomData.update(DataComponents.CUSTOM_DATA, original, tag -> tag.putString("serial", itemId + ":" + role));
            String identityPrefix = expectedHit == null ? "native_axe_compat:"
                    : "native_weapon_" + scenario + ":";
            var id = UUID.nameUUIDFromBytes((identityPrefix + itemId + ":" + role).getBytes(StandardCharsets.UTF_8));
            var profile = f.hunter(id, "Native axe compatibility", 1000, role, f.cycle);
            // A newly awakened level-one Tanker has only one or two native
            // skills, roughly 54% native accuracy, and long cooldowns. A few
            // intentional native misses are not a weapon compatibility result.
            // Configure an ordinary S-rank awakening, then actually train it
            // through the donor's XP API before purchasing any weapon. Keep
            // native accuracy, skill selection and the same observation bound.
            profile.rank = "S";
            profile.awakeningPower = 0;
            profile.powerCeiling = 0;
            profile.power = 0;
            HunterProgressionRules.ensureAwakeningPowerModel(profile);
            HunterProgressionRules.enforceNaturalRankFloor(profile);
            for (int training = 0; training < 100 && profile.level < HunterProgressionRules.MAX_HUNTER_LEVEL; training++)
                HunterProgressionRules.awardXp(profile, HunterProgressionRules.xpForNextLevel(profile.level));
            helper.assertTrue(profile.level == HunterProgressionRules.MAX_HUNTER_LEVEL
                            && profile.rank.equals("S") && profile.awakeningPower > 0
                            && profile.powerCeiling >= profile.awakeningPower
                            && HunterSkillLibrary.skillsFor(profile).size() >= 5,
                    "The fixture trains through native XP and receives the donor's real advanced class loadout before ownership");
            var authoredSkills = List.copyOf(HunterSkillLibrary.skillsFor(profile));
            // Preserve the native class's own single-hand style. No special
            // moveset, alternate class, attack implementation or mana is added.
            HunterEquipmentManager.ensureLoadout(profile);
            helper.assertTrue(profile.weaponStyle.equals(role.equals("Tanker") ? "HEAVY" : "MELEE")
                            && profile.offWeaponId.isBlank(),
                    "The donor assigns this role its normal single-hand melee style");
            int originalLevel = profile.level;
            String originalRank = profile.rank;
            long originalXp = profile.xp;
            long originalCeiling = profile.powerCeiling;
            var funds = new NativeWeaponFundsObservation(f, seller, profile, itemId, role);
            funds.observe("before_purchase", f.state);
            var lot = f.sellToNpc(seller, profile, original);
            funds.lot(lot.id);
            funds.observe("after_purchase", f.state);
            helper.assertTrue(profile.marketGold == 980 && seller.player.getMainHandItem().isEmpty(),
                    "The native transaction pays for one original weapon before any compatibility evidence");
            helper.assertTrue(lot.equipped && profile.mainWeaponId.equals(BuiltInRegistries.ITEM.getKey(original.getItem()).toString()),
                    "Ordinary paid ownership automatically selects the reviewed original through production role admission");
            var hunter = f.materialize(profile);
            funds.body(hunter);
            funds.observe("before_initial_native_draw", f.state);
            HunterEquipmentManager.setRaidReady(hunter, profile);
            funds.observe("after_initial_native_draw", f.state);
            helper.assertTrue(ItemStack.matches(original, hunter.getMainHandItem()),
                    "The actual native drawer uses the sole paid item with its full wear and component identity");

            observer.player.setNoGravity(true);
            observer.player.setPos(hunter.position().add(4, 0, 0));
            level.addNewPlayer(observer.player);
            profile.presenceAnchored = true;
            profile.presenceAmbient = false;
            profile.presenceGroupId = UUID.randomUUID();
            profile.presenceExpiresTick = 0;
            profile.presenceX = hunter.getX();
            profile.presenceY = hunter.getY();
            profile.presenceZ = hunter.getZ();
            profile.presenceLastSeenTick = level.getGameTime();
            HunterPresenceManager.reconcile(f.server, false);
            helper.assertTrue(hunter.isAlive() && !hunter.isRemoved()
                            && level.getEntity(hunter.getUUID()) == hunter && hunter.getUUID().equals(profile.presenceEntityId),
                    "Native reconciliation retains the same anchored equipment owner");

            long fixturePreparedTick = level.getGameTime();
            Runnable beginCombat = () -> {
                if (expectedHit != null) {
                    var actualModifier = hunter.getAttribute(Attributes.ATTACK_DAMAGE).getModifier(Item.BASE_ATTACK_DAMAGE_ID);
                    helper.assertTrue(level.getGameTime() - fixturePreparedTick == 2
                                    && ItemStack.matches(original, hunter.getMainHandItem())
                                    && actualModifier != null
                                    && Math.abs(actualModifier.amount() - (nativeDamage - 1)) <= .0001,
                            "Two ordinary setup ticks synchronize the original paid weapon through vanilla equipment updates");
                }
                target.setPos(hunter.position().add(0, 0, 2));
                target.setNoGravity(true);
                target.setNoAi(true);
                target.setTarget(hunter);
                target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
                target.setHealth(1000);
                target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                var controlled = expectedHit == null ? null : NativeSocietyWeaponContractGameTests.prepare(
                        helper, hunter, target, profile, expectedHit);
                helper.assertTrue(level.addFreshEntity(target), "The real hostile enters the entity-ticking level");
                hunter.setTarget(target);
                hunter.setYRot(0);
                hunter.setYHeadRot(0);
                long skillsBefore = profile.combatSkillsUsed;
                long started = level.getGameTime();
                funds.beginNativeTicks(started);
                int[] nativeHits = {0};
                float[] damage = {0};
                double[] attackAttribute = {0};
                var damageRows = new ArrayList<NativeDamageRow>();
                int[] omittedDamageRows = {0};
                var nativeRolls = NativeWeaponRollObservation.track(hunter, target);
                UUID originalActor = hunter.getUUID(), originalTarget = target.getUUID();
                receipt.observations(() -> {
                    var snapshot = nativeRolls.snapshot();
                    var facts = new LinkedHashMap<String, Object>();
                    long observedTick = level.getGameTime();
                    facts.put("started_tick", started);
                    facts.put("observed_tick", observedTick);
                    facts.put("elapsed_ticks", observedTick - started);
                    facts.put("observation_limit_ticks", expectedHit == null ? 700 : 0);
                    facts.put("expiry_policy", controlled == null
                            ? "Classify at the original elapsed-700 poll, including facts already observed on that tick; no later tick is admitted"
                            : "Same declared-tick synchronous native dispatch; no observation wait");
                    facts.put("actor_uuid", originalActor.toString());
                    facts.put("target_uuid", originalTarget.toString());
                    facts.put("native_rows", snapshot.rows());
                    facts.put("roll_attempts", nativeRolls.attempts);
                    facts.put("roll_hits", nativeRolls.hits);
                    facts.put("observation_faults", snapshot.faults());
                    facts.put("omitted_rows", snapshot.omitted());
                    facts.put("assessment", snapshot.assess(originalActor, originalTarget, started,
                            Math.min(observedTick, started + 700) + 1));
                    facts.put("accepted_native_damage_events", nativeHits[0]);
                    facts.put("native_damage_rows", List.copyOf(damageRows));
                    facts.put("omitted_damage_rows", omittedDamageRows[0]);
                    facts.put("setup_ticks", started - fixturePreparedTick);
                    facts.put("health_damage", damage[0]);
                    facts.put("target_health", target.getHealth());
                    facts.put("native_attack_attribute", attackAttribute[0]);
                    facts.put("native_skills_used", profile.combatSkillsUsed - skillsBefore);
                    facts.put("native_last_skill", hunter.getPersistentData().getString(HunterCombatAIManager.TAG_LAST_SKILL));
                    facts.put("native_global_ready", hunter.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY));
                    facts.put("native_fatigue", hunter.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE));
                    facts.put("controlled_input", controlled);
                    return facts;
                });
                damageListener[0] = event -> {
                    if (event.getEntity() != target || event.getNewDamage() <= 0) return;
                    boolean exactActor = event.getSource().getEntity() == hunter;
                    boolean exactItem = ItemStack.isSameItemSameComponents(original, hunter.getMainHandItem());
                    // Read-only provenance: a vanilla goal or custom power cannot
                    // stand in for the pinned native skill's actual dealDamage.
                    boolean donorHit = StackWalker.getInstance().walk(frames -> frames.anyMatch(frame ->
                            frame.getClassName().equals(HunterCombatAIManager.class.getName())
                                    && frame.getMethodName().equals("dealDamage")));
                    var modifier = hunter.getAttribute(Attributes.ATTACK_DAMAGE).getModifier(Item.BASE_ATTACK_DAMAGE_ID);
                    boolean exactModifier = modifier != null && Math.abs(modifier.amount() - (nativeDamage - 1)) <= .0001;
                    boolean accepted = exactActor && exactItem && donorHit && exactModifier;
                    if (damageRows.size() < 128) {
                        damageRows.add(new NativeDamageRow(level.getGameTime(), event.getNewDamage(), exactActor,
                                exactItem, donorHit, modifier == null ? null : modifier.amount(), nativeDamage - 1,
                                hunter.getAttributeValue(Attributes.ATTACK_DAMAGE), accepted));
                    } else {
                        omittedDamageRows[0]++;
                    }
                    if (!accepted) return;
                    nativeHits[0]++;
                    damage[0] += event.getNewDamage();
                    attackAttribute[0] = hunter.getAttributeValue(Attributes.ATTACK_DAMAGE);
                };
                NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, damageListener[0]);
                Runnable observeAndComplete = () -> {
                    if (closed[0]) return;
                    try {
                        funds.tick();
                        helper.assertTrue(hunter.isAlive() && !hunter.isRemoved() && target.isAlive(),
                                "The exact anchored owner and hostile remain alive throughout actual native decision ticks");
                        long now = level.getGameTime(), elapsed = now - started;
                        helper.assertTrue(hunter.getUUID().equals(originalActor) && target.getUUID().equals(originalTarget),
                                "Native observation retains its original actor and target identities");
                        helper.assertTrue(f.data.getHunterProfile(profile.hunterId) == profile
                                        && level.getEntity(originalActor) == hunter && originalActor.equals(profile.presenceEntityId),
                                "The canonical native SavedData profile and its exact live body remain the paid owner");
                        boolean inWindow = elapsed >= 0 && elapsed <= 700;
                        helper.assertTrue(inWindow,
                                "The native observation never extends its original 700-tick maximum"
                                        + (inWindow ? "" : nativeRolls.failureEvidence()));
                        // Preserve the original natural completion trigger: native damage
                        // must carry the paid item modifier. A first true roll can occur
                        // before vanilla's first equipment-attribute synchronization.
                        if (controlled == null && nativeHits[0] == 0 && elapsed < 700) return;
                        var snapshot = nativeRolls.snapshot();
                        var assessment = snapshot.assess(originalActor, originalTarget, started, now + 1);
                        var damagingKinds = Set.of(HunterSkillLibrary.Kind.STRIKE, HunterSkillLibrary.Kind.HEAVY_STRIKE,
                                HunterSkillLibrary.Kind.DASH_STRIKE, HunterSkillLibrary.Kind.RANGED,
                                HunterSkillLibrary.Kind.AOE, HunterSkillLibrary.Kind.ULTIMATE);
                        var damageErrors = assessment.damageErrors(nativeHits[0]);
                        var invalidSkills = snapshot.rows().stream().filter(row -> authoredSkills.stream()
                                .noneMatch(value -> value.name().equals(row.skill()) && damagingKinds.contains(value.kind())))
                                .map(NativeWeaponRollEvidence.Row::skill).toList();
                        boolean complete = snapshot.attempts() == nativeRolls.attempts && snapshot.hits() == nativeRolls.hits
                                && assessment.valid() && damageErrors.isEmpty() && invalidSkills.isEmpty()
                                && omittedDamageRows[0] == 0;
                        helper.assertTrue(complete,
                                "At least one exact-target native roll and complete consistent evidence are required: "
                                        + assessment.verdict() + " " + assessment.errors()
                                        + " damageErrors=" + damageErrors + " invalidSkills=" + invalidSkills
                                        + " omittedDamageRows=" + omittedDamageRows[0]
                                        + (complete ? "" : nativeRolls.failureEvidence()));
                        boolean observedHit = nativeRolls.hits > 0;
                        if (controlled != null) {
                            var tag = hunter.getPersistentData();
                            boolean controlledAccounting = now == controlled.tick() && elapsed == 0
                                            && snapshot.attempts() == 1 && observedHit == controlled.expectedHit()
                                            && snapshot.rows().getFirst().skill().equals(controlled.skill().name())
                                            && snapshot.rows().getFirst().actor().equals(controlled.actorId())
                                            && snapshot.rows().getFirst().target().equals(controlled.targetId())
                                            && nativeRolls.accuracy >= .28 && nativeRolls.accuracy <= .96
                                            && profile.combatSkillsUsed == controlled.skillsUsedBefore() + 1
                                            && profile.combatMajorSkillsUsed == controlled.majorSkillsUsedBefore()
                                            && tag.getString(HunterCombatAIManager.TAG_LAST_SKILL).equals(controlled.skill().name())
                                            && tag.getInt(HunterCombatAIManager.TAG_FATIGUE)
                                                == Math.min(100, controlled.fatigueBefore() + controlled.fatigueCost())
                                            && profile.combatFatigue == tag.getInt(HunterCombatAIManager.TAG_FATIGUE)
                                            && tag.getLong(controlled.cooldownKey()) == now + controlled.cooldownTicks()
                                            && tag.getLong(HunterCombatAIManager.TAG_GLOBAL_READY) == now + controlled.globalDelayTicks();
                            helper.assertTrue(controlledAccounting,
                                    "The original public native manager executes the declared branch and commits its exact native accounting"
                                            + (controlledAccounting ? "" : nativeRolls.failureEvidence()));
                        }
                        String skill = hunter.getPersistentData().getString(HunterCombatAIManager.TAG_LAST_SKILL);
                        helper.assertTrue(profile.combatSkillsUsed > skillsBefore && authoredSkills.stream()
                                        .anyMatch(value -> value.name().equals(skill)),
                                "Actual authored native decisions advanced the original skill accounting");
                        if (observedHit) {
                            helper.assertTrue(target.getLastHurtByMob() == hunter && target.getHealth() < 1000 && damage[0] > 0
                                            && hunter.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY) > now,
                                    "A hit requires real native dealDamage with the paid weapon modifier, health damage and pacing");
                        } else {
                            helper.assertTrue(nativeHits[0] == 0 && damage[0] == 0 && target.getHealth() == 1000,
                                    "Original native false returns cause no attributed damage; a miss is never reported as a hit");
                            helper.assertTrue(controlled != null || elapsed == 700,
                                    "A natural all-miss observation uses the complete unchanged observation window");
                        }
                        helper.assertTrue(ItemStack.matches(original, hunter.getMainHandItem())
                                        && profile.rank.equals(originalRank) && profile.level == originalLevel && profile.xp == originalXp
                                        && profile.powerCeiling == originalCeiling,
                                "Using the native weapon preserves its existing wear and cannot grant rank, level or potential");
                        hunter.setTarget(null);
                        funds.observe("before_native_sheath", f.state);
                        HunterEquipmentManager.clearHands(hunter);
                        funds.observe("after_native_sheath", f.state);
                        helper.assertTrue(hunter.getMainHandItem().isEmpty() && lot.equipped
                                        && ItemStack.matches(original, ItemStack.parseOptional(f.server.registryAccess(), lot.stack)),
                                "Native sheath captures the same pre-worn paid item and removes its physical view");
                        funds.observe("before_deserialization", f.state);
                        var restored = CommerceState.fromTag(f.state.toTag());
                        funds.observe("after_deserialization_before_install", restored);
                        helper.assertTrue(restored.lot(lot.id).owner.equals(lot.owner) && restored.lot(lot.id).equipped
                                        && restored.lot(lot.id).stack.equals(lot.stack),
                                "One original owner, selected slot, wear and components survive native saved-data serialization");
                        // Install the deserialized commerce owner before redraw,
                        // so the following lifecycle actually consumes restored
                        // custody rather than merely inspecting an unused copy.
                        var services = f.carrier.hg$getServices();
                        f.carrier.hg$setServices(new SocietyServicesState(services.life(), restored, services.civic(),
                                services.policyRevision(), services.cityLife(), services.transport()));
                        funds.observe("after_restored_state_install", restored);
                        var restoredLot = restored.lot(lot.id);
                        funds.observe("before_restored_native_draw", restored);
                        HunterEquipmentManager.setRaidReady(hunter, profile);
                        funds.observe("after_restored_native_draw", restored);
                        helper.assertTrue(ItemStack.matches(original, hunter.getMainHandItem()),
                                "The next unchanged native draw uses deserialized worn custody rather than an item-ID default");
                        // A real broken item is consumed through vanilla's existing
                        // durability operation, separate from the observed native action.
                        funds.observe("before_native_break", restored);
                        hunter.getMainHandItem().hurtAndBreak(hunter.getMainHandItem().getMaxDamage(), hunter, EquipmentSlot.MAINHAND);
                        funds.observe("after_native_break", restored);
                        helper.assertTrue(hunter.getMainHandItem().isEmpty(), "Vanilla durability consumes the physical original");
                        funds.observe("before_broken_native_sheath", restored);
                        HunterEquipmentManager.clearHands(hunter);
                        funds.observe("after_broken_native_sheath", restored);
                        funds.observe("before_broken_native_redraw", restored);
                        HunterEquipmentManager.setRaidReady(hunter, profile);
                        funds.observe("after_broken_native_redraw", restored);
                        helper.assertTrue(restoredLot.status == CommerceState.LotStatus.CLAIMED && restoredLot.stack.isEmpty() && !restoredLot.equipped
                                        && hunter.getMainHandItem().isEmpty() && profile.mainWeaponId.isBlank(),
                                "Later native redraw cannot recreate the consumed original from a remembered item ID");
                        funds.observe("before_native_claim", restored);
                        var claim = CommerceService.claimProceeds(seller.player, f.data, restored);
                        funds.observe("after_native_claim", restored, java.util.Map.of("claim_ok", claim.ok(), "claim_message", claim.message()));
                        helper.assertTrue(claim.ok(), "The original funded sale has payable proceeds in the restored native escrow");
                        helper.assertTrue(seller.state().golds + profile.marketGold == 1000,
                                "The original funded transaction conserves actual native gold: seller="+seller.state().golds+" buyer="+profile.marketGold);
                        receipt.completed(Map.of("automatic_selection", true, "original_wear", original.getDamageValue(),
                                "rank_level_xp_potential_unchanged", true, "native_sheath_exact", true,
                                "restored_native_draw_exact", true, "vanilla_break_consumed_original", true,
                                "broken_regrowth", false, "funded_escrow_claimed", true, "gold_conserved", true));
                        com.mojang.logging.LogUtils.getLogger().info(
                                "HG_NATIVE_MELEE_COMPAT item={} role={} scenario={} outcome={} automaticSelection=true nativeHits={} healthDamage={} nativeAttackAttribute={} nativeSkill={} originalWear={} redrawExact=true brokenRegrowth=false",
                                itemId, role, scenario, assessment.verdict(), nativeHits[0], damage[0], attackAttribute[0], skill, original.getDamageValue());
                        close.run();
                        helper.succeed();
                    } catch (Throwable failure) {
                        funds.failed(failure);
                        receipt.failed(failure);
                        try { close.run(); } catch (Throwable cleanupFailure) { failure.addSuppressed(cleanupFailure); }
                        if (failure instanceof RuntimeException runtime) throw runtime;
                        throw new IllegalStateException("Native melee compatibility", failure);
                    }
                };
                if (controlled == null) {
                    helper.onEachTick(observeAndComplete);
                } else {
                    // The controlled lane calls the same public owner exactly once.
                    // Its original selection, roll, damage and accounting execute.
                    helper.assertTrue(level.getGameTime() == controlled.tick(), "Controlled dispatch stays on its declared native tick");
                    HunterCombatAIManager.tickEntity(hunter);
                    observeAndComplete.run();
                }
            };
            if (expectedHit == null) {
                beginCombat.run();
            } else {
                // No target is registered during these ordinary setup ticks.
                // Vanilla applies the drawn item's own attribute modifier; the
                // fixture never injects a modifier or advances the world clock.
                helper.runAfterDelay(2, beginCombat);
            }
        } catch (Throwable failure) {
            receipt.failed(failure);
            try { close.run(); } catch (Throwable cleanupFailure) { failure.addSuppressed(cleanupFailure); }
            if (failure instanceof RuntimeException runtime) throw runtime;
            throw new IllegalStateException("Native melee fixture setup", failure);
        }
    }

    private static int nativeMeleeDamage(String id) {
        for (var definition : BattleAxeContent.all()) if (definition.id().equals(id)) return definition.damage();
        for (var definition : PolearmContent.all()) if (definition.id().equals(id)) return definition.damage();
        for (var definition : KatanaContent.all()) if (definition.id().equals(id)) return definition.damage();
        for (var definition : BluntWeaponContent.all()) if (definition.id().equals(id)) return definition.damage();
        throw new IllegalArgumentException("Unreviewed native melee definition: " + id);
    }

    /** Original bounded evidence, never a substitute for the native XML outcome. */
    private record NativeDamageRow(long tick, float damage, boolean exactActor, boolean exactPaidItem,
            boolean nativeDealDamageFrame, Double weaponModifier, int expectedWeaponModifier,
            double attackAttribute, boolean accepted) {}

    private static final class ContractReceipt {
        private static final int MAX_BYTES = 128 * 1024;
        private final Map<String, Object> facts = new LinkedHashMap<>();
        private final String filename;
        private Supplier<Map<String, Object>> observations;
        private boolean initialized, terminalFailure;

        ContractReceipt(String testName, String item, String role, String scenario) {
            filename = (scenario + "_" + role + "_" + item).toLowerCase(Locale.ROOT) + ".json";
            if (!filename.matches("[a-z0-9_]+\\.json"))
                throw new IllegalArgumentException("Invalid native contract receipt name");
            facts.put("schema", 1);
            facts.put("kind", "native_weapon_contract_case_v1");
            facts.put("test_name", testName);
            facts.put("item", item);
            facts.put("role", role);
            facts.put("scenario", scenario);
            facts.put("native_rows", List.of());
            facts.put("terminal_outcome_authority", "The original GameTest XML; this receipt records original assertions and observations");
        }

        void initialize() {
            try {
                Path manifest = FMLPaths.GAMEDIR.get().resolve("native-weapon-contract-run.json");
                if (Files.isSymbolicLink(manifest) || !Files.isRegularFile(manifest)
                        || Files.size(manifest) > 16 * 1024)
                    throw new IOException("Missing or invalid original native contract run manifest");
                var run = JsonParser.parseString(Files.readString(manifest, StandardCharsets.UTF_8)).getAsJsonObject();
                if (run.get("schema").getAsInt() != 1
                        || !run.get("kind").getAsString().equals("native_weapon_contract_run_v1"))
                    throw new IOException("Unexpected original native contract run schema");
                String source = run.get("source_commit").getAsString();
                if (!source.equals("local") && !source.matches("[0-9a-f]{40}"))
                    throw new IOException("Invalid source identity in native contract run manifest");
                String nonce = run.get("run_nonce").getAsString();
                UUID.fromString(nonce);
                facts.put("source_commit", source);
                facts.put("runtime_profile", run.get("runtime_profile").getAsString());
                facts.put("run_nonce", nonce);
                Path output = FMLPaths.GAMEDIR.get().resolve("native-weapon-contracts");
                if (Files.isSymbolicLink(output)) throw new IOException("Linked contract evidence directory");
                Files.createDirectories(output);
                if (Files.exists(output.resolve(filename)))
                    throw new IOException("A contract case cannot reuse an earlier receipt");
                initialized = true;
            } catch (IOException | RuntimeException failure) {
                throw new IllegalStateException("Cannot initialize original native contract evidence", failure);
            }
        }

        void observations(Supplier<Map<String, Object>> supplier) { observations = supplier; }

        void completed(Map<String, Object> lifecycle) {
            if (!initialized || terminalFailure)
                throw new IllegalStateException("No fresh original native contract receipt");
            facts.putAll(observations.get());
            facts.put("lifecycle", lifecycle);
            facts.put("status", "native_assertions_completed");
            // Failure to retain the required original evidence fails this test
            // before helper.succeed; the collector cannot manufacture it later.
            write();
        }

        void failed(Throwable failure) {
            if (terminalFailure) return;
            terminalFailure = true;
            // Initialization errors are retained by original XML. Never replace
            // an older receipt whose presence caused initialization to fail.
            if (!initialized) return;
            try {
                if (observations != null) facts.putAll(observations.get());
                facts.put("status", "native_failure");
                String detail = failure == null ? "Native test failure without exception detail" : failure.toString();
                facts.put("failure", detail.substring(0, Math.min(detail.length(), 2048)));
                facts.put("fresh_run_manifest_available", initialized);
                write();
            } catch (RuntimeException | LinkageError observationFailure) {
                if (failure != null && observationFailure != failure) failure.addSuppressed(observationFailure);
            }
        }

        private void write() {
            try {
                Path directory = FMLPaths.GAMEDIR.get().resolve("native-weapon-contracts");
                if (Files.isSymbolicLink(directory)) throw new IOException("Linked contract evidence directory");
                Files.createDirectories(directory);
                byte[] bytes = (new GsonBuilder().serializeNulls().setPrettyPrinting().create().toJson(facts) + "\n")
                        .getBytes(StandardCharsets.UTF_8);
                if (bytes.length > MAX_BYTES) throw new IOException("Original contract receipt exceeds its 128KiB bound");
                Path destination = directory.resolve(filename);
                if (Files.isSymbolicLink(destination)) throw new IOException("Linked contract evidence file");
                Path temporary = Files.createTempFile(directory, filename + ".", ".partial");
                try {
                    Files.write(temporary, bytes);
                    Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } finally {
                    Files.deleteIfExists(temporary);
                }
            } catch (IOException failure) {
                throw new IllegalStateException("Cannot retain original native contract evidence", failure);
            }
        }
    }

    private NativeSocietyExpandedWeaponGameTests() {}
}
