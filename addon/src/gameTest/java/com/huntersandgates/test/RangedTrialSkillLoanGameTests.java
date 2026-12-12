package com.huntersandgates.test;

import com.huntersandgates.families.sans.ranged.RangedJobTrial;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.PowerCombat;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.Optional;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;

/** Detached loan custody regressions. Reflection exercises only the bounded
 * value/cleanup owner; no live trial, world journal, certificate, native job or
 * cast entitlement is created. Controlled learned entries use native APIs. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedTrialSkillLoanGameTests {
    private static final String TYPE="com.huntersandgates.families.sans.ranged.RangedTrialSkills";
    private static final List<String> ROOTS=List.of("gaster_blaster","bone_barrage","sans_soul_grip","shortcut","sans_emergency_shortcut");
    private static Class<?> type(String suffix){
        try{return Class.forName(TYPE+suffix);}catch(ReflectiveOperationException failure){throw new AssertionError(failure);}
    }
    private static Object call(Object target,String name,Class<?>[] parameters,Object... args){
        try{
            var method=(target instanceof Class<?> clazz?clazz:target.getClass()).getDeclaredMethod(name,parameters);
            method.setAccessible(true);return method.invoke(target instanceof Class<?>?null:target,args);
        }catch(InvocationTargetException failure){
            if(failure.getCause() instanceof RuntimeException runtime)throw runtime;
            if(failure.getCause() instanceof Error error)throw error;
            throw new AssertionError("Original loan owner failed",failure.getCause());
        }catch(ReflectiveOperationException failure){throw new AssertionError("Original loan API changed",failure);}
    }
    @SuppressWarnings("unchecked") private static Optional<Object> capture(ServerPlayer p){
        return (Optional<Object>)call(type(""),"capture",new Class<?>[]{ServerPlayer.class},p);
    }
    private static Object decode(CompoundTag tag){return call(type("$Loan"),"decode",new Class<?>[]{CompoundTag.class},tag);}
    private static CompoundTag encode(Object loan){return (CompoundTag)call(loan,"encode",new Class<?>[]{});}
    private static boolean restore(Object loan,ServerPlayer p){return (Boolean)call(loan,"restore",new Class<?>[]{ServerPlayer.class},p);}
    private static String name(String id){return PowerCatalog.get().abilities().get(id).name();}
    private static void learn(GameTestHelper h,ServerPlayer p,String id){
        h.assertTrue(NativeHunterAccess.hasLearned(p,name(id))||NativeHunterAccess.learn(p,name(id)),"Native fixture learns the exact registered skill "+id);
    }
    private static void noLoanRight(GameTestHelper h,ServerPlayer p){
        h.assertTrue(RangedJobTrial.trialSkills(p).isEmpty()&&!RangedJobTrial.certified(p)
                        &&!RangedJobTrial.completedNativeJob(p),
                "A detached loan or learned name cannot reserve an arena, certify a trial or complete the native job");
        for(String id:ROOTS)h.assertTrue(!PowerCombat.canUseAbility(p,id),"Only a live original trial or real earned job may authorize "+id);
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_ranged_originalloanrevokesonlyborrowedskillswithoutrefund")
    public static void originalLoanRevokesOnlyBorrowedSkillsWithoutRefund(GameTestHelper h){
        try(var f=TestHunters.awakened(h)){
            learn(h,f.player,"reinforcement_1");learn(h,f.player,ROOTS.getFirst());
            h.assertTrue(NativeHunterAccess.equip(f.player,name("reinforcement_1"),1)
                            &&NativeHunterAccess.equip(f.player,name(ROOTS.getFirst()),2),"Original learned skills occupy real native slots");
            f.state().PselectedPower=name("reinforcement_1");
            var learnedBefore=List.copyOf(NativeHunterAccess.learned(f.player));
            var loan=capture(f.player).orElseThrow();
            h.assertTrue(encode(loan).getInt("learned")==1,"Original learned root is recorded without inventing ownership");
            for(int i=1;i<ROOTS.size();i++){
                learn(h,f.player,ROOTS.get(i));
                h.assertTrue(NativeHunterAccess.equip(f.player,name(ROOTS.get(i)),i+2),"Borrowed fixture root occupies its native slot");
            }
            f.state().PselectedPower=name("bone_barrage");f.state().Intelligence=100;f.state().Mana=1000;f.state().MP=800;
            h.assertTrue(HunterMana.spend(f.player,20),"Actual native debit precedes cleanup");
            AbilityCooldowns.set(f.player,"huntersgates","bone_barrage",100);
            double paid=HunterMana.current(f.player);int cooldown=AbilityCooldowns.remainingTicks(f.player,"huntersgates","bone_barrage");
            var session=PowerCombat.castSession(f.player);
            h.assertTrue(restore(loan,f.player)&&restore(loan,f.player),"Original loan removal settles and is idempotent");
            h.assertTrue(NativeHunterAccess.learned(f.player).equals(learnedBefore)
                            &&NativeHunterAccess.equipped(f.player,1).equals(name("reinforcement_1"))
                            &&NativeHunterAccess.equipped(f.player,2).equals(name(ROOTS.getFirst()))
                            &&NativeHunterAccess.selectedSkill(f.player).equals(name("reinforcement_1")),
                    "Original learned entries, slots and available original selection survive borrowed-only cleanup");
            for(int slot=3;slot<=6;slot++)h.assertTrue(NativeHunterAccess.equipped(f.player,slot).isBlank(),"Only borrowed native slots are cleared");
            h.assertTrue(HunterMana.current(f.player)==paid&&AbilityCooldowns.remainingTicks(f.player,"huntersgates","bone_barrage")==cooldown
                            &&PowerCombat.isCurrentSession(f.player,session)&&f.state().JOB==0,
                    "Cleanup refunds no native payment, resets no cooldown/session and grants no job");
            noLoanRight(h,f.player);
        }h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_ranged_originalloanpreservesnewunrelatedselection")
    public static void originalLoanPreservesNewUnrelatedSelection(GameTestHelper h){
        try(var f=TestHunters.awakened(h)){
            learn(h,f.player,"reinforcement_1");f.state().PselectedPower=name("reinforcement_1");
            var loan=capture(f.player).orElseThrow();
            learn(h,f.player,"bone_barrage");learn(h,f.player,"super_strength_1");
            h.assertTrue(NativeHunterAccess.equip(f.player,name("super_strength_1"),1),"New unrelated native selection has an actual learned slot");
            f.state().PselectedPower=name("super_strength_1");
            h.assertTrue(restore(loan,f.player)&&NativeHunterAccess.selectedSkill(f.player).equals(name("super_strength_1"))
                            &&NativeHunterAccess.equipped(f.player,1).equals(name("super_strength_1"))
                            &&NativeHunterAccess.hasLearned(f.player,name("super_strength_1"))
                            &&!NativeHunterAccess.hasLearned(f.player,name("bone_barrage")),
                    "Borrowed cleanup preserves a later legitimate native skill/slot/selection without rewinding the full learned list");
            noLoanRight(h,f.player);
        }h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_ranged_detachedloancodecboundsandcopiednamesgrantnorights")
    public static void detachedLoanCodecBoundsAndCopiedNamesGrantNoRights(GameTestHelper h){
        var valid=new CompoundTag();valid.putInt("learned",31);valid.putString("selected","é".repeat(128));
        var original=valid.copy();var loan=decode(valid);valid.putInt("learned",0);var read=encode(loan);read.putString("selected","changed");
        h.assertTrue(original.equals(encode(loan)),"Bounded loan value is detached from input and readout mutation");
        for(int variant=0;variant<6;variant++){
            var malformed=original.copy();
            if(variant==0)malformed.putInt("learned",32);else if(variant==1)malformed.putInt("learned",-1);
            else if(variant==2)malformed.putString("learned","1");else if(variant==3)malformed.putString("selected","é".repeat(129));
            else if(variant==4)malformed.putString("selected","original\nforeign");else malformed.putBoolean("foreign",true);
            boolean rejected=false;try{decode(malformed);}catch(IllegalArgumentException expected){rejected=true;}
            h.assertTrue(rejected,"Out-of-bound, mistyped and unknown original loan custody cannot be accepted");
        }
        try(var f=TestHunters.awakened(h)){
            for(String id:ROOTS)learn(h,f.player,id);
            f.player.getPersistentData().put("huntersgates_sans_ranged_trial",original.copy());
            noLoanRight(h,f.player);
        }h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_ranged_inconsistentoriginalslotblocksloanwithoutrewriting")
    public static void inconsistentOriginalSlotBlocksLoanWithoutRewriting(GameTestHelper h){
        try(var f=TestHunters.awakened(h)){
            h.assertTrue(!NativeHunterAccess.hasLearned(f.player,name("bone_barrage")),"Fresh native class fixture has no borrowed skill");
            // Controlled malformed native slot, never a learned skill or a cast.
            net.solocraft.procedures.SkillSlotHelper.setSlot(f.state(),3,name("bone_barrage"));
            var before=f.state().serializeNBT(f.player.registryAccess()).copy();
            h.assertTrue(capture(f.player).isEmpty()&&before.equals(f.state().serializeNBT(f.player.registryAccess())),
                    "A pre-existing unlearned native slot blocks the loan and remains intact for custody review");
            noLoanRight(h,f.player);
        }h.succeed();
    }
}
