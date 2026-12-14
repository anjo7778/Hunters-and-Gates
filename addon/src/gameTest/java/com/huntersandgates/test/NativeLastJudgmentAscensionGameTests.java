package com.huntersandgates.test;

import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.policy.*;
import com.huntersandgates.power.PowerCombat;
import java.util.UUID;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.util.VesselClaimSavedData;

/** Separate added native acceptance. The fixture supplies only a declared
 * historical first Job. Every later parent, useful mechanic, original death
 * and return in the positive chain must be earned by that same native actor. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeLastJudgmentAscensionGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=180,batch="alpha2_ascension_copied_receipts")
    public static void copiedLaterTrialReceiptsCannotUpgradeHistoricalNativeJobOwner(GameTestHelper h) {
        var f=NativeLastJudgmentFixtures.open(h);
        h.onEachTick(new Runnable(){boolean done;
            @Override public void run(){if(done)return;f.tick();if(!f.ready())return;
                try{rejectCopies(h,f);done=true;f.close();h.succeed();}
                catch(RuntimeException|Error failure){f.close();throw failure;}
            }
        });
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=8_000,batch="alpha2_ascension_partial_order")
    public static void actualReturnedPartialCannotSkipTheOriginalCompleteAchievements(GameTestHelper h) {
        NativeLastJudgmentGameTests.startPaidVictoryThen(h,(helper,f)->new NativeLastJudgmentGameTests.Continuation(){
            boolean done;
            public boolean tick(){if(done)return true;
                helper.assertTrue(RangedLastJudgmentQualification.earnedStage(f.player).orElse(null)==AuthorityLedger.Stage.PARTIAL
                                &&PowerPolicyServer.lastJudgmentInheritance(f.player.server,f.player.getUUID()).isPresent()
                                &&PowerPolicyServer.judgmentCompletion(f.player.server,f.player.getUUID()).isEmpty(),
                        "This negative starts only after the actual original paid Last Judge death, native return and Partial controls");
                rejectEntries(helper,f);helper.assertTrue(RangedLastJudgmentQualification.earnedStage(f.player).orElse(null)==AuthorityLedger.Stage.PARTIAL,
                        "Returned Partial cannot be relabeled Complete, Beyond or Divine by a trial request");
                done=true;return true;
            }
            public void close(){}
        });
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90_000,batch="alpha2_ascension_actual_ordered_campaign")
    public static void actualNativeCompleteBeyondAndDivineRequirePaidOriginalRoomsAndReturns(GameTestHelper h) {
        NativeLastJudgmentGameTests.startPaidVictoryThen(h,NativeLastJudgmentFixtures.Start.ENDGAME_C_LICENSE_COMPONENT,
                (helper,f)->new NativeLastJudgmentGameTests.AfterVictory(){
            final NativeLastJudgmentCompletionProbe complete=new NativeLastJudgmentCompletionProbe(helper,f);
            NativeLastJudgmentVerdictProbe verdict;NativeLastJudgmentAscensionProbe ascension;
            public boolean tick(){
                if(verdict==null){if(!complete.tick())return false;complete.finishObservation();verdict=new NativeLastJudgmentVerdictProbe(helper,f);}
                if(ascension==null){if(!verdict.tick())return false;verdict.close();ascension=new NativeLastJudgmentAscensionProbe(helper,f,verdict);}
                return ascension.tick();
            }
            public boolean checkRejoin(){return ascension.checkRejoin();}
            public void close(){try{if(ascension!=null)ascension.close();}finally{try{if(verdict!=null)verdict.close();}finally{complete.close();}}}
        });
    }
    private static void rejectCopies(GameTestHelper h,NativeLastJudgmentFixtures f){
        var root=f.player.getPersistentData();var original=root.copy();
        h.assertTrue(PowerPolicyServer.lastJudgmentInheritance(f.player.server,f.player.getUUID()).isEmpty()
                        &&PowerPolicyServer.judgmentCompletion(f.player.server,f.player.getUUID()).isEmpty(),
                "The explicit historical first Job supplies no later original campaign parent");
        try{
            var persisted=root.getCompound("PlayerPersisted");
            var completed=new CompoundTag();completed.putInt("schema",1);completed.putUUID("owner",f.player.getUUID());
            for(String key:new String[]{"portfolio","parent","parent_return","receipt"})completed.putUUID(key,UUID.randomUUID());
            persisted.put("huntersgates:judgment_completion",completed);
            var ascended=new CompoundTag();ascended.putInt("schema",1);ascended.putUUID("owner",f.player.getUUID());
            for(String key:new String[]{"beyond","divine"}){var entry=new CompoundTag();entry.putUUID("attempt",UUID.randomUUID());entry.putUUID("receipt",UUID.randomUUID());ascended.put(key,entry);}
            persisted.put("huntersgates:judgment_ascension_returns",ascended);root.put("PlayerPersisted",persisted);
            rejectEntries(h,f);
        }finally{
            if(original.contains("PlayerPersisted"))root.put("PlayerPersisted",original.get("PlayerPersisted").copy());
            else root.remove("PlayerPersisted");
        }
        h.assertTrue(original.equals(root),"Only the declared negative native-player receipt tags are restored byte exactly");
    }
    private static void rejectEntries(GameTestHelper h,NativeLastJudgmentFixtures f){
        var server=f.player.server;var ledger=PowerPolicyServer.authorityLedger(server);var bytes=AuthorityLedgerCodec.write(ledger);
        var claims=VesselClaimSavedData.get(server.overworld()).save(new CompoundTag(),server.registryAccess()).copy();
        var inventory=f.player.getInventory().save(new ListTag());var session=PowerCombat.castSession(f.player);
        double mana=HunterMana.current(f.player);float health=f.player.getHealth();
        for(var kind:JudgmentAscension.Kind.values()){
            String reason=RangedAscensionTrials.enter(f.player,kind);
            h.assertTrue(!RangedAscensionTrials.active(f.player)&&!RangedAscensionTrials.ownsReturn(f.player)
                            &&RangedAscensionQualification.earned(f.player).isEmpty()
                            &&PowerPolicyServer.judgmentAscension(server,f.player.getUUID(),kind).isEmpty(),
                    "No copied receipt or incomplete original parent can reserve or earn "+kind+": "+reason);
        }
        h.assertTrue(PowerPolicyServer.authorityLedger(server)==ledger&&bytes.equals(AuthorityLedgerCodec.write(ledger))
                        &&claims.equals(VesselClaimSavedData.get(server.overworld()).save(new CompoundTag(),server.registryAccess()))
                        &&inventory.equals(f.player.getInventory().save(new ListTag()))&&PowerCombat.isCurrentSession(f.player,session)
                        &&HunterMana.current(f.player)==mana&&f.player.getHealth()==health,
                "Rejected later-trial requests preserve exact original history, native claim, inventory, session, mana and health");
    }
}
