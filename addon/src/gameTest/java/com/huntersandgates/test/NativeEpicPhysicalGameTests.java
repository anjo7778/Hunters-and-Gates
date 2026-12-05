package com.huntersandgates.test;

import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyData;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.progression.NativeAttributeProjection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.procedures.StrengthUpdateProcedure;
import net.solocraft.util.PlayerVitalSync;
import yesman.epicfight.api.animation.property.AnimationProperty.AttackPhaseProperty;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.event.EpicFightEventHooks;
import yesman.epicfight.api.event.types.entity.DealDamageEvent;
import yesman.epicfight.api.event.types.entity.ModifyBaseDamageEvent;
import yesman.epicfight.api.utils.math.ValueModifier;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.registry.entries.EpicFightSkills;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.skill.weaponinnate.EviscerateSkill;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.capabilities.item.WeaponCapabilityPresets;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;
import yesman.epicfight.world.damagesource.ExtraDamageInstance;

/** Actual connected ticks, native skill requests, authored colliders, payment and native health. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeEpicPhysicalGameTests {
    private static final String PVP_BATCH = PvpBatchFixture.EPIC_PHYSICAL_BATCH;
    private enum Journey { PAYMENT, CALCULATORS, REFUSALS, UNDERFLOW, OFFHAND }
    private enum Mode { LEGACY, PLAIN, BASE_MULTIPLIER, BASE_SETTER, SOURCE_SETTER_SWEEP,
        MISSING_HEALTH, UNKNOWN_EXTRA, CHANGED_WRITE, SAME_ZERO, SESSION, PRE_PATCH_SESSION, NESTED }
    private record Plan(Mode mode, boolean innate) {}
    private static final Map<UUID, Fixture> LIVE = new LinkedHashMap<>();
    private static boolean nativeObservers;
    private static final ExtraDamageInstance.ExtraDamage UNKNOWN = new ExtraDamageInstance.ExtraDamage(
            (actor, item, target, amount, params) -> 37F, (world, item, component, amount, params) -> {});

    @BeforeBatch(batch = PVP_BATCH) public static void allowNativePvp(ServerLevel level) { PvpBatchFixture.enableAdaptive(level); }
    @AfterBatch(batch = PVP_BATCH) public static void restoreNativePvp(ServerLevel level) { PvpBatchFixture.restoreAdaptive(level); }

    @GameTest(template = "empty", batch = "huntersgates_epic_physical_payment", timeoutTicks = 700)
    public static void actualComboEarnsTheSinglePaidInnateAndContinuesItsNativeDamage(GameTestHelper helper) { run(helper, Journey.PAYMENT); }
    @GameTest(template = "empty", batch = "huntersgates_epic_physical_calculators", timeoutTicks = 700)
    public static void originalCalculatorsSettersAndKnownExtrasKeepTheirOwnTerms(GameTestHelper helper) { run(helper, Journey.CALCULATORS); }
    @GameTest(template = "empty", batch = "huntersgates_epic_physical_refusals", timeoutTicks = 900)
    public static void realInterveningWritesUnknownExtrasAndRestoredSessionsCannotBorrowContinuation(GameTestHelper helper) { run(helper, Journey.REFUSALS); }
    @GameTest(template = "empty", batch = PVP_BATCH, timeoutTicks = 700)
    public static void recoverableNativeUnderflowRejectsEvenAnIdenticalLaterZeroWrite(GameTestHelper helper) { run(helper, Journey.UNDERFLOW); }
    @GameTest(template = "empty", batch = "huntersgates_epic_physical_offhand", timeoutTicks = 700)
    public static void genuineDualCombosObserveTheOriginalOffhandSwapAndRestoreIt(GameTestHelper helper) { run(helper, Journey.OFFHAND); }

    private static void run(GameTestHelper helper, Journey journey) {
        Fixture fixture = new Fixture(helper, journey);
        PvpBatchFixture.observe(helper, journey == Journey.UNDERFLOW, fixture::close);
        try { fixture.open(); }
        catch (Throwable failure) { fixture.close(); throw failure instanceof RuntimeException runtime ? runtime : new IllegalStateException(failure); }
        helper.onEachTick(() -> {
            if (fixture.closed) return;
            try { fixture.tick(); }
            catch (Throwable failure) {
                try { fixture.save(); } catch (Throwable suppressed) { failure.addSuppressed(suppressed); }
                try { fixture.close(); } catch (Throwable suppressed) { failure.addSuppressed(suppressed); }
                throw failure instanceof RuntimeException runtime ? runtime : new IllegalStateException(failure);
            }
        });
    }

    private static final class Actor {
        final TestHunters owner;
        int ticks;
        Actor(TestHunters owner) { this.owner = owner; }
        ServerPlayer player() { return owner.player; }
    }
    private static final class Step {
        final Plan plan;
        final LivingEntity target;
        final float initialHealth;
        final int createdTick;
        final List<Hit> hits = new ArrayList<>();
        final List<Runnable> restorations = new ArrayList<>();
        final ListTag animationEnds = new ListTag();
        final CompoundTag proof = new CompoundTag();
        int requestTick = -1;
        int stackBefore, stackAfter;
        float resourceBefore, resourceAfter;
        NativeAttributeProjection.Sample attack;
        CompoundTag attackOwner;
        float critical = 1, attackReadiness = Float.NaN;
        boolean invalidated, restored, locationCallback, nestedCall;
        Object requestedAnimation;
        ItemStack mainAtRequest, offhandAtRequest;
        boolean requestedAnimationEnded, interruptedAnimation;
        float nestedResult, nestedInput;
        CompoundTag nestedCalculator;
        Step(Plan plan, LivingEntity target, int tick) {
            this.plan = plan; this.target = target; this.initialHealth = target.getHealth(); this.createdTick = tick;
        }
    }
    private static final class Hit {
        final Step step;
        final EpicFightDamageSource source;
        final DamageContainer container;
        final int tick;
        final float original, sharedInput, beforeHealth, critical, attackReadiness;
        final double attackRaw, attackNative, defenseRaw, defenseNative;
        final int sweepingLevel;
        final double attributePart;
        final boolean offhand;
        ModifyBaseDamageEvent baseEvent;
        float sharedOutput = Float.NaN, enteringEpic = Float.NaN, baseInput = Float.NaN, sourceInput = Float.NaN, finalPre = Float.NaN, settled = Float.NaN;
        double nativeBaseline = Double.NaN, additional = Double.NaN;
        CompoundTag baseFields, sourceFields;
        final CompoundTag targetBefore, attackOwner;
        CompoundTag calculationTarget, targetAfter, sourceOwner;
        boolean laterWrite;
        Hit(Fixture fixture, LivingDamageEvent.Pre event, EpicFightDamageSource source) {
            step = fixture.step; this.source = source; container = event.getContainer(); tick = fixture.actor().ticks;
            original = event.getOriginalDamage(); sharedInput = event.getNewDamage(); beforeHealth = event.getEntity().getHealth();
            critical = step.critical; attackReadiness = step.attackReadiness;
            var sample = step.attack;
            fixture.check(sample != null && sample.unsanitized() > sample.sanitized(), "Original active-hand attribute was observed before this native attack");
            attackRaw = sample.unsanitized(); attackNative = sample.sanitized();
            attributePart = (float) ((float) sample.sanitized() * step.critical);
            var defender = event.getEntity() instanceof ServerPlayer player ? fixture.sample(player, Attributes.MAX_HEALTH) : null;
            defenseRaw = defender == null ? 1 : defender.unsanitized(); defenseNative = defender == null ? 1 : defender.sanitized();
            sweepingLevel = source.getUsedItem().getEnchantmentLevel(fixture.level.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                    .getHolderOrThrow(Enchantments.SWEEPING_EDGE));
            offhand = source.getUsedItem() == step.offhandAtRequest && !step.offhandAtRequest.isEmpty();
            fixture.check(source.getUsedItem() == (offhand ? step.offhandAtRequest : step.mainAtRequest)
                            && fixture.player().getMainHandItem() == (offhand ? step.offhandAtRequest : step.mainAtRequest)
                            && fixture.player().getOffhandItem() == (offhand ? step.mainAtRequest : step.offhandAtRequest),
                    "The exact original source and active hand slots observe the native temporary offhand swap");
            targetBefore = targetOwner(event.getEntity()); attackOwner = step.attackOwner.copy();
        }
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final Journey journey;
        final ServerLevel level;
        final List<Actor> actors = new ArrayList<>();
        final List<Mob> targets = new ArrayList<>();
        final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        final Map<Long, Boolean> tickets = new LinkedHashMap<>();
        final List<Runnable> restorations = new ArrayList<>();
        final Map<DamageContainer, Hit> hits = new IdentityHashMap<>();
        final ListTag completed = new ListTag();
        final Observer observer = new Observer(this);
        final NativeEpicPhysicalDamageTrace damageTrace = new NativeEpicPhysicalDamageTrace();
        final CompoundTag evidence = new CompoundTag();
        PolicyScope policy;
        Step step;
        Hit currentHit;
        List<Plan> plans;
        Vec3 origin;
        Path path;
        int index;
        boolean registered, closed, noChargeChecked;
        int paidRequests;
        boolean sawOffhand;
        EpicFightDamageSource reusedSource;
        LivingEntity reusedTarget;
        ModifyBaseDamageEvent reusedBaseEvent;
        float reusedBase = Float.NaN;
        float reusedOriginal = Float.NaN, reusedFinalPre = Float.NaN, reusedPost = Float.NaN;
        Fixture(GameTestHelper helper, Journey journey) { this.helper = helper; this.journey = journey; level = helper.getLevel(); }
        Actor actor() { return actors.getFirst(); }
        ServerPlayer player() { return actor().player(); }
        ServerPlayerPatch patch() { return EpicFightCapabilities.getEntityPatch(player(), ServerPlayerPatch.class); }
        void check(boolean condition, String message) { helper.assertTrue(condition, message); }

        void open() throws Exception {
            policy = new PolicyScope(level.getServer());
            rule(GameRules.RULE_DOMOBSPAWNING, false); rule(GameRules.RULE_NATURAL_REGENERATION, false);
            var point = helper.absolutePos(new BlockPos(8, 2, 8)); origin = Vec3.atBottomCenterOf(point);
            for (int x = -5; x <= 5; x++) for (int z = -5; z <= 6; z++) for (int y = -1; y <= 4; y++) {
                var pos = point.offset(x, y, z); blocks.put(pos, level.getBlockState(pos)); force(new ChunkPos(pos));
                level.setBlock(pos, y == -1 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            addActor(origin, false);
            if (journey == Journey.UNDERFLOW) addActor(origin.add(0, 0, 1.7), true);
            plans = switch (journey) {
                case PAYMENT -> List.of(new Plan(Mode.LEGACY, false), new Plan(Mode.LEGACY, true), new Plan(Mode.PLAIN, false), new Plan(Mode.PLAIN, true));
                case CALCULATORS -> List.of(new Plan(Mode.BASE_MULTIPLIER, false), new Plan(Mode.BASE_SETTER, false),
                        new Plan(Mode.SOURCE_SETTER_SWEEP, false), new Plan(Mode.PLAIN, false), new Plan(Mode.MISSING_HEALTH, false));
                case REFUSALS -> List.of(new Plan(Mode.CHANGED_WRITE, false), new Plan(Mode.UNKNOWN_EXTRA, false),
                        new Plan(Mode.NESTED, false), new Plan(Mode.SESSION, false), new Plan(Mode.PRE_PATCH_SESSION, false), new Plan(Mode.PLAIN, false));
                case UNDERFLOW -> List.of(new Plan(Mode.PLAIN, false), new Plan(Mode.SAME_ZERO, false), new Plan(Mode.PLAIN, false));
                case OFFHAND -> List.of(new Plan(Mode.PLAIN, false), new Plan(Mode.PLAIN, false), new Plan(Mode.PLAIN, false), new Plan(Mode.PLAIN, false));
            };
            LIVE.put(player().getUUID(), this); registerNativeObservers();
            NeoForge.EVENT_BUS.register(observer); registered = true;
            path = Path.of("native-epic-physical-proof", journey.name().toLowerCase(java.util.Locale.ROOT) + "-" + player().getUUID() + ".nbt");
            Files.createDirectories(path.getParent());
            evidence.putString("entry", "Actual original SkillContainer.requestCasting, real connected ticks and authored collider; controlled initial equipment/stats");
            evidence.putString("combo_cost", "Pinned original default combo resource NONE; native charge, exhaustion and weapon wear remain original");
        }

        void addActor(Vec3 position, boolean defender) {
            var hunter = TestHunters.opposing(helper); var actor = new Actor(hunter); actors.add(actor);
            hunter.observeNativePresences(); hunter.player.setGameMode(GameType.SURVIVAL);
            hunter.player.connection.getConnection().setupInboundProtocol(GameProtocols.SERVERBOUND_TEMPLATE.bind(
                    RegistryFriendlyByteBuf.decorator(level.registryAccess(), hunter.player.connection.getConnectionType())), hunter.player.connection);
            hunter.player.connection.teleport(position.x, position.y, position.z, defender ? 180 : 0, 0);
            var state = hunter.state(); state.Player = false; state.systemReleased = false; state.Level = 6; state.prevLevel = 6; state.Xp = 0;
            state.Strength = (2 * ((RangedAttribute) Attributes.ATTACK_DAMAGE.value()).getMaxValue() - 1) / .075;
            state.Vitality = 100; state.Intelligence = 20; state.MP = 100; state.SkillPoints = 7; state.HunterRank = 3; state.ranking = "B";
            PlayerVitalSync.applyDerivedAttributes(hunter.player); StrengthUpdateProcedure.execute(level, hunter.player);
            if (!defender) {
                var sword = new ItemStack(Items.IRON_SWORD);
                sword.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SWEEPING_EDGE), 3);
                hunter.player.setItemInHand(InteractionHand.MAIN_HAND, sword);
                if (journey == Journey.OFFHAND) hunter.player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.IRON_SWORD));
            }
            if (journey == Journey.UNDERFLOW) {
                var type = defender ? Attributes.MAX_HEALTH : Attributes.ATTACK_DAMAGE;
                double ceiling = ((RangedAttribute) type.value()).getMaxValue();
                double additional = Math.scalb(ceiling, 192);
                check(Double.isFinite(additional) && additional > ceiling, "Disclosed original finite attribute modifier for a recoverable underflow prerequisite");
                hunter.player.getAttribute(type).addTransientModifier(new AttributeModifier(key(defender ? "epic_fixture_durability" : "epic_fixture_strength"),
                        additional, AttributeModifier.Operation.ADD_VALUE));
                hunter.player.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            }
            hunter.player.setHealth(hunter.player.getMaxHealth());
            hunter.acknowledgeNativeTeleports(); hunter.observeNativePlayerTicks();
        }

        void tick() throws Exception {
            for (var actor : actors) actor.owner.acknowledgeNativeTeleports();
            if (!ready()) return;
            var patch = patch(); check(patch != null, "The actual canonical player has the original Epic Fight patch");
            patch.toEpicFightMode(false);
            if (!noChargeChecked) {
                var innate = patch.getSkill(SkillSlots.WEAPON_INNATE);
                if (innate == null || !innate.hasSkill() || innate.onReplaceCooldown() || !patch.getEntityState().canUseSkill()) return;
                check(innate.getStack() == 0 && innate.getResource() == 0, "No initial native charge or stack is fabricated");
                var animation = patch.getServerAnimator().animationPlayer.getRealAnimation();
                check(!innate.requestCasting(patch, new CompoundTag()) && innate.getStack() == 0 && innate.getResource() == 0
                                && patch.getServerAnimator().animationPlayer.getRealAnimation() == animation,
                        "A single real uncharged innate request refuses without spending or starting an animation");
                noChargeChecked = true;
            }
            if (step == null) {
                if (index == plans.size()) { finish(); return; }
                beginStep(plans.get(index)); return;
            }
            if (step.requestTick < 0) {
                if (actor().ticks - step.createdTick < (journey == Journey.OFFHAND ? 1 : 3)) return;
                if (!patch.getEntityState().canBasicAttack() || patch.getEntityState().attacking()
                        || step.plan.innate() && !patch.getEntityState().canUseSkill()) return;
                var oldPosition = new Vec3(patch.getXOld(), patch.getYOld(), patch.getZOld());
                if (oldPosition.distanceToSqr(player().position()) > .000001 || !player().onGround()) return;
                request(); return;
            }
            check(actor().ticks - step.requestTick < 100, "Authored native animation must collide and finish without an injected hit: "
                    + step.plan + " actual=" + patch.getServerAnimator().animationPlayer.getRealAnimation()
                    + " actor=" + player().position() + " target=" + step.target.position() + " hits=" + step.hits.size()
                    + " nativeEnds=" + step.animationEnds);
            if (step.hits.isEmpty() || actor().ticks <= step.hits.getLast().tick || patch.getEntityState().attacking()
                    || !patch.getEntityState().canBasicAttack()) return;
            if (step.hits.stream().anyMatch(hit -> !Float.isFinite(hit.finalPre))) return;
            // A paid innate can reserve a second authored animation from the first
            // animation's real END callback. Wait for the original animator to
            // exhaust that chain. Only the earlier dual combos deliberately use
            // their original cancel window to request the next genuine combo.
            if (requiresNativeEnd() && (patch.getServerAnimator().animationPlayer.getRealAnimation().get() != Animations.EMPTY_ANIMATION
                    || !step.requestedAnimationEnded)) return;
            completeStep();
        }

        boolean requiresNativeEnd() { return journey != Journey.OFFHAND || index == plans.size() - 1; }

        boolean ready() throws ReflectiveOperationException {
            var spawn = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime"); spawn.setAccessible(true);
            for (var actor : actors) if (actor.ticks < 70 || actor.player().tickCount <= 0
                    || spawn.getInt(actor.player()) > 0 || !level.isPositionEntityTicking(actor.player().blockPosition())) return false;
            return true;
        }

        void beginStep(Plan plan) {
            policy.enabled(plan.mode() != Mode.LEGACY);
            LivingEntity target;
            if (journey == Journey.UNDERFLOW) target = actors.get(1).player();
            else if (journey == Journey.OFFHAND && !targets.isEmpty() || plan.mode() == Mode.MISSING_HEALTH) target = targets.getLast();
            else {
                for (var mob : targets) if (!mob.isRemoved()) mob.discard();
                target = enemy(origin.add(0, 0, 1.7), false);
                player().connection.teleport(origin.x, origin.y, origin.z, 0, 0);
            }
            damageTrace.watch(target);
            step = new Step(plan, target, actor().ticks);
            damageTrace.boundary("STEP_CREATED", target, damageContext(target, null));
            step.proof.putString("mode", plan.mode().name()); step.proof.putBoolean("innate", plan.innate());
            step.proof.putUUID("target", target.getUUID()); step.proof.putFloat("initial_health", target.getHealth());
            patch().setModelYRot(0, true); patch().setAttackTarget(target);
        }

        void request() throws Exception {
            var patch = patch(); var innate = patch.getSkill(SkillSlots.WEAPON_INNATE);
            step.stackBefore = innate.getStack(); step.resourceBefore = innate.getResource();
            var container = patch.getSkill(step.plan.innate() ? SkillSlots.WEAPON_INNATE : SkillSlots.COMBO_ATTACKS);
            check(container != null && container.hasSkill(), "The original equipped native skill container exists");
            if (step.plan.innate()) check(step.stackBefore > 0, "Earlier actual native combo damage earned this matching innate's spendable stack");
            step.requestTick = actor().ticks;
            step.proof.putInt("actual_request_tick", step.requestTick);
            step.proof.putString("native_skill", container.getSkill().toString());
            step.proof.putFloat("stamina_before_request", patch.getStamina());
            step.proof.putInt("weapon_wear_before_request", player().getMainHandItem().getDamageValue());
            step.mainAtRequest = player().getMainHandItem(); step.offhandAtRequest = player().getOffhandItem();
            step.proof.put("native_innate_before_request", skillOwner(innate));
            step.proof.put("native_actor_before_request", player().saveWithoutId(new CompoundTag()));
            step.proof.put("selected_policy_owner", policy.selected.save(new CompoundTag(), level.registryAccess()));
            damageTrace.boundary("REQUEST_BEFORE", step.target, damageContext(step.target, null));
            check(container.requestCasting(patch, new CompoundTag()), "Exactly one original skill request admits " + step.plan);
            damageTrace.boundary("REQUEST_AFTER", step.target, damageContext(step.target, null));
            step.proof.put("native_innate_after_request", skillOwner(innate));
            step.stackAfter = innate.getStack(); step.resourceAfter = innate.getResource();
            if (step.plan.innate()) {
                check(step.stackAfter == step.stackBefore - 1, "The actual original innate request consumes exactly one earned stack"); paidRequests++;
            }
            step.requestedAnimation = patch.getServerAnimator().animationPlayer.getRealAnimation();
            step.proof.putString("requested_real_animation", step.requestedAnimation.toString());
            if (step.plan.mode() == Mode.PRE_PATCH_SESSION) installLocationInvalidation();
        }

        @SuppressWarnings({"unchecked", "rawtypes"}) void installLocationInvalidation() throws Exception {
            var actual = patch().getServerAnimator().animationPlayer.getRealAnimation().get();
            check(actual instanceof AttackAnimation, "The accepted original combo selects its real authored AttackAnimation");
            var field = AttackAnimation.class.getDeclaredField("phases"); field.setAccessible(true);
            var phases = (AttackAnimation.Phase[]) field.get(actual);
            check(phases.length > 0 && phases.length <= 16, "Bounded original authored phases");
            var rejected = enemy(origin.add(3, 0, 0), true);
            Step owner = step;
            for (var phase : phases) {
                Function<LivingEntityPatch<?>, Vec3> before = (Function) phase.getProperty(AttackPhaseProperty.SOURCE_LOCATION_PROVIDER).orElse(null);
                Function<LivingEntityPatch<?>, Vec3> wrapper = nativePatch -> {
                    if (step == owner && nativePatch.getOriginal() == player() && !owner.locationCallback) {
                        owner.locationCallback = true;
                        var index = playerIndex(); check(index.remove(player().getUUID()) == player(), "Actual pre-patch canonical entry is removed only in this controlled callback");
                        try { player().attack(rejected); owner.invalidated = true; }
                        finally { index.put(player().getUUID(), player()); owner.restored = true; }
                        check(rejected.getHealth() == rejected.getMaxHealth(), "The actual nested original attack is rejected by its invulnerable native target");
                    }
                    return before == null ? ((LivingEntity) nativePatch.getOriginal()).position() : before.apply(nativePatch);
                };
                phase.addProperty(AttackPhaseProperty.SOURCE_LOCATION_PROVIDER, wrapper);
                owner.restorations.add(() -> {
                    if (phase.getProperty(AttackPhaseProperty.SOURCE_LOCATION_PROVIDER).orElse(null) == wrapper) {
                        if (before == null) phase.removeProperty(AttackPhaseProperty.SOURCE_LOCATION_PROVIDER);
                        else phase.addProperty(AttackPhaseProperty.SOURCE_LOCATION_PROVIDER, before);
                    }
                });
            }
        }

        void completeStep() throws Exception {
            damageTrace.boundary("COMPLETE_BEFORE_ASSERTIONS", step.target, damageContext(step.target, null));
            check(patch().getEpicFightDamageSource() == null, "Original patch cleanup clears its source after the native call");
            check(player().getMainHandItem() == step.mainAtRequest && player().getOffhandItem() == step.offhandAtRequest,
                    "The original patch restores both exact equipped item identities after all actual native hits");
            if (requiresNativeEnd()) check(step.requestedAnimationEnded && !step.interruptedAnimation && !step.animationEnds.isEmpty(),
                    "The actual requested native animation and any reserved follow-up finish through their original END callbacks");
            var innate = patch().getSkill(SkillSlots.WEAPON_INNATE);
            var rows = new ListTag();
            for (var hit : step.hits) {
                boolean continued = switch (step.plan.mode()) {
                    case LEGACY, UNKNOWN_EXTRA, CHANGED_WRITE, SAME_ZERO, SESSION, PRE_PATCH_SESSION -> false;
                    default -> true;
                };
                verifyExpected(hit, continued);
                sawOffhand |= hit.offhand;
                rows.add(hitProof(hit));
            }
            if (step.plan.mode() == Mode.SESSION || step.plan.mode() == Mode.PRE_PATCH_SESSION)
                check(step.invalidated && step.restored && playerIndex().get(player().getUUID()) == player(),
                        "The actual invalid canonical session was observed and restored inside this exact native collision");
            if (step.plan.mode() == Mode.PRE_PATCH_SESSION) check(step.locationCallback, "Actual native source-location callback ran before patch.attack");
            if (step.plan.mode() == Mode.NESTED) check(step.nestedCall, "The real native event invoked an unscoped public source calculation");
            if (step.plan.mode() == Mode.SAME_ZERO) {
                check(step.hits.stream().allMatch(hit -> bits(hit.sharedOutput, 0) && bits(hit.enteringEpic, 0)
                                && bits(hit.finalPre, 0) && hit.laterWrite),
                        "A real identical zero write retires the recovered component despite unchanged raw baseline bits");
                check(bits(step.target.getHealth(), step.initialHealth), "The refused recovery cannot bypass that actual zeroing defense");
            } else {
                check(step.hits.stream().anyMatch(hit -> Float.isFinite(hit.settled) && hit.settled > 0)
                                && step.target.getHealth() < step.initialHealth,
                        "Actual authored collider damage reaches original Post and native health");
            }
            // A genuine request can synchronously produce its authored collider
            // hit before requestCasting returns. The independent charge baseline
            // is therefore the original pre-request balance, not the already-earned
            // post-request balance. Actual hit, Post and HP settlement are verified
            // above before admitting this newly earned payment prerequisite.
            if (!step.plan.innate() && journey == Journey.PAYMENT)
                check(innate.getStack() > step.stackBefore && innate.getStack() > 0,
                        "This real eligible native combo increases the original pre-request stack, without borrowing an earlier charge");
            if (journey == Journey.UNDERFLOW && step.plan.mode() == Mode.PLAIN)
                check(step.hits.stream().allMatch(hit -> bits(hit.sharedOutput, 0) && hit.finalPre > 0),
                        "The actual shared baseline underflows while the supported recovered native component survives");
            step.proof.put("hits", rows); step.proof.putInt("stack_before_request", step.stackBefore); step.proof.putInt("stack_after_request", step.stackAfter);
            step.proof.putFloat("resource_before_request", step.resourceBefore); step.proof.putFloat("resource_after_request", step.resourceAfter);
            step.proof.putInt("stack_after_actual_hits", innate.getStack()); step.proof.putFloat("resource_after_actual_hits", innate.getResource());
            step.proof.put("native_innate_after_actual_hits", skillOwner(innate));
            step.proof.put("native_actor_after_actual_hits", player().saveWithoutId(new CompoundTag()));
            step.proof.putFloat("final_health", step.target.getHealth()); step.proof.putFloat("stamina_after_native_ticks", patch().getStamina());
            step.proof.putInt("weapon_wear_after_hits", player().getMainHandItem().getDamageValue());
            step.proof.putBoolean("observed_session_invalidity", step.invalidated); step.proof.putBoolean("session_restored", step.restored);
            step.proof.putBoolean("pre_patch_native_callback", step.locationCallback); step.proof.putBoolean("nested_public_calculation", step.nestedCall);
            if (step.nestedCall) {
                step.proof.putFloat("nested_actual_input", step.nestedInput);
                step.proof.putFloat("nested_actual_result", step.nestedResult);
                step.proof.put("nested_actual_calculator", step.nestedCalculator.copy());
            }
            step.proof.put("native_animation_ends", step.animationEnds.copy());
            step.proof.putBoolean("requested_animation_ended_naturally", step.requestedAnimationEnded);
            step.proof.putBoolean("original_combo_cancel_window", !requiresNativeEnd());
            completed.add(step.proof.copy());
            damageTrace.boundary("COMPLETE_AFTER_ASSERTIONS", step.target, damageContext(step.target, null));
            for (var restore : step.restorations) restore.run();
            if (journey == Journey.REFUSALS && index == plans.size() - 1) sourceReuseControl(step.hits.getFirst().source);
            index++; step = null; currentHit = null; save();
        }

        void verifyExpected(Hit hit, boolean continued) throws Exception {
            check(hit.baseEvent != null, "The actual original base-damage event was observed");
            check(hit.baseFields != null && hit.sourceFields != null && hit.sourceOwner != null
                            && hit.calculationTarget != null && hit.targetAfter != null,
                    "Original calculator, source and Pre/Post owner snapshots were observed inside the actual hit");
            float base = calculate(hit.baseFields, hit.enteringEpic);
            float nativeDamage = calculate(hit.sourceFields, base);
            double delta = hit.sharedInput * (hit.attributePart / hit.original)
                    * (hit.attackRaw / hit.attackNative - 1) / Math.max(1, hit.defenseRaw / hit.defenseNative);
            double baseDelta = Float.isNaN(hit.baseFields.getFloat("set")) ? delta * hit.baseFields.getFloat("multiply") : 0;
            double finalDelta = Float.isNaN(hit.sourceFields.getFloat("set")) ? baseDelta * hit.sourceFields.getFloat("multiply") : 0;
            @SuppressWarnings("unchecked") var extras = (Set<ExtraDamageInstance>) read(hit.source, "extraDamages");
            check(extras.size() <= 8, "Bounded actual original source extras");
            for (var extra : extras) {
                Object definition = read(extra, "calculator"); float bonus;
                if (definition == ExtraDamageInstance.SWEEPING_EDGE_ENCHANTMENT) {
                    float ratio = hit.sweepingLevel > 0 ? (float) hit.sweepingLevel / ((float) hit.sweepingLevel + 1F) : 0;
                    bonus = base * ratio; finalDelta += baseDelta * ratio;
                } else if (definition == ExtraDamageInstance.EVISCERATE_LOST_HEALTH) {
                    int tier = hit.source.getUsedItem().getItem() instanceof TieredItem item ? WeaponCapabilityPresets.vanillaTierToLevel(item.getTier()) : 0;
                    float coefficient = extra.getParams()[0] + .05F * tier;
                    bonus = Math.min((hit.step.target.getMaxHealth() - hit.beforeHealth) * coefficient,
                            ((EviscerateSkill) EpicFightSkills.EVISCERATE.get()).getDamageCap());
                    if (step.plan.mode() == Mode.MISSING_HEALTH)
                        check(bonus > 0, "The actual missing-health extra uses health lost in the preceding real native combo");
                } else if (definition == UNKNOWN) bonus = 37;
                else throw new IllegalStateException("Unexpected unmeasured native extra " + definition);
                nativeDamage += bonus;
            }
            hit.nativeBaseline = nativeDamage; hit.additional = continued ? finalDelta : 0;
            near(hit.finalPre, nativeDamage + hit.additional, "Independently observed native calculator fields and actual component ownership for " + step.plan.mode());
            if (continued && step.plan.mode() != Mode.BASE_SETTER) check(hit.additional > 0 && hit.finalPre > nativeDamage,
                    "This positive control actually carries excess Strength through the original native route");
            if (step.plan.mode() == Mode.BASE_SETTER) check(hit.additional == 0, "Finite original base setter erases all input-dependent continuation");
            if (step.plan.mode() == Mode.SOURCE_SETTER_SWEEP) check(!Float.isNaN(hit.sourceFields.getFloat("set")) && hit.additional > 0,
                    "The source setter erases its own derivative while the native sweeping extra still depends on the base input");
            if (step.plan.mode() == Mode.NESTED) near(step.nestedResult, calculate(step.nestedCalculator, step.nestedInput),
                    "A direct nested public source calculation cannot borrow the later actual caller permit");
        }

        void sourceReuseControl(EpicFightDamageSource oldSource) throws Exception {
            var target = enemy(origin.add(3, 0, 2), false);
            float before = target.getHealth();
            var originalBefore = targetOwner(target);
            check(((Set<?>) read(oldSource, "extraDamages")).isEmpty(), "The retained actual ordinary combo source has no independent extra-damage callback");
            reusedSource = oldSource; reusedTarget = target; reusedBase = Float.NaN;
            try { check(target.hurt(oldSource, 9), "The actual native owner admits a later unscoped reused-source hit"); }
            finally { reusedSource = null; reusedTarget = null; }
            float after = target.getHealth(); check(after < before, "Unscoped source control reaches original health");
            check(Float.isFinite(reusedBase) && reusedBase > 0, "The actual later native base event was observed without replaying its callbacks");
            float expected = calculate(calculator(read(oldSource, "modifiedDamageCalculator")), reusedBase);
            check(bits(after, Math.max(0F, before - expected)), "A formerly admitted source retains only its actual later native calculator result and original float health subtraction");
            check(reusedBaseEvent != null && Float.isFinite(reusedFinalPre) && Float.isFinite(reusedPost),
                    "The later unscoped control retains its own actual base, Pre and Post observations");
            evidence.putFloat("reused_source_actual_native_base", reusedBase);
            evidence.putFloat("reused_source_fixture_expected_final", expected);
            evidence.putFloat("reused_source_actual_health_loss", before - after);
            var reused = new CompoundTag(); reused.putFloat("original_hurt_input", reusedOriginal);
            reused.putFloat("base_input", reusedBaseEvent.getBaseDamage()); reused.putFloat("final_pre", reusedFinalPre);
            reused.putFloat("actual_post", reusedPost);
            reused.put("base_calculator", calculator(read(reusedBaseEvent, "modifiedDamageCalculator")));
            reused.put("source_calculator", calculator(read(oldSource, "modifiedDamageCalculator")));
            reused.put("source", sourceOwner(this, oldSource)); reused.put("target_before", originalBefore);
            reused.put("target_after", targetOwner(target)); evidence.put("original_reused_hit", reused);
        }

        void finish() throws Exception {
            if (journey == Journey.PAYMENT) check(paidRequests == 2, "Both native comparison innates used independently earned charge and one original spend");
            if (journey == Journey.OFFHAND) check(sawOffhand, "The genuine original combo sequence actually selected the offhand native damage path");
            check(player().getMainHandItem().is(Items.IRON_SWORD), "Original native attack cleanup retains the equipped weapon");
            evidence.putBoolean("completed", true); evidence.putInt("paid_native_requests", paidRequests); evidence.putBoolean("observed_offhand", sawOffhand);
            save(); close(); helper.succeed();
        }

        Mob enemy(Vec3 point, boolean invulnerable) {
            var mob = EntityType.HUSK.create(level); check(mob != null, "Original native target factory");
            mob.setNoAi(true); mob.setPos(point); mob.setInvulnerable(invulnerable);
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200_000); mob.setHealth(mob.getMaxHealth());
            mob.getAttribute(Attributes.ARMOR).setBaseValue(0); mob.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0);
            mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            damageTrace.watch(mob); damageTrace.boundary("TARGET_BEFORE_JOIN", mob, damageContext(mob, null));
            check(level.addFreshEntity(mob), "Actual native target joins the original level"); targets.add(mob);
            damageTrace.boundary("TARGET_AFTER_JOIN", mob, damageContext(mob, null)); return mob;
        }
        NativeAttributeProjection.Sample sample(ServerPlayer actor, Holder<Attribute> type) {
            var attribute = actor.getAttribute(type); double value = attribute.getValue();
            check((Object) attribute instanceof NativeAttributeProjection, "Original attribute sanitizer observation exists");
            var sample = ((NativeAttributeProjection) (Object) attribute).hg$physicalProjection();
            check(sample != null && Double.doubleToRawLongBits(sample.sanitized()) == Double.doubleToRawLongBits(value), "Same actual native attribute cache");
            return sample;
        }
        @SuppressWarnings("unchecked") Map<UUID, ServerPlayer> playerIndex() {
            try { return (Map<UUID, ServerPlayer>) read(player().server.getPlayerList(), "playersByUUID"); }
            catch (Exception failure) { throw new IllegalStateException(failure); }
        }
        void force(ChunkPos chunk) {
            if (tickets.containsKey(chunk.toLong())) return;
            boolean before = level.getForcedChunks().contains(chunk.toLong()); tickets.put(chunk.toLong(), before);
            if (!before) level.setChunkForced(chunk.x, chunk.z, true); level.getChunk(chunk.x, chunk.z);
        }
        void rule(GameRules.Key<GameRules.BooleanValue> key, boolean value) {
            var rule = level.getGameRules().getRule(key); boolean before = rule.get();
            restorations.add(() -> rule.set(before, level.getServer())); rule.set(value, level.getServer());
        }
        void near(double actual, double expected, String message) {
            check(Double.isFinite(actual) && Double.isFinite(expected) && Math.abs(actual - expected) <= Math.max(.001, Math.abs(expected) * .00002),
                    message + ": actual=" + actual + " expected=" + expected);
        }
        CompoundTag damageContext(LivingEntity target, DamageSource source) {
            var context = new CompoundTag();
            context.putString("journey", journey.name()); context.putInt("step_index", index);
            context.putInt("actual_connected_player_ticks", actors.isEmpty() ? 0 : actor().ticks);
            if (!actors.isEmpty()) { context.putUUID("actor", player().getUUID()); context.putInt("actor_identity_hash", System.identityHashCode(player())); }
            context.putInt("actor_native_ticks", actors.isEmpty() ? 0 : player().tickCount);
            context.putBoolean("step_present", step != null);
            if (step != null) {
                context.putString("mode", step.plan.mode().name()); context.putBoolean("innate", step.plan.innate());
                context.putUUID("selected_target", step.target.getUUID()); context.putInt("request_tick", step.requestTick);
                context.putBoolean("request_item_captured", step.mainAtRequest != null);
            }
            String classification = source == null ? "boundary_without_damage_source"
                    : step == null || target != step.target ? "outside_current_selected_target"
                    : step.requestTick < 0 || step.mainAtRequest == null ? "before_selected_request"
                    : source.getEntity() != player() ? "outside_selected_source_owner"
                    : !(source instanceof EpicFightDamageSource) ? "outside_selected_epic_source_class"
                    : "selected_epic_candidate";
            context.putString("observation_classification", classification);
            context.putBoolean("selected_epic_candidate", classification.equals("selected_epic_candidate"));
            return context;
        }
        void traceDamage(String stage, LivingEntity target, DamageSource source, DamageContainer container,
                         float original, float current, Boolean cancelled) {
            try {
                if (damageTrace.watches(target)) damageTrace.damage(stage, target, source, container, original, current, cancelled,
                        damageContext(target, source));
            } catch (RuntimeException failure) { damageTrace.observationError(failure); }
        }
        void save() throws Exception {
            if (path == null) return;
            try {
                var tag = evidence.copy(); tag.putInt("schema", 2); tag.putString("journey", journey.name()); tag.putUUID("actor", player().getUUID());
                tag.putInt("actual_connected_player_ticks", actor().ticks); tag.putInt("native_entity_ticks", player().tickCount);
                tag.put("completed_steps", completed.copy());
                if (step != null) {
                    var pending = step.proof.copy(); var rows = new ListTag(); for (var hit : step.hits) rows.add(hitProof(hit));
                    pending.put("hits", rows); tag.put("pending_step", pending);
                }
                NbtIo.writeCompressed(tag, path);
            } finally {
                // Independent diagnostics survive an original-proof write failure and precede fixture cleanup.
                damageTrace.save(path, damageContext(step == null ? null : step.target, null));
            }
        }
        public void close() {
            if (closed) return;
            try { save(); } catch (Exception failure) { com.mojang.logging.LogUtils.getLogger().error("Could not retain Epic fixture evidence", failure); }
            closed = true; if (!actors.isEmpty()) LIVE.remove(player().getUUID(), this);
            var cleanups = new ArrayList<Runnable>();
            if (registered) cleanups.add(() -> NeoForge.EVENT_BUS.unregister(observer));
            if (step != null) cleanups.addAll(step.restorations);
            for (var target : targets) cleanups.add(target::discard);
            for (var actor : actors) cleanups.add(actor.owner::close);
            for (int i = restorations.size() - 1; i >= 0; i--) cleanups.add(restorations.get(i));
            blocks.forEach((point, state) -> cleanups.add(() -> level.setBlock(point, state, 3)));
            tickets.forEach((key, original) -> { if (!original) cleanups.add(() -> level.setChunkForced(ChunkPos.getX(key), ChunkPos.getZ(key), false)); });
            if (policy != null) cleanups.add(policy::close);
            PvpBatchFixture.cleanupAll(cleanups.toArray(Runnable[]::new));
        }
    }

    private static final class Observer {
        final Fixture fixture;
        Observer(Fixture fixture) { this.fixture = fixture; }
        @SubscribeEvent(priority = EventPriority.LOWEST) public void playerTick(PlayerTickEvent.Post event) {
            for (var actor : fixture.actors) if (event.getEntity() == actor.player()) actor.ticks++;
        }
        @SubscribeEvent(priority = EventPriority.LOWEST) public void attack(AttackEntityEvent event) {
            var step = fixture.step;
            if (step != null && step.requestTick >= 0 && step.mainAtRequest != null
                    && event.getEntity() == fixture.player() && event.getTarget() == step.target) {
                step.attack = fixture.sample(fixture.player(), Attributes.ATTACK_DAMAGE);
                step.attackOwner = attributeOwner(fixture.player(), Attributes.ATTACK_DAMAGE);
                step.attackReadiness = fixture.player().getAttackStrengthScale(.5F);
                fixture.check(step.attackReadiness == 1, "Original Epic patch supplies its actual native attack readiness");
            }
        }
        @SubscribeEvent(priority = EventPriority.LOWEST) public void critical(CriticalHitEvent event) {
            if (fixture.step != null && fixture.step.requestTick >= 0 && fixture.step.mainAtRequest != null
                    && event.getEntity() == fixture.player()) fixture.step.critical = event.isCriticalHit() ? event.getDamageMultiplier() : 1;
        }
        @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true) public void incomingFirst(LivingIncomingDamageEvent event) {
            fixture.traceDamage("INCOMING_HIGHEST", event.getEntity(), event.getSource(), event.getContainer(),
                    event.getOriginalAmount(), event.getAmount(), event.isCanceled());
        }
        @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true) public void incomingLast(LivingIncomingDamageEvent event) {
            fixture.traceDamage("INCOMING_LOWEST", event.getEntity(), event.getSource(), event.getContainer(),
                    event.getOriginalAmount(), event.getAmount(), event.isCanceled());
        }
        @SubscribeEvent(priority = EventPriority.HIGHEST) public void before(LivingDamageEvent.Pre event) {
            fixture.traceDamage("PRE_HIGHEST", event.getEntity(), event.getSource(), event.getContainer(),
                    event.getOriginalDamage(), event.getNewDamage(), null);
            var step = fixture.step;
            if (step == null || step.requestTick < 0 || step.mainAtRequest == null
                    || event.getEntity() != step.target || event.getSource().getEntity() != fixture.player()
                    || !(event.getSource() instanceof EpicFightDamageSource source)) return;
            var hit = new Hit(fixture, event, source); step.hits.add(hit); fixture.hits.put(event.getContainer(), hit); fixture.currentHit = hit;
            if (step.plan.mode() == Mode.SESSION && !step.invalidated) {
                step.restorations.add(() -> {
                    if (!step.restored) {
                        var index = fixture.playerIndex();
                        fixture.check(index.get(fixture.player().getUUID()) == null || index.get(fixture.player().getUUID()) == fixture.player(),
                                "Cleanup cannot replace a foreign canonical session");
                        index.put(fixture.player().getUUID(), fixture.player()); step.restored = true;
                    }
                });
                fixture.check(fixture.playerIndex().remove(fixture.player().getUUID()) == fixture.player(), "Actual canonical mapping is removed inside the real Pre event");
                step.invalidated = true;
            }
        }
        @SubscribeEvent(priority = EventPriority.HIGH) public void afterShared(LivingDamageEvent.Pre event) {
            var hit = fixture.hits.get(event.getContainer()); if (hit == null) return;
            hit.sharedOutput = event.getNewDamage();
            if (hit.step.plan.mode() == Mode.CHANGED_WRITE) { event.setNewDamage(event.getNewDamage() + 11); hit.laterWrite = true; }
            if (hit.step.plan.mode() == Mode.SAME_ZERO) { fixture.check(bits(event.getNewDamage(), 0), "The actual shared native result is zero before the same-zero defense"); event.setNewDamage(0); hit.laterWrite = true; }
            if (hit.step.plan.mode() == Mode.SESSION && hit.step.invalidated && !hit.step.restored) {
                fixture.playerIndex().put(fixture.player().getUUID(), fixture.player()); hit.step.restored = true;
            }
            hit.enteringEpic = event.getNewDamage();
        }
        @SubscribeEvent(priority = EventPriority.LOWEST) public void afterNative(LivingDamageEvent.Pre event) {
            fixture.traceDamage("PRE_LOWEST", event.getEntity(), event.getSource(), event.getContainer(),
                    event.getOriginalDamage(), event.getNewDamage(), null);
            if (fixture.reusedSource == event.getSource() && fixture.reusedTarget == event.getEntity()) {
                fixture.reusedOriginal = event.getOriginalDamage(); fixture.reusedFinalPre = event.getNewDamage(); return;
            }
            var hit = fixture.hits.get(event.getContainer());
            if (hit != null) {
                hit.finalPre = event.getNewDamage(); hit.calculationTarget = targetOwner(event.getEntity());
                try {
                    fixture.check(hit.baseEvent != null, "Original base calculator exists before native health settlement");
                    hit.baseInput = hit.baseEvent.getBaseDamage();
                    hit.baseFields = calculator(read(hit.baseEvent, "modifiedDamageCalculator"));
                    hit.sourceFields = calculator(read(hit.source, "modifiedDamageCalculator"));
                    hit.sourceOwner = sourceOwner(fixture, hit.source);
                } catch (ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
            }
        }
        @SubscribeEvent(priority = EventPriority.LOWEST) public void post(LivingDamageEvent.Post event) {
            fixture.traceDamage("POST_LOWEST", event.getEntity(), event.getSource(), null,
                    event.getOriginalDamage(), event.getNewDamage(), null);
            if (fixture.reusedSource == event.getSource() && fixture.reusedTarget == event.getEntity()) {
                fixture.reusedPost = event.getNewDamage(); return;
            }
            if (fixture.step == null) return;
            for (int i = fixture.step.hits.size() - 1; i >= 0; i--) {
                var hit = fixture.step.hits.get(i);
                if (hit.source == event.getSource() && hit.step.target == event.getEntity() && !Float.isFinite(hit.settled)) {
                    hit.settled = event.getNewDamage(); hit.targetAfter = targetOwner(event.getEntity()); return;
                }
            }
        }
    }

    private static void registerNativeObservers() {
        if (nativeObservers) return;
        EpicFightEventHooks.Animation.END.registerEvent(event -> {
            var fixture = LIVE.get(event.getEntityPatch().getOriginal().getUUID());
            if (fixture == null || event.getEntityPatch().getOriginal() != fixture.player()
                    || fixture.step == null || fixture.step.requestedAnimation == null) return;
            var step = fixture.step;
            fixture.check(step.animationEnds.size() < 16, "Bounded actual native animation completion observations");
            var row = new CompoundTag(); row.putInt("actual_tick", fixture.actor().ticks);
            row.putString("animation", event.getAnimation().toString()); row.putBoolean("natural_end", event.isEnd());
            row.putBoolean("requested_animation", event.getAnimation() == step.requestedAnimation);
            step.animationEnds.add(row);
            if (event.getAnimation() == step.requestedAnimation && event.isEnd()) step.requestedAnimationEnded = true;
            if (!event.isEnd()) step.interruptedAnimation = true;
        }, "huntersgates:epic_physical_fixture_end", 10_000);
        EpicFightEventHooks.Entity.MODIFY_ATTACK_DAMAGE.registerEvent(event -> {
            var fixture = LIVE.get(event.getEntityPatch().getOriginal().getUUID());
            if (fixture != null && fixture.reusedSource != null) { fixture.reusedBaseEvent = event; return; }
            if (fixture == null || fixture.currentHit == null || fixture.currentHit.baseEvent != null) return;
            var hit = fixture.currentHit; hit.baseEvent = event;
            if (hit.step.plan.mode() == Mode.BASE_MULTIPLIER) event.attachValueModifier(ValueModifier.multiplier(1.5F));
            if (hit.step.plan.mode() == Mode.BASE_SETTER) event.attachValueModifier(ValueModifier.setter(19));
        }, "huntersgates:epic_physical_fixture_base", 10_000);
        EpicFightEventHooks.Entity.DELIVER_DAMAGE_PRE.registerEvent(event -> {
            var fixture = LIVE.get(event.getEntityPatch().getOriginal().getUUID());
            if (fixture != null && fixture.reusedSource == event.getDamageSource()) {
                fixture.reusedBase = event.getModifiedDamage(); return;
            }
            if (fixture == null || fixture.currentHit == null || fixture.currentHit.source != event.getDamageSource()) return;
            var step = fixture.step; var source = event.getDamageSource();
            fixture.currentHit.sourceInput = event.getModifiedDamage();
            switch (step.plan.mode()) {
                case BASE_MULTIPLIER -> source.attachDamageModifier(ValueModifier.multiplier(2));
                case SOURCE_SETTER_SWEEP -> { source.attachDamageModifier(ValueModifier.setter(23)); source.addExtraDamage(ExtraDamageInstance.SWEEPING_EDGE_ENCHANTMENT.create()); }
                case MISSING_HEALTH -> source.addExtraDamage(ExtraDamageInstance.EVISCERATE_LOST_HEALTH.create(.1F));
                case UNKNOWN_EXTRA -> source.addExtraDamage(UNKNOWN.create());
                case NESTED -> {
                    if (!step.nestedCall) {
                        try {
                            fixture.check(((Set<?>) read(source, "extraDamages")).isEmpty(),
                                    "The unscoped public calculation control has no separate native extra callback");
                            step.nestedCalculator = calculator(read(source, "modifiedDamageCalculator"));
                        } catch (ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
                        step.nestedCall = true; step.nestedInput = event.getModifiedDamage();
                        step.nestedResult = source.calculateDamageAgainst(fixture.player(), step.target, step.nestedInput);
                    }
                }
                default -> {}
            }
        }, "huntersgates:epic_physical_fixture_source", 10_000);
        nativeObservers = true;
    }

    private static CompoundTag hitProof(Hit hit) {
        var tag = new CompoundTag(); tag.putInt("actual_tick", hit.tick); tag.putInt("source_identity", System.identityHashCode(hit.source));
        tag.putInt("container_identity", System.identityHashCode(hit.container)); tag.putString("native_animation", hit.source.getAnimation().toString());
        tag.putFloat("original_hurt_input", hit.original); tag.putFloat("shared_input", hit.sharedInput); tag.putFloat("shared_output", hit.sharedOutput);
        tag.putFloat("actual_epic_input", hit.enteringEpic); tag.putFloat("actual_base_input", hit.baseInput);
        tag.putFloat("actual_source_input", hit.sourceInput); tag.putFloat("final_native_pre", hit.finalPre); tag.putFloat("actual_post", hit.settled);
        tag.putFloat("actual_critical_multiplier", hit.critical); tag.putFloat("actual_attack_readiness", hit.attackReadiness);
        tag.putDouble("native_attribute_raw", hit.attackRaw); tag.putDouble("native_attribute_sanitized", hit.attackNative);
        tag.putDouble("defender_health_raw", hit.defenseRaw); tag.putDouble("defender_health_sanitized", hit.defenseNative);
        tag.putDouble("actual_attribute_part", hit.attributePart); tag.putInt("native_sweeping_level", hit.sweepingLevel);
        tag.putBoolean("actual_offhand_item", hit.offhand); tag.putBoolean("actual_later_container_write", hit.laterWrite);
        tag.putInt("used_item_identity", System.identityHashCode(hit.source.getUsedItem()));
        tag.putInt("original_main_item_identity", System.identityHashCode(hit.step.mainAtRequest));
        tag.putInt("original_offhand_item_identity", System.identityHashCode(hit.step.offhandAtRequest));
        tag.putDouble("fixture_expected_native_baseline", hit.nativeBaseline);
        tag.putDouble("fixture_expected_additional_component", hit.additional);
        tag.put("original_attack_attribute_owner", hit.attackOwner.copy());
        tag.put("original_target_before", hit.targetBefore.copy());
        if (hit.calculationTarget != null) tag.put("original_target_after_calculation", hit.calculationTarget.copy());
        if (hit.targetAfter != null) tag.put("original_target_after_settlement", hit.targetAfter.copy());
        if (hit.sourceOwner != null) tag.put("original_source_owner", hit.sourceOwner.copy());
        if (hit.baseFields != null) tag.put("actual_base_calculator", hit.baseFields.copy());
        if (hit.sourceFields != null) tag.put("actual_source_calculator", hit.sourceFields.copy());
        return tag;
    }

    /** Original serializers and getters only; no expected damage or reward is used in these owner snapshots. */
    private static CompoundTag targetOwner(LivingEntity target) {
        var tag = new CompoundTag();
        tag.putString("entity_type", BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString());
        tag.putFloat("max_health", target.getMaxHealth()); tag.putFloat("health", target.getHealth());
        tag.putFloat("absorption", target.getAbsorptionAmount()); tag.put("nbt", target.saveWithoutId(new CompoundTag()));
        tag.put("health_attribute", attributeOwner(target, Attributes.MAX_HEALTH)); return tag;
    }

    @SuppressWarnings("unchecked") private static CompoundTag attributeOwner(LivingEntity entity, Holder<Attribute> type) {
        var attribute = entity.getAttribute(type);
        if (attribute == null || !(type.value() instanceof RangedAttribute range))
            throw new IllegalStateException("A genuine ranged native attribute owner is required");
        var tag = new CompoundTag(); tag.putString("attribute", type.unwrapKey().orElseThrow().location().toString());
        tag.putString("attribute_class", type.value().getClass().getName());
        tag.putDouble("base", attribute.getBaseValue()); tag.putDouble("native", attribute.getValue());
        tag.putDouble("minimum", range.getMinValue()); tag.putDouble("maximum", range.getMaxValue());
        var rows = new ListTag();
        try {
            // The public getModifiers(operation) creates an absent owner map. Read
            // the actual existing maps instead, in calculateValue's original order.
            var byOperation = (Map<AttributeModifier.Operation, Map<ResourceLocation, AttributeModifier>>) read(attribute, "modifiersByOperation");
            for (var operation : AttributeModifier.Operation.values()) {
                var entries = byOperation.get(operation);
                if (entries == null) continue;
                for (var modifier : entries.values()) {
                    if (rows.size() >= 64) throw new IllegalStateException("Native fixture modifier observation exceeds its bound");
                    var row = new CompoundTag(); row.putString("id", modifier.id().toString());
                    row.putString("operation", operation.name()); row.putDouble("amount", modifier.amount()); rows.add(row);
                }
            }
        } catch (ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
        tag.put("modifiers", rows); return tag;
    }

    private static CompoundTag skillOwner(SkillContainer original) {
        var tag = new CompoundTag(); tag.putString("owner", original.getClass().getName());
        tag.putInt("identity", System.identityHashCode(original)); tag.putString("skill", original.getSkill().toString());
        tag.putString("skill_class", original.getSkill().getClass().getName());
        tag.putInt("stack", original.getStack()); tag.putFloat("resource", original.getResource()); return tag;
    }

    private static CompoundTag sourceOwner(Fixture fixture, EpicFightDamageSource source) throws ReflectiveOperationException {
        var tag = new CompoundTag(); tag.putString("class", source.getClass().getName());
        tag.putString("damage_type", source.typeHolder().unwrapKey().orElseThrow().location().toString());
        tag.putUUID("owner", source.getEntity().getUUID()); tag.putUUID("direct", source.getDirectEntity().getUUID());
        tag.putString("animation", source.getAnimation().toString());
        tag.put("used_item", source.getUsedItem().save(fixture.level.registryAccess()));
        tag.putInt("native_tier_level", source.getUsedItem().getItem() instanceof TieredItem item
                ? WeaponCapabilityPresets.vanillaTierToLevel(item.getTier()) : 0);
        @SuppressWarnings("unchecked") var extras = (Set<ExtraDamageInstance>) read(source, "extraDamages");
        fixture.check(extras.size() <= 8, "Bounded original source extra-set observation");
        var rows = new ListTag();
        for (var extra : extras) {
            Object definition = read(extra, "calculator"); var row = new CompoundTag();
            String kind = definition == ExtraDamageInstance.SWEEPING_EDGE_ENCHANTMENT ? "native_sweeping_edge"
                    : definition == ExtraDamageInstance.EVISCERATE_LOST_HEALTH ? "native_eviscerate_lost_health"
                    : definition == UNKNOWN ? "fixture_unknown_constant_37_v1" : "unrecognized";
            row.putString("definition", kind); row.putString("instance_class", extra.getClass().getName());
            row.putInt("identity", System.identityHashCode(extra)); var params = new ListTag();
            fixture.check(extra.getParams().length <= 8, "Bounded actual native extra parameters");
            for (float value : extra.getParams()) params.add(FloatTag.valueOf(value)); row.put("params", params);
            if (definition == ExtraDamageInstance.EVISCERATE_LOST_HEALTH)
                row.putFloat("original_skill_damage_cap", ((EviscerateSkill) EpicFightSkills.EVISCERATE.get()).getDamageCap());
            rows.add(row);
        }
        tag.putString("extra_order_basis", "original_source_set_iteration_after_native_calculation");
        tag.put("extras", rows); return tag;
    }
    private static Object read(Object owner, String name) throws ReflectiveOperationException {
        Class<?> type = owner.getClass();
        while (type != null) {
            try { var field = type.getDeclaredField(name); field.setAccessible(true); return field.get(owner); }
            catch (NoSuchFieldException missing) { type = type.getSuperclass(); }
        }
        throw new NoSuchFieldException(name);
    }
    private static CompoundTag calculator(Object original) throws ReflectiveOperationException {
        var tag = new CompoundTag(); tag.putFloat("set", (float) read(original, "set")); tag.putFloat("add", (float) read(original, "add"));
        tag.putFloat("multiply", (float) read(original, "multiply")); return tag;
    }
    private static float calculate(CompoundTag fields, float input) {
        return ((Float.isNaN(fields.getFloat("set")) ? input : fields.getFloat("set")) + fields.getFloat("add")) * fields.getFloat("multiply");
    }
    private static boolean bits(float first, float second) { return Float.floatToRawIntBits(first) == Float.floatToRawIntBits(second); }
    private static ResourceLocation key(String name) { return ResourceLocation.fromNamespaceAndPath("huntersgates", name); }
    private static final class PolicyScope implements AutoCloseable {
        final MinecraftServer server;
        final Map<MinecraftServer, EvolutionPolicyData> active;
        final EvolutionPolicyData previous;
        final boolean present;
        final EvolutionPolicyData selected = new EvolutionPolicyData();
        @SuppressWarnings("unchecked") PolicyScope(MinecraftServer server) throws Exception {
            this.server = server; var field = EvolutionPolicyServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true);
            active = (Map<MinecraftServer, EvolutionPolicyData>) field.get(null); present = active.containsKey(server); previous = active.get(server);
            active.put(server, selected);
        }
        void enabled(boolean value) {
            EvolutionPolicyServer.edit(server.createCommandSourceStack(), selected.policy().revision(), EvolutionPolicy.Feature.PLAYER_PHYSICAL, value);
        }
        public void close() { if (present) active.put(server, previous); else active.remove(server); }
    }
    private NativeEpicPhysicalGameTests() {}
}
