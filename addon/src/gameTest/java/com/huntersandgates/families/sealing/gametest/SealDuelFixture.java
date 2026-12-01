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
    final Vec3 start;
    final long deadline;
    SealArrayController array;
    double preparationPaid;
    private boolean closed;

    SealDuelFixture(FamilyGameTestProbe.Context context) {
        this.context = context; actor = context.actor(); start = actor.position(); deadline = actor.level().getGameTime() + 2000;
        if (LIVE.size() >= 32) throw new IllegalStateException("Bounded Sealing test fixture capacity exceeded");
        source = FamilyTestFixture.awakened(context.helper());
        try {
            source.observeNativePresences();
            // Login adopts the GameTest server's default mode. This independent
            // combatant must remain a survival player with real native costs.
            source.player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            source.player.getAbilities().instabuild = false;
            source.player.getAbilities().invulnerable = false;
            source.player.setNoGravity(true);
            place();
            for (int i = 0; i < 61; i++) source.player.tick();
            source.state().Intelligence = 100;
            PowerProfiles.assignForTest(source.player, PowerFamily.fromId("sealing").orElseThrow());
            var portfolio = PowerProgression.get(source.player).orElseThrow(); var prior = portfolio.families().get("sealing");
            var next = portfolio.progress("sealing", prior.preserveLegacy(PowerMastery.TRANSCENDENT, prior.legacyAbilities()));
            if (!next.equals(portfolio) && !PowerProgression.updatePlayer(source.player, portfolio.revision(), next)) throw new AssertionError("Cannot seed independent source mastery");
            PowerProfiles.ensureAwakening(source.player); source.state().MP = HunterMana.maximum(source.player);
            if (actor instanceof HunterEntity hunter) {
                actor.getPersistentData().putInt("slr_hunter_defense_cd", 100);
                actor.invulnerableTime = 0;
                context.helper().assertTrue(actor.hurt(actor.damageSources().playerAttack(source.player), 1),
                        "A genuine hostile hit establishes native retaliation against the independent source");
                hunter.setTarget(source.player);
            }
            context.helper().assertTrue(NativeHunterAccess.isValidTarget(actor, source.player), "An opposing caster must be a real native hostile: actor_alive="
                    + actor.isAlive() + " source_alive=" + source.player.isAlive() + " source_removed=" + source.player.isRemoved()
                    + " source_spectator=" + source.player.isSpectator() + " source_creative=" + source.player.isCreative()
                    + " raw_target=" + net.solocraft.util.MageCombatHelper.isValidTarget(actor, source.player)
                    + " allied=" + actor.isAlliedTo(source.player) + "/" + source.player.isAlliedTo(actor)
                    + " team=" + actor.getTeam() + "/" + source.player.getTeam()
                    + " pvp=" + source.player.server.isPvpAllowed()
                    + " can_harm=" + (actor instanceof net.minecraft.server.level.ServerPlayer player ? player.canHarmPlayer(source.player) : "npc")
                    + " source_party=" + source.state().party + " source_position=" + source.player.position());
            prepare(); LIVE.add(this);
        } catch (RuntimeException | Error error) { close(); throw error; }
    }
    void place() {
        source.player.setPos(start.add(0, 0, 5)); source.player.setYRot(180); source.player.setXRot(0); source.player.setDeltaMovement(Vec3.ZERO);
        context.target().setPos(start.add(5, 0, 5)); context.target().setDeltaMovement(Vec3.ZERO);
        if (actor instanceof HunterEntity hunter) hunter.setTarget(source.player);
    }
    FamilyGameTestProbe.Context sourceContext(PowerCatalog.Ability ability) {
        return new FamilyGameTestProbe.Context(context.helper(), source.player, context.target(), ability, false);
    }
    void prepare() {
        var ability = PowerCatalog.get().abilities().get("sealing_interlocking_seal_array");
        double before = HunterMana.current(source.player);
        FamilyPrerequisiteRunner.castPaid(sourceContext(ability), ability);
        preparationPaid = before - HunterMana.current(source.player);
        var arrays = actor.level().getEntitiesOfClass(SealArrayController.class, source.player.getBoundingBox().inflate(12), f -> f.ownedBy(source.player));
        context.helper().assertTrue(arrays.size() == 1 && preparationPaid > 0, "The independent opposing array is real, admitted and paid once");
        array = arrays.getFirst();
    }
    void finalGeometry() {
        actor.setPos(start); actor.setDeltaMovement(Vec3.ZERO); actor.setYRot(0); actor.setXRot(0); place();
    }
    @Override public void close() {
        if (closed) return; closed = true; LIVE.remove(this);
        PowerCombat.clear(source.player); source.close();
    }
}
