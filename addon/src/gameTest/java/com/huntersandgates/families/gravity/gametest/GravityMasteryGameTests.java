package com.huntersandgates.families.gravity.gametest;

import com.huntersandgates.families.gravity.GravityField;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class GravityMasteryGameTests {
    @GameTest(template="formation_arena", timeoutTicks=20000, batch="spatial_gravity_journey")
    public static void sixStagesRequireNativeWellRepulsionLandingCombinationAndCoreExposure(GameTestHelper helper) {
        new Journey(helper).start();
    }

    /** Only resource refill and cooldown clear are fixture setup. Native casts,
     * collision, health deltas, encounter time, learning and observations are real. */
    private static final class Journey {
        final GameTestHelper h;
        final FamilyTestFixture fixture;
        final double nativeLevel;
        final String rank;
        LivingEntity target;
        GravityField field;
        int stage=1, index;
        float beforeSecond;
        Journey(GameTestHelper h) {
            this.h=h; fixture=FamilyTestFixture.awakened(h);
            nativeLevel=fixture.state().Level; rank=NativeHunterAccess.rank(fixture.player);
        }
        void start() { guard(() -> {
            var actor=fixture.player; var pos=h.absolutePos(new BlockPos(8,2,8));
            actor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5); actor.setYRot(0); actor.setXRot(0);
            actor.setNoGravity(true); h.getLevel().addNewPlayer(actor); fixture.state().Intelligence=100;
            PowerProfiles.assignForTest(actor, PowerFamily.fromId("gravity").orElseThrow());
            h.assertTrue(progress().earned()==PowerMastery.BEGINNER, "Gravity starts at the native Beginner stage");
            hit();
        }); }
        FamilyProgress progress() { return PowerProgression.get(fixture.player).orElseThrow().families().get("gravity"); }
        MasteryChallenge challenge() {
            return PowerMasteryCatalog.challenges("gravity").stream().filter(c -> c.unlocks()==PowerMastery.values()[stage]).findFirst().orElseThrow();
        }
        void hit() { guard(() -> {
            target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,11)); target.setNoGravity(true);
            ((Mob)target).setNoAi(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500); target.setHealth(500); field=null;
            if (stage==PowerMastery.MASTER.ordinal()) {
                cast("gravity_1");
                h.runAfterDelay(25, () -> guard(() -> {
                    h.assertTrue(target.getHealth()<500, "Combination opener is an actual Gravitic Well hit");
                    PowerCombat.clear(fixture.player);
                    target.setPos(fixture.player.position().add(0,0,3)); target.setDeltaMovement(Vec3.ZERO);
                    // Wait out actual native hit recovery without clearing victim immunity.
                    h.runAfterDelay(21, () -> guard(() -> {
                        beforeSecond=target.getHealth(); cast("gravity_2"); h.runAfterDelay(2,this::finishOutcome);
                    }));
                }));
            } else {
                String id=challenge().abilities().iterator().next(); cast(id);
                if (stage==PowerMastery.EXPERT.ordinal() || stage==PowerMastery.TRANSCENDENT.ordinal()) {
                    field=h.getLevel().getEntitiesOfClass(GravityField.class,fixture.player.getBoundingBox().inflate(24),
                            value -> value.ownedBy(fixture.player) && value.sourceAbility().equals(id)).getFirst();
                }
                h.runAfterDelay(stage==PowerMastery.EXPERT.ordinal()?85:stage==PowerMastery.TRANSCENDENT.ordinal()?46
                        :stage==PowerMastery.ADVANCED.ordinal()?2:26,this::finishOutcome);
            }
        }); }
        void cast(String id) {
            PowerCombat.clear(fixture.player); AbilityCooldowns.clear(fixture.player,"huntersgates",id);
            fixture.state().MP=HunterMana.maximum(fixture.player); double mana=HunterMana.current(fixture.player);
            HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(id).name());
            h.assertTrue(HunterMana.current(fixture.player)<mana && AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id),
                    "Each Gravity journey action pays through the real native registry: "+id);
        }
        void finishOutcome() { guard(() -> {
            h.assertTrue(target.getHealth()<500, "Each authored transition requires its own real hostile health delta: stage="+stage
                    +", index="+index+", y="+target.getY()+", ground="+target.onGround()+", motion="+target.getDeltaMovement()
                    +", field="+(field==null?"none":field.diagnostic()));
            if(stage==PowerMastery.EXPERT.ordinal()) h.assertTrue(field.groundedSlams()==1 && field.observedMovement(target.getUUID())>.35,
                    "Expert evidence follows a real rise and a single native grounded impact");
            if(stage==PowerMastery.MASTER.ordinal()) h.assertTrue(target.getHealth()<beforeSecond,
                    "Repulsion causes its own useful hit after the Well opener");
            if(stage==PowerMastery.TRANSCENDENT.ordinal()) h.assertTrue(field.impacts()>0,
                    "Transcendence follows actual core exposure, not force-only displacement");
            target.discard(); PowerCombat.clear(fixture.player); var c=challenge(); index++;
            var record=progress().evidence().get(c.id());
            h.assertTrue(progress().completed().contains(c.id()) || record!=null && record.outcomes()>=index,
                    "A native outcome advances the exact stable Gravity milestone: "+c.id()+" #"+index+" "+progress());
            if(index<c.outcomes()) {
                h.runAfterDelay(index%2==0?650:Math.max(125,c.minimumInterval()+30),this::hit); return;
            }
            h.assertTrue(progress().earned()==PowerMastery.values()[stage], "Gravity earns each stage in order");
            var saved=PowerPortfolioNbt.read(PowerPortfolioNbt.write(PowerProgression.get(fixture.player).orElseThrow()));
            h.assertTrue(saved.families().get("gravity").equals(progress()), "The earned stage and stable challenge survive the native codec");
            // Invoke the ordinary production synchronization adapter explicitly:
            // this disposable fixture is not a connected network player.
            h.runAfterDelay(25, () -> guard(() -> {
                PowerProfiles.ensureAwakening(fixture.player);
                String unlocked=switch(PowerMastery.values()[stage]) {
                    case INTERMEDIATE -> "gravity_mass_reading";
                    case ADVANCED -> "gravity_falling_star";
                    case EXPERT -> "gravity_gravitic_step";
                    case MASTER -> "gravity_controlled_singularity";
                    default -> "gravity_sovereign_gravity";
                };
                h.assertTrue(NativeHunterAccess.hasLearned(fixture.player,PowerAbilities.byId(unlocked).name()),
                        "The ordinary native profile adapter learns the earned technique: "+unlocked);
                com.mojang.logging.LogUtils.getLogger().info("Gravity native journey earned {} via {} real useful outcomes",PowerMastery.values()[stage],index);
                if(++stage<PowerMastery.values().length) { index=0; h.runAfterDelay(650,this::hit); return; }
                h.assertTrue(progress().completed().size()==5 && fixture.state().Level==nativeLevel
                        && NativeHunterAccess.rank(fixture.player).equals(rank) && !NativeHunterAccess.isSystemPlayer(fixture.player),
                        "Five individual mastery transitions grant no native rank, level, System or Authority");
                close(); h.succeed();
            }));
        }); }
        void guard(Runnable action) { try { action.run(); } catch(Throwable failure) { close(); throw failure; } }
        void close() { PowerCombat.clear(fixture.player); if(target!=null) target.discard(); fixture.close(); }
    }
}
