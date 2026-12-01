package com.huntersandgates.families.sealing.gametest;

import com.huntersandgates.families.sealing.SealArrayController;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import com.huntersandgates.test.extensions.*;
import java.util.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.api.HunterMana;
import net.solocraft.entity.HunterEntity;

/** Independent opposing actor. The lead explicitly admits its real paid preparation
 * before the tested actor's generic prerequisite plan; capture stays observational.
 */
final class SealDuelFixture implements AutoCloseable {
    private static final List<SealDuelFixture> LIVE = new ArrayList<>();
    static {
        // Test-only failure cleanup; never runs in the production mod or mutates the tested actor.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ServerTickEvent.Post.class, event -> {
            for (var duel : List.copyOf(LIVE)) if (duel.actor.isRemoved() || !duel.actor.isAlive()
                    || duel.actor.level().getGameTime() > duel.deadline) duel.close();
        });
    }
    final FamilyGameTestProbe.Context context;
    final LivingEntity actor;
    final FamilyTestFixture source;
    final ServerPlayer caster;
    final boolean borrowed;
    final Vec3 start;
    final long deadline;
    SealArrayController array;
    double preparationPaid;
    private boolean closed;
    private boolean initialized;

    SealDuelFixture(FamilyGameTestProbe.Context context) { this(context,false); }
    SealDuelFixture(FamilyGameTestProbe.Context context, boolean deferPreparation) {
        this.context = context; actor = context.actor(); start = actor.position(); deadline = actor.level().getGameTime() + 2000;
        if (LIVE.size() >= 32) throw new IllegalStateException("Bounded Sealing test fixture capacity exceeded");
        borrowed = context.actor() instanceof ServerPlayer && context.target() instanceof ServerPlayer;
        source = borrowed ? null : FamilyTestFixture.awakened(context.helper());
        caster = borrowed ? (ServerPlayer)context.target() : source.player;
        try {
            if (source != null) source.observeNativePresences();
            // Login adopts the GameTest server's default mode. This independent
            // combatant must remain a survival player with real native costs.
            caster.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            caster.getAbilities().instabuild = false;
            caster.getAbilities().invulnerable = false;
            caster.setNoGravity(true);
            place();
            if (!borrowed && !deferPreparation) for (int i = 0; i < 61; i++) caster.tick();
            if (actor instanceof HunterEntity hunter) {
                actor.getPersistentData().putInt("slr_hunter_defense_cd", 100);
                actor.invulnerableTime = 0;
                context.helper().assertTrue(actor.hurt(actor.damageSources().playerAttack(caster), 1),
                        "A genuine hostile hit establishes native retaliation against the independent source");
                hunter.setTarget(caster);
            }
            LIVE.add(this); if (!deferPreparation) prepare();
        } catch (RuntimeException | Error error) { close(); throw error; }
    }
    void place() {
        caster.setPos(start.add(0, 0, 5)); caster.setYRot(180); caster.setXRot(0); caster.setDeltaMovement(Vec3.ZERO);
        if (context.target() != caster) { context.target().setPos(start.add(5, 0, 5)); context.target().setDeltaMovement(Vec3.ZERO); }
        if (actor instanceof HunterEntity hunter) hunter.setTarget(caster);
    }
    FamilyGameTestProbe.Context sourceContext(PowerCatalog.Ability ability) {
        return new FamilyGameTestProbe.Context(context.helper(), caster, actor, ability, false);
    }
    void prepare() {
        context.helper().assertTrue(NativeHunterAccess.isValidTarget(actor,caster),"Opposing preparation respects actual native target policy: pvp="+caster.server.isPvpAllowed());
        if (!initialized) {
            var state=caster.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
            state.Intelligence=100; PowerProfiles.assignForTest(caster,PowerFamily.fromId("sealing").orElseThrow());
            var portfolio=PowerProgression.get(caster).orElseThrow();var prior=portfolio.families().get("sealing");
            var next=portfolio.progress("sealing",prior.preserveLegacy(PowerMastery.TRANSCENDENT,prior.legacyAbilities()));
            if (!next.equals(portfolio)&&!PowerProgression.updatePlayer(caster,portfolio.revision(),next))throw new AssertionError("Cannot seed independent source mastery");
            PowerProfiles.ensureAwakening(caster);state.MP=HunterMana.maximum(caster);initialized=true;
        }
        // The shared player's mature opponent is reused across independent cases;
        // different real source skills retain their own unmodified deadlines.
        String id=borrowed&&context.ability().id().equals("sealing_seal_reading")?"sealing_layered_binding":"sealing_interlocking_seal_array";
        var ability = PowerCatalog.get().abilities().get(id);
        double before = HunterMana.current(caster);
        FamilyPrerequisiteRunner.castPaid(sourceContext(ability), ability);
        preparationPaid = before - HunterMana.current(caster);
        var arrays = actor.level().getEntitiesOfClass(SealArrayController.class, caster.getBoundingBox().inflate(12), f -> f.ownedBy(caster));
        context.helper().assertTrue(arrays.size() == 1 && preparationPaid > 0, "The independent opposing array is real, admitted and paid once");
        array = arrays.getFirst();
    }
    void finalGeometry() {
        actor.setPos(start); actor.setDeltaMovement(Vec3.ZERO); actor.setYRot(0); actor.setXRot(0); place();
    }
    static void cleanupAll(Runnable... actions) {
        Throwable failure=null;
        for(var action:actions)try{action.run();}catch(RuntimeException|Error error){if(failure==null)failure=error;else failure.addSuppressed(error);}
        if(failure instanceof RuntimeException error)throw error;
        if(failure instanceof Error error)throw error;
    }
    @Override public void close() {
        if (closed) return; closed = true; LIVE.remove(this);
        cleanupAll(()->PowerCombat.clear(caster),()->{if(source!=null)source.close();});
    }
}
