package com.huntersandgates.test;

import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.mojang.logging.LogUtils;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import yesman.epicfight.api.event.EpicFightEventHooks;
import yesman.epicfight.api.event.IdentifierProvider;
import yesman.epicfight.api.event.types.entity.TakeDamageEvent;
import yesman.epicfight.api.utils.AttackResult;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.registry.entries.EpicFightSkills;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.skill.guard.GuardSkill;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/**
 * Exercise the real pinned native skills and incoming-damage resolution. This
 * directly invokes tryHurt, not the complete vanilla health transaction. No synthesized
 * BLOCKED/PARRIED result, canceled damage event, replacement animation, or
 * production grant of skills/stamina. Only disposable survival fixtures are set up.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeDefenseGameTests {
    private static final org.slf4j.Logger LOG=LogUtils.getLogger();
    private static final IdentifierProvider OBSERVER=IdentifierProvider.constant("huntersgates_test:native_defense_observation");
    private NativeDefenseGameTests(){}

    private record Outcome(boolean canceled,boolean parried,AttackResult.ResultType result,float damage){}
    private static final class Defense implements AutoCloseable {
        final TestHunters fixture;
        final ServerPlayer p;
        final ServerPlayerPatch patch;
        final GameTestHelper helper;
        final SkillContainer guard;
        Outcome observed;
        AttackResult resolved;
        Defense(GameTestHelper helper){
            this.helper=helper;
            fixture=TestHunters.awakened(helper);
            p=fixture.player;
            try{
                // Register the mock actor in the actual level so native join initialization
                // supplies weight, stamina and skill defaults (as in PowerMechanicsGameTests).
                var origin=helper.absolutePos(BlockPos.ZERO);
                p.setPos(origin.getX()+3.5,origin.getY()+2,origin.getZ()+3.5);
                p.setNoGravity(true);
                helper.getLevel().addNewPlayer(p);
                helper.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(p,
                        net.solocraft.api.hunter.HunterClassRegistry.byId(net.minecraft.resources.ResourceLocation.parse("sololeveling:tanker")).orElseThrow()),
                        "The actual native Tank class owns this disposable defense fixture");
                p.setData(PowerProfiles.FAMILY,"1:kinetic");
                PowerProfiles.ensureAwakening(p);
                helper.assertTrue(com.huntersandgates.classes.HunterClassAccess.role(p)
                                .filter(role->role==com.huntersandgates.classes.HunterRole.TANKER).isPresent(),
                        "Historical Kinetic data cannot replace the native Tank class");
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
                p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
                p.setYRot(0);p.setXRot(0);
                p.setOnGround(true);
                // A fresh test player has no actual elapsed login ticks. Start the
                // disposable clock beyond the native parry re-arm interval.
                p.tickCount=200;
                patch=EpicFightCapabilities.getServerPlayerPatch(p);
                helper.assertTrue(patch!=null,"Missing pinned Epic Fight ServerPlayerPatch");
                patch.toMode(PlayerPatch.PlayerMode.EPICFIGHT,false);
                helper.assertTrue(patch.getMaxStamina()>0,"Native stamina attribute unavailable");
                patch.setStamina(patch.getMaxStamina());
                guard=patch.getSkill(SkillSlots.GUARD);
                patch.getEventListener().registerContextAwareEvent(
                    EpicFightEventHooks.Entity.TAKE_DAMAGE_INCOME,
                    (event,context)->observed=new Outcome(event.isCanceled(),event.isParried(),event.getResult(),event.getDamage()),
                    OBSERVER,Integer.MIN_VALUE+1);
            }catch(RuntimeException|Error ex){fixture.close();throw ex;}
        }
        void hold(boolean parry){
            GuardSkill skill=parry?EpicFightSkills.PARRYING.get():EpicFightSkills.GUARD.get();
            helper.assertTrue(guard.setSkill(skill,true),"Native guard slot rejected skill");
            helper.assertTrue(skill.isHoldingWeaponAvailable(patch,patch.getPrimaryItemCapability(),GuardSkill.BlockType.GUARD),
                    "Native iron sword must support guard");
            if(parry)helper.assertTrue(skill.isHoldingWeaponAvailable(patch,patch.getPrimaryItemCapability(),GuardSkill.BlockType.ADVANCED_GUARD),
                    "Native iron sword must support active parry");
            // Native hold/cast request validates skill, state, weapon and resource.
            helper.assertTrue(guard.requestHold(patch,new CompoundTag()),"Native guard hold request failed");
            helper.assertTrue(guard.isActivated()&&patch.isHoldingSkill(skill),"Native guard did not activate");
        }
        void release(){
            helper.assertTrue(guard.requestCancel(patch,new CompoundTag()),"Native guard cancellation rejected");
            helper.assertTrue(!guard.isActivated()&&!patch.isHoldingAny(),"Native guard did not release");
        }
        void hit(boolean front,float amount){
            observed=null;
            var view=p.getViewVector(1).multiply(1,0,1).normalize();
            helper.assertTrue(view.lengthSqr()>.9,"Invalid test look direction");
            var source=p.position().add(view.scale(front?1.8:-1.8));
            Husk attacker=EntityType.HUSK.create(p.serverLevel());
            helper.assertTrue(attacker!=null,"Cannot create native damage-source entity");
            attacker.setPos(source.x,source.y,source.z);attacker.setNoAi(true);attacker.setNoGravity(true);
            p.serverLevel().addFreshEntity(attacker);
            try{
                // The embedded transport is not a logged-in player connection; vanilla
                // ServerPlayer.hurt can short-circuit on login protection. Invoke Epic
                // Fight's native incoming resolution with a real entity damage source.
                // The live-client fixture separately tests the whole hurt/health path.
                resolved=patch.tryHurt(p.damageSources().mobAttack(attacker),amount);
                helper.assertTrue(observed!=null,"Native tryHurt did not reach its actual incoming damage hook");
            }finally{attacker.discard();}
        }
        @Override public void close(){
            try{
                patch.getEventListener().removeListenersBelongTo(OBSERVER);
                if(patch.isHoldingAny())guard.requestCancel(patch,new CompoundTag());
                p.stopUsingItem();
                PowerCombat.clear(p);
            }finally{fixture.close();}
        }
    }

    @GameTest(template="empty",timeoutTicks=80)
    public static void nativeTankSwordGuardResolvesBlockedDamageSpendsStaminaWithoutRetiredEnergy(GameTestHelper helper){
        try(var d=new Defense(helper)){
            d.hold(false);
            float health=d.p.getHealth(),stamina=d.patch.getStamina();
            d.hit(true,12);
            helper.assertTrue(d.observed.canceled&&d.observed.result==AttackResult.ResultType.BLOCKED&&!d.observed.parried,
                    "Native GuardSkill must resolve the actual front hit as a normal block");
            helper.assertTrue(!d.resolved.resultType.dealtDamage(),"Native guard must reject damage before health application");
            helper.assertTrue(d.patch.getStamina()<stamina,"A native guard must pay stamina");
            helper.assertTrue(PowerCombat.kineticEnergy(d.p)==0,"An actual native Tank guard must not revive retired Kinetic energy");
            LOG.info("PHASE2_NATIVE_DEFENSE guard health={} -> {}, stamina={} -> {}, kinetic={}, nativeAnimation={}",
                health,d.p.getHealth(),stamina,d.patch.getStamina(),PowerCombat.kineticEnergy(d.p),
                d.patch.getAnimator().getPlayerFor(null).getRealAnimation().registryName());
            d.release();
        }
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=80)
    public static void nativeTankParryUsesNativeWindowAndStaminaWithoutRetiredEnergy(GameTestHelper helper){
        try(var d=new Defense(helper)){
            d.hold(true);
            float health=d.p.getHealth(),stamina=d.patch.getStamina();
            d.hit(true,12);
            helper.assertTrue(d.observed.canceled&&d.observed.result==AttackResult.ResultType.BLOCKED&&d.observed.parried,
                    "Actual timely front hit must use the native parry window");
            helper.assertTrue(!d.resolved.resultType.dealtDamage()&&d.patch.getStamina()<stamina,"Native parry must reject damage and pay stamina");
            helper.assertTrue(PowerCombat.kineticEnergy(d.p)==0,"A native Tank parry must not revive retired Kinetic energy");
            LOG.info("PHASE2_NATIVE_DEFENSE parry health={} -> {}, stamina={} -> {}, kinetic={}, nativeAnimation={}",
                health,d.p.getHealth(),stamina,d.patch.getStamina(),PowerCombat.kineticEnergy(d.p),
                d.patch.getAnimator().getPlayerFor(null).getRealAnimation().registryName());
            d.release();
        }
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=80)
    public static void nativeRearHitResolutionBypassesFrontGuardAndDoesNotCreditKinetic(GameTestHelper helper){
        try(var d=new Defense(helper)){
            d.hold(false);
            float health=d.p.getHealth();
            d.hit(false,4);
            helper.assertTrue(!d.observed.canceled&&d.observed.result==AttackResult.ResultType.SUCCESS&&!d.observed.parried,
                    "Native front guard must not turn a rear hit into a block");
            helper.assertTrue(d.resolved.resultType.dealtDamage(),"Rear hit must be allowed through to normal health calculation");
            helper.assertTrue(PowerCombat.kineticEnergy(d.p)==0,"Unblocked rear damage cannot charge Kinetic");
            LOG.info("PHASE2_NATIVE_DEFENSE rear nativeResult={}, kinetic={}",d.resolved.resultType,PowerCombat.kineticEnergy(d.p));
            d.release();
        }
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=80)
    public static void nativeDodgeRejectsExhaustedStaminaAndExecutesWithRealCost(GameTestHelper helper){
        try(var d=new Defense(helper)){
            var slot=d.patch.getSkill(SkillSlots.DODGE);
            var roll=EpicFightSkills.ROLL.get();
            helper.assertTrue(slot.setSkill(roll,true),"Native dodge slot rejected Roll");
            var args=new CompoundTag();args.putInt("direction",0);args.putFloat("yRot",0);
            // Exact native request path, with its own cost predicate. Never
            // invoke executeOnServer directly, manually debit or force the pose.
            float expected=roll.getDefaultConsumptionAmount(d.patch);
            helper.assertTrue(expected>0,"Native Roll must have a positive configured cost");
            d.patch.setStamina(0);
            var before=d.patch.getAnimator().getPlayerFor(null).getRealAnimation().registryName();
            helper.assertTrue(!slot.requestCasting(d.patch,args),"Native Roll must reject empty stamina");
            helper.assertTrue(d.patch.getStamina()==0&&java.util.Objects.equals(before,d.patch.getAnimator().getPlayerFor(null).getRealAnimation().registryName()),
                    "Rejected dodge must not debit or start an animation");
            d.patch.setStamina(d.patch.getMaxStamina());
            float stamina=d.patch.getStamina();
            helper.assertTrue(stamina>=expected,"Fixture must afford the real native cost");
            helper.assertTrue(slot.requestCasting(d.patch,args),"Native paid Roll request rejected");
            var actual=d.patch.getAnimator().getPlayerFor(null).getRealAnimation().registryName();
            helper.assertTrue(Animations.BIPED_ROLL_FORWARD.registryName().equals(actual),"Native Roll must select the original forward animation");
            helper.assertTrue(d.patch.getStamina()<stamina&&d.patch.getStamina()>=0,"Native Roll must debit stamina");
            LOG.info("PHASE2_NATIVE_DEFENSE dodge nativeCost={}, stamina={} -> {}, nativeAnimation={}",expected,stamina,d.patch.getStamina(),actual);
        }
        helper.succeed();
    }
}
