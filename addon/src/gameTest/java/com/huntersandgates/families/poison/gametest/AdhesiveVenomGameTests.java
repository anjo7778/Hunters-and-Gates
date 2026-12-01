package com.huntersandgates.families.poison.gametest;

import com.huntersandgates.families.poison.AdhesiveGlob;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class AdhesiveVenomGameTests {
    private static final String ID="poison_adhesive_venom";
    private static FamilyTestFixture prepare(GameTestHelper h,String family){
        var f=FamilyTestFixture.formationArena(h,PowerMastery.ADVANCED);
        PowerProfiles.assignForTest(f.player,PowerFamily.fromId(family).orElseThrow());
        var old=PowerProgression.get(f.player).orElseThrow();var progress=old.families().get(family);
        var next=old.progress(family,progress.preserveLegacy(PowerMastery.ADVANCED,progress.legacyAbilities()));
        if(!next.equals(old)&&!PowerProgression.updatePlayer(f.player,old.revision(),next))throw new AssertionError("Cannot prepare component mastery");
        PowerProfiles.ensureAwakening(f.player);f.state().MP=HunterMana.maximum(f.player);
        net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);return f;
    }
    private static LivingEntity enemy(GameTestHelper h,FamilyTestFixture f){
        var target=FamilyTestFixture.enemy(h);target.setPos(f.player.position().add(0,0,5));return target;
    }
    private static AdhesiveGlob cast(GameTestHelper h,FamilyTestFixture f){
        HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(ID).name());
        var globs=h.getLevel().getEntitiesOfClass(AdhesiveGlob.class,f.player.getBoundingBox().inflate(24),g->g.ownedBy(f.player));
        h.assertTrue(globs.size()==1,"Actual native input creates one canonical adhesive delivery");return globs.getFirst();
    }
    private static void deliver(AdhesiveGlob glob){for(int tick=0;tick<20&&!glob.isRemoved()&&glob.phase()==0;tick++)glob.tick();}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void actualContactBindsWithoutDamageAndActualJumpSeversWithoutRefund(GameTestHelper h){
        try(var f=prepare(h,"poison")){
            var target=enemy(h,f);float health=target.getHealth();double before=HunterMana.current(f.player);
            var glob=cast(h,f);double paid=HunterMana.current(f.player);deliver(glob);
            h.assertTrue(paid<before&&glob.holding()&&PowerOperations.controlled(target,"root")&&target.getHealth()==health,
                    "One native payment establishes real grounded control with no extra damage");
            target.move(MoverType.SELF,new Vec3(0,.6,0));glob.tick();
            h.assertTrue(glob.isRemoved()&&!PowerOperations.controlled(target,"root")&&HunterMana.current(f.player)==paid,
                    "Actual loss of floor contact severs the owned root without a refund");
            target.discard();PowerCombat.clear(f.player);
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void protectedBodyStopsDeliveryWithoutBindingEitherBody(GameTestHelper h){
        try(var f=prepare(h,"poison");var ally=FamilyTestFixture.awakened(h)){
            var target=enemy(h,f);f.state().party=ally.state().party="adhesive_cover_scope";
            ally.player.setPos(f.player.position().add(0,0,2));ally.player.setNoGravity(true);h.getLevel().addNewPlayer(ally.player);
            float allyHealth=ally.player.getHealth(),targetHealth=target.getHealth();var glob=cast(h,f);deliver(glob);
            h.assertTrue(glob.phase()==2&&!glob.heldOnce()&&!PowerOperations.controlled(target,"root")
                            &&!PowerOperations.controlled(ally.player,"root")&&ally.player.getHealth()==allyHealth&&target.getHealth()==targetHealth,
                    "The first protected body stops this physical pellet safely before the hostile behind it");
            target.discard();PowerCombat.clear(f.player);
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void resistanceRejectsThePaidImpactWithoutInventingControl(GameTestHelper h){
        try(var f=prepare(h,"poison")){
            var target=enemy(h,f);target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            double before=HunterMana.current(f.player);var glob=cast(h,f);deliver(glob);
            h.assertTrue(HunterMana.current(f.player)<before&&glob.phase()==2&&!glob.heldOnce()&&!PowerOperations.controlled(target,"root"),
                    "A real resistant body defeats the committed delivery; it neither binds nor refunds spent energy");
            target.discard();PowerCombat.clear(f.player);
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void anotherCastersRealPaidBindingCannotBeStolenOrErased(GameTestHelper h){
        try(var f=prepare(h,"poison");var other=prepare(h,"chakra")){
            var target=enemy(h,f);f.state().party=other.state().party="adhesive_foreign_scope";
            other.player.setPos(f.player.position().add(3,0,0));
            Vec3 direction=target.getEyePosition().subtract(other.player.getEyePosition());
            other.player.setYRot((float)Math.toDegrees(Math.atan2(-direction.x,direction.z)));
            other.player.setXRot((float)-Math.toDegrees(Math.atan2(direction.y,direction.horizontalDistance())));
            double before=HunterMana.current(other.player);
            HunterAbilityRegistry.cast(other.player,PowerAbilities.byId("chakra_1").name());
            h.assertTrue(HunterMana.current(other.player)<before&&PowerOperations.controlled(target,"tether"),
                    "The independent caster pays for an actual native tether first");
            var glob=cast(h,f);deliver(glob);glob.discard();
            h.assertTrue(!glob.heldOnce()&&PowerOperations.controlled(target,"tether")&&!PowerOperations.controlled(target,"root"),
                    "Rejected adhesive contact and its cleanup preserve the other caster's original control");
            target.discard();PowerCombat.clear(f.player);PowerCombat.clear(other.player);
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void actualWorldWaterWashesOffTheOwnedFloorBond(GameTestHelper h){
        var f=prepare(h,"poison");var target=enemy(h,f);var glob=cast(h,f);deliver(glob);
        h.assertTrue(glob.holding(),"The actual native bond is established before water arrives");
        var foot=target.blockPosition();var original=h.getLevel().getBlockState(foot);
        h.getLevel().setBlock(foot,net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(),3);
        h.runAfterDelay(3,()->{
            try{
                h.assertTrue(target.isInWaterOrBubble()&&glob.isRemoved()&&!PowerOperations.controlled(target,"root"),
                        "Real world fluid contact washes off the adhesive and releases its exact control");
                h.getLevel().setBlock(foot,original,3);target.discard();PowerCombat.clear(f.player);f.close();h.succeed();
            }catch(Throwable error){h.getLevel().setBlock(foot,original,3);target.discard();PowerCombat.clear(f.player);f.close();throw error;}
        });
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=120)
    public static void ordinaryNativeTicksExpireControlAndRetireTheOwner(GameTestHelper h){
        var f=prepare(h,"poison");var target=enemy(h,f);var glob=cast(h,f);
        h.runAfterDelay(12,()->{
            h.assertTrue(glob.heldOnce()&&PowerOperations.controlled(target,"root"),"Real world ticks deliver the native bond");
            h.runAfterDelay(45,()->{
                try{
                    h.assertTrue(glob.isRemoved()&&!PowerOperations.controlled(target,"root"),"The original paid lifetime releases its native control without a permanent entity");
                    target.discard();PowerCombat.clear(f.player);f.close();h.succeed();
                }catch(Throwable error){target.discard();PowerCombat.clear(f.player);f.close();throw error;}
            });
        });
    }
}
