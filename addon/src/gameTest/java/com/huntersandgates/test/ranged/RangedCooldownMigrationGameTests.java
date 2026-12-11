package com.huntersandgates.test.ranged;

import com.huntersandgates.families.sans.ranged.*;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.mixin.RangedAbilityCooldownKeyAccess;
import com.huntersandgates.mixin.RangedCooldownPrefixAccess;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.util.CooldownManager;

/** Native clock migration components only. Controlled ownership setup is not
 * earned progression, custody restoration or full migration acceptance.
 * Staged, unregistered and unexecuted pending foundation qualification. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedCooldownMigrationGameTests {
    private static final String CANONICAL="gaster_blaster",ALIAS="sans_blaster_wall";
    private static FamilyTestFixture owner(GameTestHelper h){
        var fixture=FamilyTestFixture.unawakened(h);
        h.assertTrue(HunterClassRegistry.assign(fixture.player,HunterClassRegistry.FIGHTER),"Actual native awakening fixture");
        fixture.qualifyNativeJobIdentity(h,"judgment");
        return fixture;
    }
    private static String nativeKey(String root){return RangedAbilityCooldownKeyAccess.nativeKey(HuntersGates.ID,root);}
    private static String expiry(String root){return RangedCooldownPrefixAccess.expiryPrefix()+nativeKey(root);}
    private static String full(String root){return RangedCooldownPrefixAccess.fullDurationPrefix()+nativeKey(root);}
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_nativealiasdeadlineextendscanonicaloncewithoutresourceoraliaschanges")
    public static void nativeAliasDeadlineExtendsCanonicalOnceWithoutResourceOrAliasChanges(GameTestHelper h){
        try(var f=owner(h)){
            AbilityCooldowns.set(f.player,HuntersGates.ID,CANONICAL,40);
            CooldownManager.setFullDuration(f.player,nativeKey(ALIAS),120);
            var raw=f.player.getPersistentData();long alias=raw.getLong(expiry(ALIAS));double mana=f.state().MP;
            h.assertTrue(RangedNativeProbe.preserveGroupDeadlines(f.player)==1,"One native clock transfer");
            h.assertTrue(AbilityCooldowns.remainingTicks(f.player,HuntersGates.ID,CANONICAL)==120
                    &&raw.getBoolean(full(CANONICAL)),"Longest deadline and native duration mode retained");
            h.assertTrue(raw.getLong(expiry(ALIAS))==alias&&raw.getBoolean(full(ALIAS))&&f.state().MP==mana,
                    "Original alias and native resource are unchanged");
            var after=raw.copy();h.assertTrue(RangedNativeProbe.preserveGroupDeadlines(f.player)==0
                    &&after.equals(raw),"Idempotent clock replay makes no native writes");
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_shorterfulldurationaliaspreservesflagonlongercanonicaldeadline")
    public static void shorterFullDurationAliasPreservesFlagOnLongerCanonicalDeadline(GameTestHelper h){
        try(var f=owner(h)){
            AbilityCooldowns.set(f.player,HuntersGates.ID,CANONICAL,180);
            CooldownManager.setFullDuration(f.player,nativeKey(ALIAS),60);
            long deadline=f.player.getPersistentData().getLong(expiry(CANONICAL));
            h.assertTrue(RangedNativeProbe.preserveGroupDeadlines(f.player)==1,"Native full-duration mode must transfer");
            h.assertTrue(f.player.getPersistentData().getLong(expiry(CANONICAL))==deadline
                    &&f.player.getPersistentData().getBoolean(full(CANONICAL)),"Longer canonical deadline is unchanged and flag retained");
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_malformednativealiasispreservedbeforeanycanonicalwrite")
    public static void malformedNativeAliasIsPreservedBeforeAnyCanonicalWrite(GameTestHelper h){
        try(var f=owner(h)){
            f.player.getPersistentData().putString(expiry(ALIAS),"quarantine-original");
            var before=f.player.getPersistentData().copy();boolean rejected=false;
            try{RangedNativeProbe.preserveGroupDeadlines(f.player);}catch(IllegalStateException expected){rejected=true;}
            h.assertTrue(rejected&&before.equals(f.player.getPersistentData()),"Mistyped original native clock rejects before writes");
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_overflowingnativedeadlineisnotnarrowedorreset")
    public static void overflowingNativeDeadlineIsNotNarrowedOrReset(GameTestHelper h){
        try(var f=owner(h)){
            long invalid=f.player.level().getGameTime()+(long)Integer.MAX_VALUE+1;
            f.player.getPersistentData().putLong(expiry(ALIAS),invalid);
            var before=f.player.getPersistentData().copy();boolean rejected=false;
            try{RangedNativeProbe.preserveGroupDeadlines(f.player);}catch(IllegalStateException expected){rejected=true;}
            h.assertTrue(rejected&&before.equals(f.player.getPersistentData()),"Native long deadline must not wrap into a free cooldown");
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_creativemigrationneverqueriesorclearsoriginalnativeclocks")
    public static void creativeMigrationNeverQueriesOrClearsOriginalNativeClocks(GameTestHelper h){
        try(var f=owner(h)){
            AbilityCooldowns.set(f.player,HuntersGates.ID,ALIAS,120);
            f.player.getAbilities().instabuild=true;
            try{
                var before=f.player.getPersistentData().copy();
                boolean pending=false;
                try{RangedNativeProbe.preserveGroupDeadlines(f.player);}catch(IllegalStateException expected){pending=true;}
                h.assertTrue(pending&&before.equals(f.player.getPersistentData()),
                        "Creative migration remains pending without querying or clearing original native clocks");
            }finally{f.player.getAbilities().instabuild=false;}
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_mergedaliasadmissionreadsthelongestnativeclockwithoutanywrite")
    public static void mergedAliasAdmissionReadsTheLongestNativeClockWithoutAnyWrite(GameTestHelper h){
        try(var f=owner(h)){
            AbilityCooldowns.set(f.player,HuntersGates.ID,CANONICAL,40);
            AbilityCooldowns.set(f.player,HuntersGates.ID,ALIAS,120);
            AbilityCooldowns.set(f.player,HuntersGates.ID,"bone_barrage",200);
            var before=f.player.getPersistentData().copy();double mana=f.state().MP;
            h.assertTrue(RangedNativeProbe.currentGroupRemaining(f.player,CANONICAL)==120
                            &&RangedNativeProbe.currentGroupRemaining(f.player,"sans_twin_blasters")==120,
                    "A different learned Gaster alias cannot evade the complete native group deadline");
            h.assertTrue(before.equals(f.player.getPersistentData())&&f.state().MP==mana,
                    "Read-only merged admission neither resets a native timer nor spends/creates resources");
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=80,batch="alpha2_ranged_malformedotheraliascannotlooklikeareadymergednativeclock")
    public static void malformedOtherAliasCannotLookLikeAReadyMergedNativeClock(GameTestHelper h){
        try(var f=owner(h)){
            f.player.getPersistentData().putString(expiry(ALIAS),"original-unknown-clock");
            var before=f.player.getPersistentData().copy();boolean denied=false;
            try{RangedNativeProbe.currentGroupRemaining(f.player,CANONICAL);}catch(IllegalStateException expected){denied=true;}
            h.assertTrue(denied&&before.equals(f.player.getPersistentData()),"Unknown native clock type is retained and denied, never treated as zero");
        }
        h.succeed();
    }
}
