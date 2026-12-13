package com.huntersandgates.test;

import com.huntersandgates.progression.NativeStatProjectionConfig;
import com.huntersandgates.progression.UncappedStatChannels;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.util.ManaRules;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeCheckedManaGameTests {
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=100)
    public static void checkedNativeManaRejectsOverflowAndNegativeFreeCast(GameTestHelper h) {
        boolean prior = NativeStatProjectionConfig.ENABLED.get();
        try (var f = TestHunters.awakened(h)) {
            NativeStatProjectionConfig.ENABLED.set(true);
            f.state().Intelligence = 1_000_000;
            f.state().MP = 3_000_000_000d;
            int quote = ManaRules.cost(f.player, ManaRules.Band.APEX, 5, Integer.MAX_VALUE, 100);
            h.assertTrue(quote == -1, "Unrepresentable real native cost must be rejected, never int-saturated");
            h.assertTrue(!HunterMana.canAfford(f.player, quote), "Rejected quote must fail actual native precheck");
            h.assertTrue(!HunterMana.spend(f.player, quote), "Rejected quote must fail actual native debit");
            h.assertTrue(f.state().MP == 3_000_000_000d, "Rejected cast does not change native MP");
            NativeStatProjectionConfig.ENABLED.set(false);
            h.assertTrue(ManaRules.cost(f.player, ManaRules.Band.APEX,5,Integer.MAX_VALUE,100) == Integer.MAX_VALUE,
                    "Default-off preserves the legacy cost path");
        } finally { NativeStatProjectionConfig.ENABLED.set(prior); }
        h.succeed();
    }

    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=100)
    public static void checkedNativeManaPaysActualQuotesAtEveryCheckpoint(GameTestHelper h) {
        boolean prior = NativeStatProjectionConfig.ENABLED.get();
        try (var f = TestHunters.awakened(h)) {
            NativeStatProjectionConfig.ENABLED.set(true);
            for (int level : new int[]{10,50,100,250,1000,10000,100000,1000000}) {
                f.state().Intelligence = level;
                f.state().MP = 1_000_000_000;
                int cost = ManaRules.cost(f.player, ManaRules.Band.HIGH);
                int expected = (int)Math.ceil(Math.max(600,UncappedStatChannels.manaBasis(level)*.09));
                h.assertTrue(cost == expected, "Actual native output quote at checkpoint " + level);
                h.assertTrue(HunterMana.canAfford(f.player,cost) && HunterMana.spend(f.player,cost),
                        "Actual native payment at checkpoint " + level);
                h.assertTrue(f.state().MP == 1_000_000_000d-cost, "Exactly one native debit at " + level);
            }
            f.state().MP = Double.MAX_VALUE;
            h.assertTrue(!HunterMana.canAfford(f.player,20) && !HunterMana.spend(f.player,20),
                    "A double bank unable to represent the debit cannot fund a cast");
            h.assertTrue(f.state().MP == Double.MAX_VALUE, "Unrepresentable debit preserves bank");
            f.state().MP = Double.NaN;
            h.assertTrue(!HunterMana.canAfford(f.player,20) && !HunterMana.spend(f.player,20),
                    "Malformed MP cannot fund an effect");
        } finally { NativeStatProjectionConfig.ENABLED.set(prior); }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void checkedNativeManaQuarantinesMalformedResolvedStatsWithoutRewritingThem(GameTestHelper h) {
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try(var f=TestHunters.awakened(h)) {
            NativeStatProjectionConfig.ENABLED.set(true);
            for(double invalid:new double[]{Double.NaN,Double.POSITIVE_INFINITY,
                    com.huntersandgates.progression.UncappedProgressionRules.MAX_EXACT_INTEGER_STAT+1}) {
                var s=f.state(); s.Intelligence=invalid; s.Strength=invalid; s.Vitality=invalid; s.MP=900;
                h.assertTrue(NativeStatProjectionConfig.linear(invalid)==0,"Invalid channel contributes no derived attribute");
                h.assertTrue(ManaRules.cost(f.player,ManaRules.Band.HIGH)==-1,
                        "Malformed resolved Intelligence cannot become a cheap baseline quote");
                h.assertTrue(!HunterMana.canAfford(f.player,20)&&!HunterMana.spend(f.player,20),
                        "Direct integer payments cannot bypass malformed stat admission");
                h.assertTrue(s.MP==900&&Double.doubleToLongBits(s.Intelligence)==Double.doubleToLongBits(invalid)
                        &&Double.doubleToLongBits(s.Strength)==Double.doubleToLongBits(invalid)
                        &&Double.doubleToLongBits(s.Vitality)==Double.doubleToLongBits(invalid),
                        "Quarantine never rewrites saved raw investments or the original MP bank");
            }
        } finally {NativeStatProjectionConfig.ENABLED.set(prior);}
        h.succeed();
    }

    private static boolean privateDebit(String owner,String method,Class<?> amountType,
            net.minecraft.server.level.ServerPlayer actor,Number amount){
        try {
            var operation=Class.forName("net.solocraft.util."+owner).getDeclaredMethod(method,
                    net.minecraft.server.level.ServerPlayer.class,amountType);
            operation.setAccessible(true);
            Object argument=amountType==int.class?(Object)Integer.valueOf(amount.intValue()):(Object)Double.valueOf(amount.doubleValue());
            return (Boolean)operation.invoke(null,actor,argument);
        } catch(ReflectiveOperationException failure){throw new IllegalStateException("Pinned native payment helper changed",failure);}
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void checkedLegacyNativeHelpersDebitOnceAndRejectMalformedOrUnrepresentableBanks(GameTestHelper h){
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try(var f=TestHunters.awakened(h)){
            NativeStatProjectionConfig.ENABLED.set(true);f.state().Intelligence=10;
            for(String owner:new String[]{"AntaresCombatManager","GoliathCombatManager","GrandMarshalAbilityManager",
                    "BeastMonarchManager","LiuZhigangCombatManager","SungIlHwanCombatManager","WhiteFlameMonarchManager"}){
                f.state().MP=900;
                h.assertTrue(privateDebit(owner,"consumeMana",int.class,f.player,20)&&f.state().MP==880,
                        "Actual legacy integer helper debits once: "+owner);
                for(double balance:new double[]{Double.NaN,Double.POSITIVE_INFINITY,Double.MAX_VALUE}){
                    f.state().MP=balance;
                    h.assertTrue(!privateDebit(owner,"consumeMana",int.class,f.player,20)
                            &&Double.doubleToLongBits(f.state().MP)==Double.doubleToLongBits(balance),"Unsafe bank cannot fund "+owner);
                }
                f.state().MP=900;
                h.assertTrue(!privateDebit(owner,"consumeMana",int.class,f.player,-1)&&f.state().MP==900,"Denied integer quote cannot mint MP: "+owner);
            }
            for(String owner:new String[]{"AssassinSkillManager","DaggerThrowManager","RulersAuthorityManager"}){
                f.state().MP=900;
                h.assertTrue(privateDebit(owner,"consumeMana",double.class,f.player,20.5)&&f.state().MP==879.5,"Actual double helper debit: "+owner);
                for(double balance:new double[]{Double.NaN,Double.POSITIVE_INFINITY,Double.MAX_VALUE}){
                    f.state().MP=balance;
                    h.assertTrue(!privateDebit(owner,"consumeMana",double.class,f.player,20.5)
                            &&Double.doubleToLongBits(f.state().MP)==Double.doubleToLongBits(balance),"Unsafe double bank: "+owner);
                }
                f.state().MP=900;
                h.assertTrue(!privateDebit(owner,"consumeMana",double.class,f.player,Double.NaN)&&f.state().MP==900,"Nonfinite double quote rejected: "+owner);
            }
            f.state().MP=900;
        }finally{NativeStatProjectionConfig.ENABLED.set(prior);}
        h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void checkedLegacyNativePrechecksAndPartialDrainSemanticsRemainNative(GameTestHelper h){
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try(var f=TestHunters.awakened(h)){
            NativeStatProjectionConfig.ENABLED.set(true);f.state().Intelligence=10;
            for(String owner:new String[]{"AntaresCombatManager","WhiteFlameMonarchManager"}){
                f.state().MP=5;
                h.assertTrue(!privateDebit(owner,"drainMana",int.class,f.player,20)&&f.state().MP==5,"Native insufficient drain stays unchanged: "+owner);
            }
            for(String owner:new String[]{"LiuZhigangCombatManager","SungIlHwanCombatManager"}){
                f.state().MP=5;
                h.assertTrue(privateDebit(owner,"drainMana",int.class,f.player,20)&&f.state().MP==0,"Native partial drain stays unchanged: "+owner);
            }
            f.state().MP=Double.MAX_VALUE;
            h.assertTrue(!privateDebit("BeastMonarchManager","canAffordMana",int.class,f.player,20)
                    &&!privateDebit("FrostMonarchManager","hasMana",int.class,f.player,20),"Native prechecks reject unrepresentable debit");
            f.state().MP=900;
        }finally{NativeStatProjectionConfig.ENABLED.set(prior);}
        h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void checkedNativeMageQuotesCannotHideOverflowBehindMinimumFloors(GameTestHelper h){
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try(var f=TestHunters.awakened(h)){
            NativeStatProjectionConfig.ENABLED.set(true);f.state().Intelligence=100_000_000_000_000d;f.state().MP=1_000_000_000_000d;
            var qte=net.solocraft.util.QTEResult.MISS;
            h.assertTrue(net.solocraft.util.OrbOfAvariceManager.adjustManaCost(f.player,Double.MAX_VALUE)==-1,"Actual Orb conversion rejects saturation");
            h.assertTrue(net.solocraft.util.ArcaneMageSpellManager.manaCost(f.player,net.solocraft.util.ArcaneMageSpellManager.CONVERGENCE,5,qte)==-1,"Arcane floor cannot erase denial");
            h.assertTrue(net.solocraft.util.BarrierMageSpellManager.manaCost(f.player,net.solocraft.util.BarrierMageSpellManager.ABSOLUTE_BASTION,5,qte)==-1,"Barrier floor cannot erase denial");
            h.assertTrue(net.solocraft.util.CurseMageSpellManager.manaCost(f.player,net.solocraft.util.CurseMageSpellManager.CULLING,5,qte)==-1,"Curse floor cannot erase denial");
            h.assertTrue(net.solocraft.util.FireMageSpellManager.manaCost(f.player,net.solocraft.util.FireMageSpellManager.HEAVENFALL,5,qte)==-1,"Fire price rejects saturation");
            h.assertTrue(net.solocraft.util.StormMageSpellManager.manaCost(f.player,net.solocraft.util.StormMageSpellManager.SKYBREAKER,5,qte)==-1,"Storm floor cannot erase denial");
            net.solocraft.util.CooldownManager.clear(f.player,net.solocraft.util.ArcaneMageSpellManager.CONVERGENCE);
            h.assertTrue(!net.solocraft.util.ArcaneMageSpellManager.cast(f.player,net.solocraft.util.ArcaneMageSpellManager.CONVERGENCE,qte)
                    &&f.state().MP==1_000_000_000_000d&&!net.solocraft.util.CooldownManager.isOnCooldown(f.player,net.solocraft.util.ArcaneMageSpellManager.CONVERGENCE),
                    "Real native spell denies before cooldown, mana debit or effect");
            f.state().Intelligence=10;
            h.assertTrue(net.solocraft.util.OrbOfAvariceManager.adjustManaCost(f.player,20)==20,"Rejected quote scope cannot poison later ordinary prices");
            net.solocraft.util.ArcaneMageSpellManager.resetPlayerState(f.player);
        }finally{NativeStatProjectionConfig.ENABLED.set(prior);}
        h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void checkedNativeTankerCommitRechecksBeforeStateAndExcludesFlatReservoirs(GameTestHelper h){
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try(var f=TestHunters.awakened(h)){
            NativeStatProjectionConfig.ENABLED.set(true);f.state().Intelligence=10;f.state().Mana=2000;
            String skill=net.solocraft.util.TankerSkillManager.TAUNT;
            int ordinary=net.solocraft.util.TankerSkillManager.manaCost(f.player,skill);
            f.state().Mana=102000;
            h.assertTrue(net.solocraft.util.TankerSkillManager.manaCost(f.player,skill)==ordinary,"Stored flat reservoir cannot inflate native Tanker cost");
            h.assertTrue(net.solocraft.util.TankerSkillManager.beaconCost(Double.MAX_VALUE,20,.1)==-1,"Native Tanker pure conversion rejects overflow");
            var changed=new java.util.concurrent.atomic.AtomicInteger();
            f.state().MP=Double.MAX_VALUE;
            try{
                var commit=net.solocraft.util.TankerSkillManager.class.getDeclaredMethod("commitCast",net.minecraft.server.level.ServerPlayer.class,String.class,Runnable.class,Runnable.class);
                commit.setAccessible(true);
                boolean accepted=(Boolean)commit.invoke(null,f.player,skill,(Runnable)changed::incrementAndGet,(Runnable)changed::incrementAndGet);
                h.assertTrue(!accepted&&changed.get()==0&&f.state().MP==Double.MAX_VALUE,"Actual native state and feedback callbacks cannot precede a rejected debit");
            }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
            f.state().MP=900;
        }finally{NativeStatProjectionConfig.ENABLED.set(prior);}
        h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void checkedNativeShadowQuotesPreserveRosterAndRejectExtremeIntegerSaturation(GameTestHelper h){
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        var shadow=new net.minecraft.nbt.CompoundTag();shadow.putString("type","kamish");shadow.putInt("level",10);
        try{
            var method=net.solocraft.util.ShadowMonarchManager.class.getDeclaredMethod("summonManaCost",net.minecraft.nbt.CompoundTag.class);
            method.setAccessible(true);
            NativeStatProjectionConfig.ENABLED.set(false);int original=(Integer)method.invoke(null,shadow);
            NativeStatProjectionConfig.ENABLED.set(true);
            h.assertTrue((Integer)method.invoke(null,shadow)==original&&original>0,"Ordinary native summon pricing stays identical");
            shadow.putInt("level",Integer.MAX_VALUE);var before=shadow.copy();
            h.assertTrue((Integer)method.invoke(null,shadow)==-1&&shadow.equals(before),"Extreme native summon quote is rejected without rewriting the roster");
            h.assertTrue(net.solocraft.util.ShadowHealingRules.manaCost(Double.MAX_VALUE)==-1
                    &&net.solocraft.util.ShadowHealingRules.manaCost(Double.NaN)==-1,"Native healing quote cannot saturate or turn malformed work free");
            h.assertTrue(net.solocraft.util.ShadowHealingRules.manaCost(400)==100&&net.solocraft.util.ShadowHealingRules.manaCost(0)==0,"Ordinary native healing remains unchanged");
        }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
        finally{NativeStatProjectionConfig.ENABLED.set(prior);}
        h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void checkedNativeRangerAndShadowPrechecksUseActualRepresentableMp(GameTestHelper h){
        boolean prior=NativeStatProjectionConfig.ENABLED.get();
        try(var f=TestHunters.awakened(h)){
            NativeStatProjectionConfig.ENABLED.set(true);f.state().Intelligence=10;
            try{
                var ranger=net.solocraft.util.RangerCombatManager.class.getDeclaredMethod("spendMana",net.minecraft.server.level.ServerPlayer.class,double.class,int.class);
                var afford=net.solocraft.util.RangerCombatManager.class.getDeclaredMethod("canAffordMana",net.minecraft.server.level.ServerPlayer.class,double.class);
                var shadow=net.solocraft.util.ShadowMonarchManager.class.getDeclaredMethod("hasSummonMana",net.minecraft.world.entity.player.Player.class,int.class);
                ranger.setAccessible(true);afford.setAccessible(true);shadow.setAccessible(true);
                f.state().MP=123.125;
                h.assertTrue((Boolean)ranger.invoke(null,f.player,20.25d,40)&&f.state().MP==102.875,"Actual native Ranger fraction debits exactly once");
                for(double balance:new double[]{Double.NaN,Double.POSITIVE_INFINITY,Double.MAX_VALUE}){
                    f.state().MP=balance;
                    h.assertTrue(!(Boolean)ranger.invoke(null,f.player,20d,40)&&!(Boolean)afford.invoke(null,f.player,20d)
                            &&!(Boolean)shadow.invoke(null,f.player,20),"Native ranged/summon admission cannot bypass invalid or unrepresentable MP");
                    h.assertTrue(Double.doubleToLongBits(f.state().MP)==Double.doubleToLongBits(balance),"Rejected admission never changes the saved bank");
                }
                f.state().MP=900;
                h.assertTrue(!(Boolean)shadow.invoke(null,f.player,-1)&&f.state().MP==900,"Rejected native summon quote is never free");
            }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
        }finally{NativeStatProjectionConfig.ENABLED.set(prior);}
        h.succeed();
    }

    // Both immediate-exit cases require an idle generation queue. In
    // 151149679489 the second ran among 49 unrelated cases, with 1,551
    // pending claims at 30 s. Isolate the batch while keeping the same
    // global readiness predicate, wall bound and gameplay budget.
    private static void checkedRegenReady(GameTestHelper h,Runnable operation) {
        long preparationStarted=System.nanoTime();
        var origin=h.absolutePos(net.minecraft.core.BlockPos.ZERO);
        var chunks=java.util.List.of(new net.minecraft.world.level.ChunkPos(origin).toLong());
        NativeFixtureReadiness.run(h,"malformed-native-regeneration",()->NativeFixtureReadiness.generationQuiet(h.getLevel()),
                100,operation,()->{},()->"native generation must be quiet before an immediate fixture exit/"
                        +NativeFixtureReadiness.describe(h.getLevel(),chunks,origin.getY(),preparationStarted));
    }

    @GameTest(batch="huntersgates_checked_regeneration",template="formation_arena",setupTicks=4,timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+100)
    public static void checkedNativeRegenMalformedFlatCannotRefillMana(GameTestHelper h) {
        checkedRegenReady(h,()->{
            boolean prior=NativeStatProjectionConfig.ENABLED.get();
            try(var f=TestHunters.awakened(h)) {
                NativeStatProjectionConfig.ENABLED.set(true);
                var s=f.state();s.Intelligence=10;s.Mana=HunterMana.maximum(f.player);
                double base=NativeStatProjectionConfig.linear(net.solocraft.api.HunterStats.intelligence(f.player))/10;
                for(double bad:new double[]{Double.NaN,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY}) {
                    s.manaregen=bad;s.MP=123;net.solocraft.procedures.ManaRegenProcedure.execute(f.player);
                    h.assertTrue(Math.abs(s.MP-(123+base))<1e-6,
                            "Malformed flat regen must not refill or drain native MP: actual="+s.MP+" expected="+(123+base));
                    h.assertTrue(Double.doubleToRawLongBits(s.manaregen)==Double.doubleToRawLongBits(bad),
                            "Keep the malformed original saved modifier for quarantine");
                }
                s.manaregen=-2;s.MP=123;net.solocraft.procedures.ManaRegenProcedure.execute(f.player);
                h.assertTrue(Math.abs(s.MP-(121+base))<1e-6,"Legitimate finite negative flat modifiers retain native behavior");
                NativeStatProjectionConfig.ENABLED.set(false);s.manaregen=Double.NaN;s.MP=123;
                net.solocraft.procedures.ManaRegenProcedure.execute(f.player);
                h.assertTrue(Double.isNaN(s.MP),"Default legacy mode retains the original native NaN behavior");
            } finally {NativeStatProjectionConfig.ENABLED.set(prior);}
            h.succeed();
        });
    }

    @GameTest(batch="huntersgates_checked_regeneration",template="formation_arena",setupTicks=4,timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+100)
    public static void checkedNativeRegenMalformedBankAndCapacityArePreserved(GameTestHelper h) {
        checkedRegenReady(h,()->{
            boolean prior=NativeStatProjectionConfig.ENABLED.get();
            try(var f=TestHunters.awakened(h)) {
                NativeStatProjectionConfig.ENABLED.set(true);
                var s=f.state();s.Intelligence=10;s.manaregen=1;
                for(double bad:new double[]{Double.NaN,Double.POSITIVE_INFINITY,-1}) {
                    s.Mana=2000;s.MP=bad;net.solocraft.procedures.ManaRegenProcedure.execute(f.player);
                    h.assertTrue(Double.doubleToRawLongBits(s.MP)==Double.doubleToRawLongBits(bad),
                            "Invalid saved MP must not be silently converted into spendable mana: "+bad+" became "+s.MP);
                    s.MP=123;s.Mana=bad;net.solocraft.procedures.ManaRegenProcedure.execute(f.player);
                    h.assertTrue(s.MP==123&&Double.doubleToRawLongBits(s.Mana)==Double.doubleToRawLongBits(bad),
                            "Invalid saved capacity must not refill/erase MP or rewrite the original maximum");
                }
            } finally {NativeStatProjectionConfig.ENABLED.set(prior);}
            h.succeed();
        });
    }
}
