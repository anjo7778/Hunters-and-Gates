package com.huntersandgates.families.super_strength.gametest;

import com.huntersandgates.families.super_strength.GroundGrip;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class GroundGripGameTests {
    private static final String ID="super_strength_ground_grapple";
    private static FamilyTestFixture prepare(GameTestHelper helper){
        var f=FamilyTestFixture.formationArena(helper,PowerMastery.ADVANCED);
        PowerProfiles.assignForTest(f.player,PowerFamily.fromId("super_strength").orElseThrow());
        var old=PowerProgression.get(f.player).orElseThrow();var progress=old.families().get("super_strength");
        var next=old.progress("super_strength",progress.preserveLegacy(PowerMastery.ADVANCED,progress.legacyAbilities()));
        if(!next.equals(old)&&!PowerProgression.updatePlayer(f.player,old.revision(),next))throw new AssertionError("Cannot seed component fixture");
        PowerProfiles.ensureAwakening(f.player);f.state().MP=HunterMana.maximum(f.player);
        net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);return f;
    }
    private static GroundGrip cast(GameTestHelper h,FamilyTestFixture f){
        HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(ID).name());
        var list=h.getLevel().getEntitiesOfClass(GroundGrip.class,f.player.getBoundingBox().inflate(8),g->g.ownedBy(f.player));
        h.assertTrue(list.size()==1,"Native input admits one contact controller");return list.getFirst();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void losingActualFootingReleasesTheHeldEnemyWithoutARefund(GameTestHelper h){
        try(var f=prepare(h)){
            var target=FamilyTestFixture.enemy(h);target.setPos(f.player.position().add(0,0,2));
            h.assertTrue(GroundGrip.hasFooting(f.player),"A real collision surface supports the actor");
            double before=HunterMana.current(f.player);var grip=cast(h,f);double paid=HunterMana.current(f.player);grip.tick();
            h.assertTrue(paid<before&&grip.holding()&&PowerOperations.controlled(target,"tether"),"One native payment establishes real contact control");
            f.player.move(MoverType.SELF,new Vec3(0,.6,0));grip.tick();
            h.assertTrue(grip.isRemoved()&&!PowerOperations.controlled(target,"tether")&&HunterMana.current(f.player)==paid,
                    "Actual loss of floor support releases the exact control and refunds no spent energy");
            target.discard();PowerCombat.clear(f.player);
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void resistanceAndAnotherCastersBindingDenyGripWithoutPaymentOrCleanupTheft(GameTestHelper h){
        try(var f=prepare(h);var other=FamilyTestFixture.formationArena(h,PowerMastery.BEGINNER)){
            var target=FamilyTestFixture.enemy(h);target.setPos(f.player.position().add(0,0,2));
            target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            double before=HunterMana.current(f.player);HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(ID).name());
            h.assertTrue(HunterMana.current(f.player)==before&&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",ID),
                    "A physically resistant target denies native allocation without payment");
            target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
            PowerProfiles.assignForTest(other.player,PowerFamily.fromId("chakra").orElseThrow());
            other.state().MP=HunterMana.maximum(other.player);other.player.setPos(f.player.position().add(.5,0,0));
            f.state().party=other.state().party="physical_grip_scope";
            HunterAbilityRegistry.cast(other.player,PowerAbilities.byId("chakra_1").name());
            h.assertTrue(PowerOperations.controlled(target,"tether"),"Another caster owns a real native restraint");
            HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(ID).name());
            h.assertTrue(HunterMana.current(f.player)==before&&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",ID)
                    &&PowerOperations.controlled(target,"tether"),"Denied grip cannot spend, steal or erase the other source's restraint");
            PowerCombat.clear(other.player);PowerCombat.clear(f.player);target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void realHostileInjuryBreaksContactAndAirborneAdmissionIsDenied(GameTestHelper h){
        try(var f=prepare(h)){
            var target=FamilyTestFixture.enemy(h);target.setPos(f.player.position().add(0,0,2));
            Vec3 origin=f.player.position();f.player.move(MoverType.SELF,new Vec3(0,1,0));
            double mana=HunterMana.current(f.player);HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(ID).name());
            h.assertTrue(HunterMana.current(f.player)==mana&&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",ID),"A caster in the air cannot fabricate a brace");
            f.player.setPos(origin);f.player.setDeltaMovement(Vec3.ZERO);var grip=cast(h,f);grip.tick();
            f.player.invulnerableTime=0;float health=f.player.getHealth();
            h.assertTrue(f.player.hurt(f.player.damageSources().mobAttack(target),7)&&f.player.getHealth()<health,
                    "The interruption is real attributed hostile damage");
            grip.tick();h.assertTrue(grip.isRemoved()&&!PowerOperations.controlled(target,"tether"),"Actual injury breaks the source-owned grip immediately");
            target.discard();PowerCombat.clear(f.player);
        }h.succeed();
    }
}
