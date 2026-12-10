package com.huntersandgates.test;

import com.huntersandgates.integration.epic.NativeHumanLocomotionPatch;
import com.huntersandgates.integration.hunterlife.HunterLifeAvailability;
import com.huntersandgates.integration.mca.McaPopulationBridge;
import com.huntersandgates.integration.mca.McaPopulationPins;
import com.huntersandgates.monster.MonsterEntities;
import java.nio.FloatBuffer;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.solocraft.entity.HunterEntity;
import net.solocraft.entity.SecretaryEntity;
import yesman.epicfight.api.animation.Joint;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.registry.entries.EpicFightAttributes;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.GlobalMobPatch;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.entitypatch.MobPatch;
import yesman.epicfight.world.damagesource.StunType;
import yesman.epicfight.world.gamerule.EpicFightGameRules;

/** Actual pinned NPCs, native navigation and owner-preserving Epic Fight presentation. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeNpcLocomotionGameTests {
    private static final String BATCH = "npc_locomotion_native";
    private static final List<Holder<Attribute>> NATIVE_ATTRIBUTES = List.of(Attributes.MAX_HEALTH,
            Attributes.MOVEMENT_SPEED, Attributes.ATTACK_DAMAGE, Attributes.ARMOR, Attributes.FOLLOW_RANGE,
            Attributes.KNOCKBACK_RESISTANCE);
    private static final List<Holder<Attribute>> EPIC_ATTRIBUTES = List.of(EpicFightAttributes.WEIGHT,
            EpicFightAttributes.STUN_ARMOR, EpicFightAttributes.IMPACT, EpicFightAttributes.ARMOR_NEGATION,
            EpicFightAttributes.MAX_STRIKES, EpicFightAttributes.ASSASSINATION_RESISTANCE,
            EpicFightAttributes.OFFHAND_ATTACK_SPEED, EpicFightAttributes.OFFHAND_IMPACT,
            EpicFightAttributes.OFFHAND_ARMOR_NEGATION, EpicFightAttributes.OFFHAND_MAX_STRIKES);

    private NativeNpcLocomotionGameTests() {}

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void npcLocomotionAdmitsRealHumansWithoutReplacingNativeOwners(GameTestHelper helper) {
        for (String id : List.of("hunter", "secretary")) {
            Mob human = createHuman(helper, id, new BlockPos(3, 2, 3));
            var before = Owners.capture(human);
            helper.assertTrue(human.isNoAi() == id.equals("secretary"),
                    "The actual Hunter starts with AI enabled; the native service secretary is deliberately stationary");
            helper.assertTrue(helper.getLevel().addFreshEntity(human), "The actual native " + id + " joins the world");

            var patch = EpicFightCapabilities.getEntityPatch(human, LivingEntityPatch.class);
            helper.assertTrue(patch instanceof NativeHumanLocomotionPatch<?>,
                    "The registered native " + id + " receives the explicit human presentation patch");
            helper.assertTrue(patch.getOriginal() == human, "The patch retains the same original native body");
            assertNativeBiped(helper, patch.getArmature());
            helper.assertTrue(patch.getAnimator().getLivingAnimation(LivingMotions.IDLE, null) == Animations.BIPED_IDLE
                            && patch.getAnimator().getLivingAnimation(LivingMotions.WALK, null) == Animations.BIPED_WALK
                            && patch.getAnimator().getLivingAnimation(LivingMotions.RUN, null) == Animations.BIPED_RUN,
                    "Idle, walking and running resolve to the pinned Epic Fight animation assets");
            before.assertRetainedThroughNativeAdmission(helper, human);
            var admittedOwners = Owners.capture(human);

            // SLR's actual EntityLoadedLevelPresetProcedure legitimately assigns a
            // random native Level, scales several attributes and refills health on
            // world admission. Isolate the adapter's first join callback on that
            // initialized body so the test does not forbid native rank scaling.
            var nativeAttributes = attributes(human);
            var epicAttributes = attributes(human, EPIC_ATTRIBUTES);
            float health = human.getHealth();
            double nativeLevel = human.getPersistentData().getDouble("Level");
            var firstCallback = new NativeHumanLocomotionPatch<>(human);
            firstCallback.onJoinWorld(human, helper.getLevel(), true);
            admittedOwners.assertRetained(helper, human);
            assertAttributesRetained(helper, human, nativeAttributes,
                    "The adapter's first join callback retains the existing native statistics");
            assertAttributesRetained(helper, human, epicAttributes,
                    "The adapter does not initialize superclass WEIGHT or replace existing EF defaults");
            helper.assertTrue(human.getHealth() == health && human.getPersistentData().getDouble("Level") == nativeLevel,
                    "The adapter retains native health and Level for " + entityDescription(human)
                            + ": health " + health + " -> " + human.getHealth() + ", Level " + nativeLevel
                            + " -> " + human.getPersistentData().getDouble("Level"));
            helper.assertTrue(EpicFightCapabilities.getEntityPatch(human, LivingEntityPatch.class) == patch,
                    "The isolated callback leaves the actually registered patch attached to " + entityDescription(human));
            human.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 100)
    public static void npcLocomotionEquipmentAndMountRetainNativeOwnership(GameTestHelper helper) {
        var hunter = (HunterEntity) createHuman(helper, "hunter", new BlockPos(3, 2, 3));
        hunter.setNoAi(true);
        hunter.setNoGravity(true);
        helper.assertTrue(helper.getLevel().addFreshEntity(hunter), "Actual native Hunter joins the equipment fixture");
        var owners = Owners.capture(hunter);
        var bases = bases(hunter);
        var foreignId = ResourceLocation.fromNamespaceAndPath("huntersgates_test", "npc_native_speed_owner");
        var foreign = new AttributeModifier(foreignId, .03125, AttributeModifier.Operation.ADD_VALUE);
        hunter.getAttribute(Attributes.MOVEMENT_SPEED).addTransientModifier(foreign);

        var mount = EntityType.HORSE.create(helper.getLevel());
        helper.assertTrue(mount != null, "The real living mount exists");
        cleanup(helper, mount::discard);
        mount.setNoAi(true);
        mount.setNoGravity(true);
        mount.setPos(hunter.position());
        helper.assertTrue(helper.getLevel().addFreshEntity(mount), "The real mount joins the world");
        var mountSpeed = AttributeState.capture(mount.getAttribute(Attributes.MOVEMENT_SPEED));

        // These are ordinary equipment and riding APIs. Entity ticks dispatch their real
        // Epic Fight callbacks; the fixture never invokes patch.updateHeldItem/onMount.
        hunter.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        hunter.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        helper.assertTrue(hunter.startRiding(mount, true), "The original Hunter mounts without replacing its body");
        helper.startSequence().thenIdle(4).thenExecute(() -> {
            helper.assertTrue(hunter.getVehicle() == mount && hunter.getMainHandItem().is(Items.IRON_SWORD)
                            && hunter.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE),
                    "Native riding and equipment survive real entity ticks");
            owners.assertRetained(helper, hunter);
            helper.assertTrue(bases(hunter).equals(bases)
                            && foreign.equals(hunter.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(foreignId)),
                    "Equipment and mount callbacks retain native attribute bases and another owner's modifier");
            helper.assertTrue(AttributeState.capture(mount.getAttribute(Attributes.MOVEMENT_SPEED)).equals(mountSpeed),
                    "The presentation patch does not install an Epic Fight mounted chase speed boost");
            hunter.stopRiding();
            hunter.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            hunter.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        }).thenIdle(4).thenExecute(() -> {
            helper.assertTrue(!hunter.isPassenger() && hunter.getMainHandItem().isEmpty(),
                    "Native dismount and equipment removal complete normally");
            owners.assertRetained(helper, hunter);
            helper.assertTrue(bases(hunter).equals(bases)
                            && foreign.equals(hunter.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(foreignId)),
                    "Returning to infantry does not replace AI goals, native statistics or foreign ownership");
        }).thenSucceed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 160)
    public static void npcLocomotionFollowsActualWalkingRunningAndStopping(GameTestHelper helper) {
        for (int x = 0; x <= 7; x++) for (int z = 0; z <= 7; z++)
            helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        var human = (HunterEntity) createHuman(helper, "hunter", new BlockPos(1, 2, 3));
        helper.assertTrue(!human.isNoAi(), "The actual Hunter has native AI enabled before world admission");
        helper.assertTrue(helper.getLevel().addFreshEntity(human), "The ordinary-AI native Hunter joins the walking lane");
        var owners = Owners.capture(human);
        var patch = EpicFightCapabilities.getEntityPatch(human, LivingEntityPatch.class);
        helper.assertTrue(patch instanceof NativeHumanLocomotionPatch<?>, "The real walking body owns the native animation patch");
        Vec3 start = human.position();
        Vec3 destination = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(6, 2, 3)));
        var route = new FixtureRouteGoal();
        human.goalSelector.addGoal(0, route);
        cleanup(helper, () -> human.goalSelector.removeGoal(route));

        // This temporary MOVE reservation prevents unrelated random wandering; every
        // original goal stays installed. A single native path request supplies movement.
        // No fixture position, velocity, walk-animation or living-motion writes follow admission.
        helper.startSequence().thenIdle(4).thenExecute(() -> {
            helper.assertTrue(route.started && !human.isNoAi() && human.onGround()
                            && patch.getCurrentLivingMotion() == LivingMotions.IDLE,
                    "An actual grounded NPC begins in the native Epic Fight idle motion");
            helper.assertTrue(human.getNavigation().moveTo(destination.x, destination.y, destination.z, .6),
                    "Its original navigation accepts a reachable walking destination");
        }).thenWaitUntil(() -> helper.assertTrue(horizontalDistanceSquared(start, human.position()) > .09
                        && patch.getCurrentLivingMotion() == LivingMotions.WALK,
                "Actual native displacement, rather than a pose write, selects Epic Fight walking"))
                .thenExecute(() -> human.setSprinting(true))
                .thenWaitUntil(() -> helper.assertTrue(horizontalDistanceSquared(start, human.position()) > .25
                                && human.isSprinting() && patch.getCurrentLivingMotion() == LivingMotions.RUN,
                        "The same moving NPC selects Epic Fight running from its real sprint state"))
                .thenExecute(() -> {
                    human.getNavigation().stop();
                    human.setSprinting(false);
                }).thenWaitUntil(() -> helper.assertTrue(human.getNavigation().isDone()
                                && human.getDeltaMovement().horizontalDistanceSqr() < .0001
                                && patch.getCurrentLivingMotion() == LivingMotions.IDLE,
                        "After native stopping and friction, the NPC returns to Epic Fight idle"))
                .thenExecute(() -> {
                    human.goalSelector.removeGoal(route);
                    owners.assertRetained(helper, human);
                }).thenSucceed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 80)
    public static void npcLocomotionReadsActualSupportWithoutChangingStationarySecretary(GameTestHelper helper) {
        BlockPos floor = new BlockPos(3, 1, 3);
        helper.setBlock(floor, Blocks.STONE);
        var secretary = (SecretaryEntity) createHuman(helper, "secretary", floor.above());
        helper.assertTrue(secretary.isNoAi() && !secretary.onGround(),
                "The real native stationary Secretary begins without a synthesized ground flag");
        helper.assertTrue(helper.getLevel().addFreshEntity(secretary), "The native service body joins its actual floor");
        var owners = Owners.capture(secretary);
        var attributes = attributes(secretary);
        Vec3 position = secretary.position();
        var patch = EpicFightCapabilities.getEntityPatch(secretary, LivingEntityPatch.class);
        helper.assertTrue(patch instanceof NativeHumanLocomotionPatch<?>, "The actual service body owns the presentation patch");

        // Ordinary ticks do not move a native NoAI service body or synthesize
        // onGround. Only actual test terrain changes; the actor and animator are
        // never repositioned, driven, enabled or assigned a fabricated pose.
        helper.startSequence().thenIdle(4).thenExecute(() -> {
            helper.assertTrue(patch.getCurrentLivingMotion() == LivingMotions.IDLE,
                    "The same stationary body uses idle while its real floor supports its feet");
            helper.setBlock(floor, Blocks.AIR);
        }).thenIdle(2).thenExecute(() -> {
            helper.assertTrue(patch.getCurrentLivingMotion() == LivingMotions.FALL,
                    "A genuinely unsupported NoAI body retains the native airborne motion");
            helper.setBlock(floor, Blocks.STONE);
        }).thenIdle(2).thenExecute(() -> {
            helper.assertTrue(patch.getCurrentLivingMotion() == LivingMotions.IDLE
                            && secretary.isNoAi() && !secretary.onGround()
                            && secretary.position().equals(position) && secretary.getDeltaMovement().lengthSqr() < 1.0e-8,
                    "Restored physical support returns to idle without changing native AI, ground flags, position or velocity");
            owners.assertRetained(helper, secretary);
            assertAttributesRetained(helper, secretary, attributes,
                    "Read-only presentation support retains native attribute ownership");
        }).thenSucceed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void npcLocomotionDoesNotConvertUnreviewedCreatureRigs(GameTestHelper helper) throws ReflectiveOperationException {
        for (EntityType<? extends Mob> type : List.of(EntityType.COW, MonsterEntities.GUARD.get())) {
            var mob = type.create(helper.getLevel());
            helper.assertTrue(mob != null, "The native comparison body is registered");
            cleanup(helper, mob::discard);
            mob.setNoAi(true);
            mob.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 2, 3))));
            helper.assertTrue(helper.getLevel().addFreshEntity(mob), "The native comparison body joins the world");
            var patch = EpicFightCapabilities.getEntityPatch(mob, LivingEntityPatch.class);
            helper.assertTrue(!(patch instanceof NativeHumanLocomotionPatch<?>),
                    "A cow and species-specific guard retain their own presentation: "
                            + BuiltInRegistries.ENTITY_TYPE.getKey(type));
            // Epic Fight may legitimately provide its unrelated global-stun fallback.
            mob.discard();
        }

        var ordinary = EntityType.VILLAGER.create(helper.getLevel());
        helper.assertTrue(ordinary != null, "The native ordinary-villager comparison body is registered");
        ordinary.setNoAi(true);
        ordinary.setNoGravity(true);
        ordinary.setPersistenceRequired();
        BlockPos at = helper.absolutePos(new BlockPos(3, 2, 3));
        ordinary.setPos(Vec3.atBottomCenterOf(at));
        if (!ModList.get().isLoaded("mca")) {
            cleanup(helper, ordinary::discard);
            helper.assertTrue(helper.getLevel().addFreshEntity(ordinary), "The ordinary vanilla villager joins without MCA");
            helper.assertTrue(!(EpicFightCapabilities.getEntityPatch(ordinary, LivingEntityPatch.class)
                            instanceof NativeHumanLocomotionPatch<?>),
                    "An ordinary vanilla villager retains its own presentation");
            ordinary.discard();
            helper.succeed();
            return;
        }

        helper.assertTrue(McaPopulationBridge.isReady(),
                "A present MCA provider must have the exact reviewed archive and installed ownership injection");
        Class<?> queueType = Class.forName(McaPopulationPins.TARGET);
        Object queueOwner = queueType.getMethod("getInstance").invoke(null);
        var queueField = queueType.getDeclaredField("villagerSpawnQueue");
        queueField.setAccessible(true);
        Queue<?> queue = (Queue<?>) queueField.get(queueOwner);
        Class<?> replacementType = Class.forName("net.conczin.mca.entity.VillagerEntityMCA");
        String controlTag = "hg_npc_locomotion_mca_" + ordinary.getUUID();
        ordinary.addTag(controlTag);
        AABB bounds = new AABB(at).inflate(12);
        cleanup(helper, () -> {
            // Retire only this fixture's unprocessed reference and tagged bodies.
            // Native server ticks, never this test, consume the conversion queue.
            queue.removeIf(value -> value == ordinary);
            helper.getLevel().getEntitiesOfClass(Villager.class, bounds,
                    body -> body.getTags().contains(controlTag)).forEach(Entity::discard);
            ordinary.discard();
        });
        helper.assertTrue(!McaPopulationBridge.preserves(ordinary)
                        && Boolean.TRUE.equals(queueType.getMethod("shouldGetConverted", Entity.class).invoke(null, ordinary))
                        && queue.stream().noneMatch(value -> value == ordinary),
                "The unowned ordinary control qualifies for the provider's original conversion policy before admission");
        helper.assertTrue(!helper.getLevel().addFreshEntity(ordinary)
                        && queue.stream().filter(value -> value == ordinary).count() == 1
                        && helper.getLevel().getEntity(ordinary.getUUID()) == null,
                "Actual native admission queues exactly the original villager instead of directly publishing its body");
        helper.assertTrue(!(EpicFightCapabilities.getEntityPatch(ordinary, LivingEntityPatch.class)
                        instanceof NativeHumanLocomotionPatch<?>),
                "The queued vanilla body never acquires the unreviewed human presentation patch");
        helper.startSequence().thenWaitUntil(() -> {
            var replacements = helper.getLevel().getEntitiesOfClass(Villager.class, bounds,
                    body -> body.getTags().contains(controlTag));
            helper.assertTrue(replacements.size() == 1,
                    "The provider's real server tick admits exactly one uniquely tagged ordinary-control replacement");
            var replacement = replacements.getFirst();
            helper.assertTrue(replacementType.isInstance(replacement)
                            && !replacement.getUUID().equals(ordinary.getUUID())
                            && ordinary.isRemoved() && helper.getLevel().getEntity(ordinary.getUUID()) == null
                            && !replacement.isRemoved() && replacement.isAlive()
                            && helper.getLevel().getEntity(replacement.getUUID()) == replacement
                            && queue.stream().noneMatch(value -> value == ordinary),
                    "MCA conversion retains its native type, removal, fresh UUID and actual world admission");
            helper.assertTrue(!McaPopulationBridge.preserves(ordinary) && !McaPopulationBridge.preserves(replacement)
                            && !(EpicFightCapabilities.getEntityPatch(ordinary, LivingEntityPatch.class)
                            instanceof NativeHumanLocomotionPatch<?>)
                            && !(EpicFightCapabilities.getEntityPatch(replacement, LivingEntityPatch.class)
                            instanceof NativeHumanLocomotionPatch<?>),
                    "The actual MCA replacement remains provider-owned without an HG exemption or human presentation patch");
        }).thenSucceed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void npcLocomotionRetainsNativeEpicFightTargetEligibility(GameTestHelper helper) {
        var target = (HunterEntity) createHuman(helper, "hunter", new BlockPos(2, 2, 4));
        var bystander = (HunterEntity) createHuman(helper, "hunter", new BlockPos(4, 2, 4));
        target.setNoAi(true);
        bystander.setNoAi(true);
        helper.assertTrue(helper.getLevel().addFreshEntity(target) && helper.getLevel().addFreshEntity(bystander),
                "Two independent native Hunters join the actual Epic Fight target fixture");
        var attacker = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(attacker != null, "The original Epic Fight-supported zombie exists");
        cleanup(helper, attacker::discard);
        attacker.setNoAi(true);
        attacker.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 2, 2))));
        helper.assertTrue(helper.getLevel().addFreshEntity(attacker), "The native zombie joins the world");
        var nativeCombat = EpicFightCapabilities.getEntityPatch(attacker, MobPatch.class);
        var humanPresentation = EpicFightCapabilities.getEntityPatch(target, LivingEntityPatch.class);
        helper.assertTrue(nativeCombat != null && !(nativeCombat instanceof NativeHumanLocomotionPatch<?>)
                        && humanPresentation instanceof NativeHumanLocomotionPatch<?>,
                "This exercises the real existing zombie combat patch against the new human presentation patch");

        attacker.setTarget(target);
        helper.assertTrue(!attacker.isAlliedTo(target) && !attacker.isAlliedTo(bystander)
                        && !nativeCombat.isTargetInvulnerable(target) && !nativeCombat.isTargetInvulnerable(bystander),
                "Epic Fight's existing faction check accepts both the chosen Hunter and another nonallied Hunter without an exception or new immunity");
        target.setTarget(attacker);
        helper.assertTrue(!target.isAlliedTo(bystander) && !humanPresentation.isTargetInvulnerable(bystander),
                "Sharing the presentation adapter does not invent an alliance between unrelated native Hunters");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void npcLocomotionEquipmentCallbackPreservesRealAttributeOwners(GameTestHelper helper) {
        var human = (SecretaryEntity) createHuman(helper, "secretary", new BlockPos(3, 2, 3));
        helper.assertTrue(helper.getLevel().addFreshEntity(human), "The actual native service NPC joins the equipment fixture");
        var patch = EpicFightCapabilities.getEntityPatch(human, LivingEntityPatch.class);
        helper.assertTrue(patch instanceof NativeHumanLocomotionPatch<?>,
                "The real equipment fixture has the human presentation patch: " + entityDescription(human)
                        + ", patch=" + (patch == null ? "null" : patch.getClass().getName()));
        // The pinned EF constructor mixin supplies STUN_ARMOR to every admitted
        // HurtableEntityPatch, including its pre-existing global-stun fallback.
        // Preserve that real supplier's defaults instead of inventing absent stats.
        var nativeAttributes = attributes(human);
        var epicAttributes = attributes(human, EPIC_ATTRIBUTES);
        helper.assertTrue(human.getAttribute(EpicFightAttributes.STUN_ARMOR) != null,
                "The pinned constructor supplied its existing stun attribute for " + entityDescription(human));
        int[] delivered = {0};
        Consumer<LivingEquipmentChangeEvent> observed = event -> {
            if (event.getEntity() == human && event.getSlot() == EquipmentSlot.CHEST
                    && event.getTo().is(Items.LEATHER_CHESTPLATE)) delivered[0]++;
        };
        NeoForge.EVENT_BUS.addListener(LivingEquipmentChangeEvent.class, observed);
        cleanup(helper, () -> NeoForge.EVENT_BUS.unregister(observed));
        human.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(delivered[0] == 1,
                        "A real native equipment-change event reaches the normal Epic Fight callback"))
                .thenExecute(() -> {
                    helper.assertTrue(human.getItemBySlot(EquipmentSlot.CHEST).is(Items.LEATHER_CHESTPLATE),
                            "The real native equipment callback completes for " + entityDescription(human));
                    // Vanilla armor modifiers may change effective armor; the
                    // original instances and native bases must remain authoritative.
                    assertAttributeBasesRetained(helper, human, nativeAttributes);
                    assertAttributesRetained(helper, human, epicAttributes,
                            "The real equipment callback preserves existing EF attribute owners and defaults");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void npcLocomotionHonorsExistingGlobalStunKnockbackPolicy(GameTestHelper helper) {
        var human = (HunterEntity) createHuman(helper, "hunter", new BlockPos(2, 2, 3));
        human.setNoAi(true);
        helper.assertTrue(helper.getLevel().addFreshEntity(human),
                "The original native human body joins the impulse-policy fixture");
        var patch = EpicFightCapabilities.getEntityPatch(human, LivingEntityPatch.class);
        helper.assertTrue(patch instanceof NativeHumanLocomotionPatch<?>, "The actual human presentation patch is exercised");
        // Native spawning randomizes Level and knockback resistance. Both actual
        // callbacks must use the same body, with its physical inputs restored,
        // rather than compare independently ranked Hunters.
        var originalGlobalPatch = new GlobalMobPatch(human);
        boolean previous = EpicFightGameRules.GLOBAL_STUN.getRuleValue(helper.getLevel());
        Vec3 nativeVelocity = new Vec3(.2, .05, .1);
        // Synchronous callback comparison: the global setting is restored before
        // another tick or test can run, and no animation state is synthesized.
        try {
            EpicFightGameRules.GLOBAL_STUN.setRuleValue(helper.getLevel(), false);
            human.setDeltaMovement(nativeVelocity);
            var disabledBefore = MotionState.capture(human);
            patch.knockBackEntity(human.position().add(1, 0, 0), .7F);
            helper.assertTrue(MotionState.capture(human).equals(disabledBefore),
                    "Disabled global stun preserves native impulse state for " + entityDescription(human)
                            + ": before=" + disabledBefore + ", after=" + MotionState.capture(human));
            helper.assertTrue(!patch.applyStun(StunType.SHORT, .25F)
                            && MotionState.capture(human).equals(disabledBefore),
                    "Disabled global stun preserves native control inputs for " + entityDescription(human)
                            + ": before=" + disabledBefore + ", after=" + MotionState.capture(human));

            EpicFightGameRules.GLOBAL_STUN.setRuleValue(helper.getLevel(), true);
            var resistance = AttributeState.capture(human.getAttribute(Attributes.KNOCKBACK_RESISTANCE));
            disabledBefore.restore(human);
            originalGlobalPatch.knockBackEntity(human.position().add(1, 0, 0), .7F);
            var expectedImpulse = MotionState.capture(human);
            disabledBefore.restore(human);
            patch.knockBackEntity(human.position().add(1, 0, 0), .7F);
            var actualImpulse = MotionState.capture(human);
            helper.assertTrue(actualImpulse.equals(expectedImpulse)
                            && (resistance.value >= 1 || !human.getDeltaMovement().equals(nativeVelocity)),
                    "Enabled global stun matches pinned GlobalMobPatch for " + entityDescription(human)
                            + ": resistance=" + resistance + ", before=" + disabledBefore
                            + ", expected=" + expectedImpulse + ", actual=" + actualImpulse);
            human.xxa = .2F;
            human.yya = .1F;
            human.zza = .4F;
            var beforeStun = MotionState.capture(human);
            boolean expectedStun = originalGlobalPatch.applyStun(StunType.SHORT, .25F);
            var expectedReaction = MotionState.capture(human);
            beforeStun.restore(human);
            boolean actualStun = patch.applyStun(StunType.SHORT, .25F);
            helper.assertTrue(actualStun == expectedStun
                            && patch.isStunned() && originalGlobalPatch.isStunned()
                            && MotionState.capture(human).equals(expectedReaction),
                    "The existing global-stun reaction remains available for " + entityDescription(human)
                            + ": expected=" + expectedReaction + ", actual=" + MotionState.capture(human));
        } finally {
            EpicFightGameRules.GLOBAL_STUN.setRuleValue(helper.getLevel(), previous);
        }
        helper.succeed();
    }

    private static Mob createHuman(GameTestHelper helper, String id, BlockPos position) {
        var key = ResourceLocation.fromNamespaceAndPath("sololeveling", id);
        helper.assertTrue(BuiltInRegistries.ENTITY_TYPE.containsKey(key), "Required pinned human type exists: " + id);
        var entity = BuiltInRegistries.ENTITY_TYPE.get(key).create(helper.getLevel());
        helper.assertTrue(entity != null && entity.getClass() == (id.equals("hunter") ? HunterEntity.class : SecretaryEntity.class),
                "The fixture uses the exact original native human implementation: " + id);
        var mob = (Mob) entity;
        cleanup(helper, mob::discard);
        mob.setPersistenceRequired();
        mob.setPos(Vec3.atBottomCenterOf(helper.absolutePos(position)));
        return mob;
    }

    /** Reserves only MOVE for the fixture's one native route; it never drives transforms or animator state. */
    private static final class FixtureRouteGoal extends Goal {
        private boolean started;
        FixtureRouteGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() { return true; }
        @Override public boolean canContinueToUse() { return true; }
        @Override public void start() { started = true; }
    }

    private record Owners(Set<WrappedGoal> goals, Set<WrappedGoal> targetGoals, PathNavigation navigation, boolean noAi) {
        static Owners capture(Mob mob) {
            return new Owners(Set.copyOf(mob.goalSelector.getAvailableGoals()),
                    Set.copyOf(mob.targetSelector.getAvailableGoals()), mob.getNavigation(), mob.isNoAi());
        }
        void assertRetainedThroughNativeAdmission(GameTestHelper helper, Mob mob) {
            if (mob.getClass() != HunterEntity.class || !ModList.get().isLoaded("hunterbond")) {
                assertRetained(helper, mob);
                return;
            }
            helper.assertTrue(HunterLifeAvailability.supported(),
                    "Native HunterLife join additions require the exact reviewed optional provider closure");
            var actualGoals = mob.goalSelector.getAvailableGoals();
            var additions = actualGoals.stream().filter(goal -> !goals.contains(goal)).toList();
            boolean retained = actualGoals.containsAll(goals)
                    && targetGoals.equals(mob.targetSelector.getAvailableGoals()) && navigation == mob.getNavigation()
                    && noAi == mob.isNoAi();
            boolean nativeAdditions = additions.size() == 2
                    && additions.stream().filter(goal -> isNativeJoinGoal(goal, 1,
                            "com.hunterbond.ai.HunterOrderGoal", "mob", mob)).count() == 1
                    && additions.stream().filter(goal -> isNativeJoinGoal(goal, 0,
                            "com.hunterbond.rescue.NpcRescueGoal", "helper", mob)).count() == 1;
            helper.assertTrue(retained && nativeAdditions,
                    "Admission retains every existing owner and adds exactly the pinned HunterLife order and rescue goals for "
                            + entityDescription(mob) + (retained && nativeAdditions ? "" : difference(mob)));
            assertNoPresentationCombatOwner(helper, mob);
        }
        void assertRetained(GameTestHelper helper, Mob mob) {
            boolean retained = goals.equals(mob.goalSelector.getAvailableGoals())
                    && targetGoals.equals(mob.targetSelector.getAvailableGoals()) && navigation == mob.getNavigation()
                    && noAi == mob.isNoAi();
            helper.assertTrue(retained,
                    "Every original goal object, target goal, navigation owner and native AI admission remains installed for "
                            + entityDescription(mob) + (retained ? "" : difference(mob)));
            assertNoPresentationCombatOwner(helper, mob);
        }
        private static void assertNoPresentationCombatOwner(GameTestHelper helper, Mob mob) {
            helper.assertTrue(mob.goalSelector.getAvailableGoals().stream().noneMatch(goal -> {
                String name = goal.getGoal().getClass().getName();
                return name.equals("yesman.epicfight.world.entity.ai.goal.AnimatedAttackGoal")
                        || name.equals("yesman.epicfight.world.entity.ai.goal.TargetChasingGoal");
            }), "Locomotion presentation does not introduce a second animated-attack or chase owner");
        }
        private static boolean isNativeJoinGoal(WrappedGoal wrapped, int priority, String type, String fieldName, Mob mob) {
            Goal goal = wrapped.getGoal();
            if (wrapped.getPriority() != priority || !goal.getClass().getName().equals(type)) return false;
            try {
                var field = goal.getClass().getDeclaredField(fieldName);
                field.setAccessible(true);
                return field.get(goal) == mob;
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("Cannot verify the pinned native goal's original body owner: " + type, error);
            }
        }
        private String difference(Mob mob) {
            var actual = mob.goalSelector.getAvailableGoals();
            return "; added=" + goalNames(actual.stream().filter(goal -> !goals.contains(goal)).toList())
                    + ", removed=" + goalNames(goals.stream().filter(goal -> !actual.contains(goal)).toList())
                    + ", targetGoalsRetained=" + targetGoals.equals(mob.targetSelector.getAvailableGoals())
                    + ", navigationRetained=" + (navigation == mob.getNavigation()) + ", noAi=" + noAi + "->" + mob.isNoAi();
        }
        private static List<String> goalNames(List<WrappedGoal> values) {
            return values.stream().limit(8).map(goal -> goal.getPriority() + ":" + goal.getGoal().getClass().getName()).toList();
        }
    }

    private record AttributeState(AttributeInstance owner, double base, double value, Set<AttributeModifier> modifiers) {
        static AttributeState capture(AttributeInstance attribute) {
            if (attribute == null) return new AttributeState(null, 0, 0, Set.of());
            return new AttributeState(attribute, attribute.getBaseValue(), attribute.getValue(), Set.copyOf(attribute.getModifiers()));
        }
        @Override public String toString() {
            return owner == null ? "absent" : "owner@" + Integer.toHexString(System.identityHashCode(owner))
                    + "{base=" + base + ", value=" + value + ", modifiers=" + modifiers + "}";
        }
    }
    private record MotionState(Vec3 velocity, boolean marked, boolean impulse, float strafe, float vertical, float forward) {
        static MotionState capture(Mob mob) {
            return new MotionState(mob.getDeltaMovement(), mob.hurtMarked, mob.hasImpulse, mob.xxa, mob.yya, mob.zza);
        }
        void restore(Mob mob) {
            mob.setDeltaMovement(velocity);
            mob.hurtMarked = marked;
            mob.hasImpulse = impulse;
            mob.xxa = strafe;
            mob.yya = vertical;
            mob.zza = forward;
        }
    }
    private static Map<Holder<Attribute>, AttributeState> attributes(Mob mob) {
        return attributes(mob, NATIVE_ATTRIBUTES);
    }
    private static Map<Holder<Attribute>, AttributeState> attributes(Mob mob, List<Holder<Attribute>> tracked) {
        Map<Holder<Attribute>, AttributeState> result = new LinkedHashMap<>();
        for (var attribute : tracked) result.put(attribute, AttributeState.capture(mob.getAttribute(attribute)));
        return Map.copyOf(result);
    }
    private static void assertAttributesRetained(GameTestHelper helper, Mob mob,
            Map<Holder<Attribute>, AttributeState> before, String context) {
        for (var entry : before.entrySet()) {
            var after = AttributeState.capture(mob.getAttribute(entry.getKey()));
            helper.assertTrue(entry.getValue().equals(after), context + " for " + entityDescription(mob)
                    + ", " + BuiltInRegistries.ATTRIBUTE.getKey(entry.getKey().value())
                    + ": before=" + entry.getValue() + ", after=" + after + ", health=" + mob.getHealth());
        }
    }
    private static void assertAttributeBasesRetained(GameTestHelper helper, Mob mob,
            Map<Holder<Attribute>, AttributeState> before) {
        for (var entry : before.entrySet()) {
            var after = AttributeState.capture(mob.getAttribute(entry.getKey()));
            helper.assertTrue(entry.getValue().owner == after.owner && entry.getValue().base == after.base,
                    "Equipment retains native attribute ownership and base for " + entityDescription(mob)
                            + ", " + BuiltInRegistries.ATTRIBUTE.getKey(entry.getKey().value())
                            + ": before=" + entry.getValue() + ", after=" + after + ", health=" + mob.getHealth());
        }
    }
    private static String entityDescription(Mob mob) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()) + "#" + mob.getId()
                + " (Level=" + mob.getPersistentData().getDouble("Level") + ")";
    }
    private static Map<Holder<Attribute>, Double> bases(Mob mob) {
        Map<Holder<Attribute>, Double> result = new LinkedHashMap<>();
        for (var attribute : NATIVE_ATTRIBUTES) {
            var present = mob.getAttribute(attribute);
            if (present != null) result.put(attribute, present.getBaseValue());
        }
        return Map.copyOf(result);
    }
    private static double horizontalDistanceSquared(Vec3 first, Vec3 second) {
        double x = first.x - second.x, z = first.z - second.z;
        return x * x + z * z;
    }
    private static void assertNativeBiped(GameTestHelper helper, Armature actual) {
        var expected = Armatures.BIPED.get();
        helper.assertTrue(actual != null && actual.getClass() == expected.getClass()
                        && actual.getJointNumber() == expected.getJointNumber(),
                "The body owns the pinned native BIPED armature class and declared joint count");
        // Pinned Armature.deepCopy adds Joint.EMPTY to its lookup map; whole JSON
        // exports therefore contain a sentinel absent from the source asset's joints.
        // Compare the actual articulated hierarchy and every bind matrix instead.
        assertJointTree(helper, actual, actual.rootJoint, expected.rootJoint, "BIPED");
    }
    private static void assertJointTree(GameTestHelper helper, Armature actualArmature,
            Joint actual, Joint expected, String parent) {
        String path = parent + "/" + expected.getName();
        helper.assertTrue(actual != null && actual.getName().equals(expected.getName()) && actual.getId() == expected.getId(),
                "The native BIPED joint retains its name, ID and parent: " + path);
        helper.assertTrue(actualArmature.searchJointByName(expected.getName()) == actual
                        && actualArmature.searchJointById(expected.getId()) == actual,
                "Both native lookup tables resolve the actual joint in the BIPED hierarchy: " + path);
        float[] observedMatrix = new float[16], expectedMatrix = new float[16];
        actual.getLocalTransform().store(FloatBuffer.wrap(observedMatrix));
        expected.getLocalTransform().store(FloatBuffer.wrap(expectedMatrix));
        for (int component = 0; component < 16; component++)
            helper.assertTrue(Float.isFinite(observedMatrix[component])
                            && Math.abs(observedMatrix[component] - expectedMatrix[component]) <= 1.0e-6F,
                    "Native BIPED bind matrix " + path + " component " + component
                            + ": expected " + expectedMatrix[component] + ", observed " + observedMatrix[component]);
        var observedChildren = actual.getSubJoints();
        var expectedChildren = expected.getSubJoints();
        helper.assertTrue(observedChildren.size() == expectedChildren.size(),
                "The native BIPED joint has the exact original child count: " + path);
        for (int child = 0; child < expectedChildren.size(); child++)
            assertJointTree(helper, actualArmature, observedChildren.get(child), expectedChildren.get(child), path);
    }
    private static void cleanup(GameTestHelper helper, Runnable action) {
        helper.testInfo.addListener(new GameTestListener() {
            private boolean closed;
            private void close() { if (!closed) { closed = true; action.run(); } }
            @Override public void testStructureLoaded(GameTestInfo info) {}
            @Override public void testPassed(GameTestInfo info, GameTestRunner runner) { close(); }
            @Override public void testFailed(GameTestInfo info, GameTestRunner runner) { close(); }
            @Override public void testAddedForRerun(GameTestInfo original, GameTestInfo next, GameTestRunner runner) { close(); }
        });
    }
}
