package com.huntersandgates.families.ki.gametest;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Test-only action driver reused by this lane's family-owned journey entry points.
 * No synthetic receipts, seeded mastery, clock changes or alternate runtime owners.
 * Explicit fixture mana/deadline/health preparation is never production behavior. */
public final class NativeMasteryJourney {
    private enum Effect { DAMAGE, CONTROL, MOVEMENT, GUARD, DODGE, HEAL }
    private final GameTestHelper h;
    private final String family;
    private final FamilyTestFixture fixture;
    private final double level;
    private final String rank;
    private LivingEntity target;
    private Vec3 home,actionStart;
    private float beforeHealing,beforeIncoming,afterIncoming;
    private boolean incoming,dodged,decoySelected,closed;
    private int stage=1,index;

    public NativeMasteryJourney(GameTestHelper helper,String family) {
        h=helper;this.family=family;fixture=FamilyTestFixture.awakened(helper);
        level=fixture.state().Level;rank=NativeHunterAccess.rank(fixture.player);
    }
    public void start() { guard(() -> {
        // Explicit solid footing makes real native dashes/dodges/blinks meaningful.
        for(int x=1;x<16;x++)for(int z=1;z<16;z++)h.setBlock(new BlockPos(x,1,z),Blocks.STONE);
        var position=h.absolutePos(new BlockPos(8,2,4));home=new Vec3(position.getX()+.5,position.getY(),position.getZ()+.5);
        fixture.player.setPos(home);fixture.player.setNoGravity(true);fixture.player.setYRot(0);fixture.player.setXRot(0);
        h.getLevel().addNewPlayer(fixture.player);
        // Settle the same native first-life grace as the public formation fixture.
        // Normal entity ticks neither change the world's encounter clock nor seed mastery.
        for(int tick=0;tick<61;tick++)fixture.player.tick();
        fixture.state().Intelligence=100;
        fixture.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
        PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId(family).orElseThrow());
        h.assertTrue(progress().earned()==PowerMastery.BEGINNER,"The native "+family+" journey starts at Beginner");
        nextOutcome();
    }); }
    private FamilyProgress progress() { return PowerProgression.get(fixture.player).orElseThrow().families().get(family); }
    private MasteryChallenge challenge() {
        return PowerMasteryCatalog.challenges(family).stream().filter(c->c.unlocks()==PowerMastery.values()[stage]).findFirst().orElseThrow();
    }
    private String source() {
        if(family.equals("poison")&&challenge().id().equals("poison_expert"))return "poison_adhesive_venom";
        if(family.equals("poison")&&challenge().id().equals("poison_master"))return "poison_corrosive_spit";
        return challenge().abilities().iterator().next();
    }
    private Effect effect(String id) {
        var steps=PowerCatalog.get().abilities().get(id).steps();
        if(steps.stream().anyMatch(s->s.type()==PowerCatalog.Operator.AUTOMATIC_DEFENSE))return Effect.DODGE;
        if(steps.stream().anyMatch(s->s.type()==PowerCatalog.Operator.HEAL))return Effect.HEAL;
        if(steps.stream().anyMatch(s->s.type()==PowerCatalog.Operator.BARRIER))return Effect.GUARD;
        if(steps.stream().anyMatch(s->s.type()==PowerCatalog.Operator.DECOY))return Effect.CONTROL;
        if(steps.stream().anyMatch(s->s.type()==PowerCatalog.Operator.DASH))return Effect.MOVEMENT;
        if(steps.stream().anyMatch(s->s.type()==PowerCatalog.Operator.CONTROL)||id.equals("chakra_thread_net")
                ||id.equals("chakra_lattice")||id.equals("super_strength_ground_grapple")||id.equals("poison_adhesive_venom"))return Effect.CONTROL;
        return Effect.DAMAGE;
    }
    private String opener() {
        if(family.equals("chakra"))return "chakra_2";
        if(family.equals("poison")&&source().equals("poison_corrosive_spit"))return "poison_2";
        return PowerCatalog.get().abilities().values().stream().filter(a->a.family().equals(family)
                &&a.tier().equals("awakening")&&!a.id().equals(source())).map(PowerCatalog.Ability::id).findFirst().orElseThrow();
    }
    private void nextOutcome() { guard(() -> {
        var actor=fixture.player;actor.setPos(home);actor.setDeltaMovement(Vec3.ZERO);actor.setHealth(actor.getMaxHealth());
        actor.setYRot(0);actor.setXRot(0);
        target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,7));target.setNoGravity(true);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);target.setHealth(500);
        target.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(7);
        if(challenge().tactics().contains(MasteryEvidence.Tactic.COMBINATION)) {
            String first=opener();perform(first,()->{
                assertUseful(first);target.setPos(actor.position().add(0,0,family.equals("predator")?6:3));target.setDeltaMovement(Vec3.ZERO);
                perform(source(),this::finishOutcome);
            });
        } else perform(source(),this::finishOutcome);
    }); }
    private void nativeCast(String id) {
        AbilityCooldowns.clear(fixture.player,"huntersgates",id);
        // Same reviewed projection as the ordinary player tick; only earned skills can be learned.
        PowerProfiles.ensureAwakening(fixture.player);
        h.assertTrue(NativeHunterAccess.hasLearned(fixture.player,PowerAbilities.byId(id).name()),
                "Native projection learns only the actually earned technique "+id+" at "+progress().earned());
        fixture.state().MP=HunterMana.maximum(fixture.player);double before=HunterMana.current(fixture.player);
        HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(id).name());
        h.assertTrue(AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id)&&HunterMana.current(fixture.player)<before,
                "Native SLR pays each useful journey action: "+id+" at "+progress().earned());
    }
    private void attack() {
        var actor=fixture.player;target.setPos(actor.position().add(0,0,1.6));target.setDeltaMovement(Vec3.ZERO);
        actor.invulnerableTime=0;beforeIncoming=actor.getHealth();
        // Use the real native damage entry point with this actual close hostile as source.
        // Epic Fight may suppress a manually invoked vanilla Mob#doHurtTarget call.
        incoming=actor.hurt(actor.damageSources().mobAttack(target),7);
        afterIncoming=actor.getHealth();actor.setDeltaMovement(Vec3.ZERO);
    }
    private void perform(String id,Runnable after) { guard(() -> {
        PowerCombat.clear(fixture.player);incoming=false;dodged=false;decoySelected=false;actionStart=fixture.player.position();
        if(id.equals("kinetic_release")) {
            nativeCast("kinetic_brace");attack();
            h.assertTrue(PowerCombat.kineticEnergy(fixture.player)>0,"Only a real hostile blocked hit supplies Kinetic charge; tick="
                    +fixture.player.tickCount+"; incoming="+incoming+"; HP="+beforeIncoming+"/"+afterIncoming+"; active="+PowerRuntime.activeCount(fixture.player));
            target.setPos(fixture.player.position().add(0,0,3));target.setDeltaMovement(Vec3.ZERO);
            h.runAfterDelay(1,()->guard(()->{nativeCast(id);h.runAfterDelay(24,()->guard(after));}));return;
        }
        if(effect(id)==Effect.HEAL) {
            if(fixture.player.getHealth()>fixture.player.getMaxHealth()-2)attack();
            beforeHealing=fixture.player.getHealth();
            h.assertTrue(beforeHealing<fixture.player.getMaxHealth(),"Recovery needs an actual recent hostile wound");
        }
        if(id.equals("super_strength_ground_grapple"))target.setPos(fixture.player.position().add(0,0,2));
        if(id.equals("poison_adhesive_venom"))target.setPos(fixture.player.position().add(0,0,7));
        nativeCast(id);
        if(family.equals("super_speed")&&effect(id)==Effect.CONTROL)
            decoySelected=target instanceof Mob mob&&mob.getTarget() instanceof com.huntersandgates.entity.PowerDecoyEntity;
        if(id.equals("super_strength_2"))fixture.player.attack(target);
        if(effect(id)==Effect.GUARD)attack();
        if(effect(id)==Effect.DODGE){dodgeAttempt(after,0);return;}
        h.runAfterDelay(24,()->guard(after));
    }); }
    private void dodgeAttempt(Runnable after,int attempts) { guard(() -> {
        // Retry real attacks against the authored 75% chance. No receipt or random result is injected.
        fixture.player.setPos(actionStart);fixture.player.setHealth(fixture.player.getMaxHealth());
        attack();dodged=fixture.player.position().distanceToSqr(actionStart)>.5;
        if(dodged){h.runAfterDelay(24,()->guard(after));return;}
        h.assertTrue(attempts<11,"A finite native evasion window must produce a real displacement before credit");
        h.runAfterDelay(8,()->dodgeAttempt(after,attempts+1));
    }); }
    private void assertUseful(String id) {
        switch(effect(id)) {
            case DAMAGE -> h.assertTrue(target.getHealth()<500,"A native damage action must actually wound its hostile target: "+id);
            case CONTROL -> {
                if(id.equals("poison_adhesive_venom")) {
                    h.assertTrue(PowerOperations.controlled(target,"root"),"An actual adhesive contact establishes native restraint");
                    break;
                }
                if(Set.of("chakra_1","chakra_thread_net","chakra_lattice","super_strength_ground_grapple").contains(id))
                    h.assertTrue(PowerOperations.controlled(target,"tether"),"Contact/thread control needs a real native restraint");
                else if(family.equals("nen")||family.equals("predator"))
                    h.assertTrue(target.hasEffect(MobEffects.GLOWING),"Native sensing/marking must change an actual eligible hostile");
                else if(family.equals("super_speed"))
                    h.assertTrue(decoySelected,
                            "An actual hostile selects the afterimage at admission; a later dash hit can legitimately draw it back");
                else h.assertTrue(target.getHealth()<500,"Native drain/blink control must actually damage its eligible target");
            }
            case MOVEMENT -> h.assertTrue(fixture.player.position().distanceToSqr(actionStart)>=4,
                    "A native movement action must actually displace the actor while an eligible threat is present");
            case GUARD -> h.assertTrue(incoming&&beforeIncoming-afterIncoming<7,"A real incoming hostile hit is mitigated by the native defense; tick="
                    +fixture.player.tickCount+"; incoming="+incoming+"; HP="+beforeIncoming+"/"+afterIncoming+"; active="+PowerRuntime.activeCount(fixture.player));
            case DODGE -> h.assertTrue(incoming&&dodged,"A real incoming hostile attack produces actual native evasive displacement");
            case HEAL -> h.assertTrue(fixture.player.getHealth()>beforeHealing,"Native recovery settles actual HP after a real hostile wound");
        }
    }
    private void finishOutcome() { guard(() -> {
        assertUseful(source());var c=challenge();target.discard();PowerCombat.clear(fixture.player);index++;
        var record=progress().evidence().get(c.id());
        h.assertTrue(progress().completed().contains(c.id())||record!=null&&record.outcomes()>=index,
                "Actual native outcome advances exact authored transition "+c.id()+" at "+index);
        if(index<c.outcomes()) {
            // More than 600 quiet, real server ticks creates a distinct encounter.
            // Self-recovery has one patient identity. The same patient/encounter
            // pair cannot count twice even when a different hostile caused the wound.
            h.runAfterDelay(effect(source())==Effect.HEAL||index%2==0?650:Math.max(125,c.minimumInterval()+30),this::nextOutcome);return;
        }
        h.assertTrue(progress().earned()==PowerMastery.values()[stage],"Each mastery stage is earned in order: "+family+" "+stage);
        var restored=PowerPortfolioNbt.read(PowerPortfolioNbt.write(PowerProgression.get(fixture.player).orElseThrow()));
        h.assertTrue(restored.families().get(family).equals(progress()),"Each earned transition survives the existing native save codec");
        if(++stage<PowerMastery.values().length){index=0;h.runAfterDelay(650,this::nextOutcome);return;}
        h.assertTrue(fixture.state().Level==level&&NativeHunterAccess.rank(fixture.player).equals(rank)
                &&!NativeHunterAccess.isSystemPlayer(fixture.player),"Mastery does not grant native rank, level or the unique System");
        h.assertTrue(progress().completed().size()==5,"All five stable "+family+" milestone IDs are earned");
        close();h.succeed();
    }); }
    private void guard(Runnable action){try{action.run();}catch(Throwable failure){close();throw failure;}}
    private void close(){if(closed)return;closed=true;PowerCombat.clear(fixture.player);if(target!=null)target.discard();fixture.close();}
}
