package com.huntersandgates.test;

import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import java.util.ArrayList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.huntersandgates.test.NativeSupernaturalCombatGameTests.*;

/** Society-only payment proof is excluded with its original optional native provider. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietySupernaturalCombatGameTests {
    private NativeSocietySupernaturalCombatGameTests() {}

    @GameTest(template="empty",batch="huntersgates_supernatural_native_payment",timeoutTicks=60)
    public static void originalManagedDecisionProvesFatigueAndCannotReuseAPaymentAfterSessionCleanup(GameTestHelper h){
        try(var scope=new PolicyScope(h,true);var f=NativeSocietyCombatGameTests.fixture(h,PowerFamily.fromId("fire").orElseThrow())){
            var receipts=new ArrayList<NativeCastCommits.Receipt>();
            int fatigue=f.hunter().getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE);
            try(var watch=NativeCastCommits.observe(f.hunter(),40,receipts::add).orElseThrow()){
                f.hunter().getPersistentData().putLong(HunterCombatAIManager.TAG_LAST_DECISION,h.getLevel().getGameTime()-20);
                HunterCombatAIManager.tickEntity(f.hunter());
                h.assertTrue(receipts.size()==1&&receipts.getFirst().paymentKind()==NativeCastCommits.PaymentKind.MANAGED_FATIGUE
                        &&receipts.getFirst().paidAmount()>0&&f.hunter().getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE)==fatigue+receipts.getFirst().paidAmount(),"The original managed AI commits actual fatigue exactly once, without a player mana account");
                var bodies=constructs(f.hunter());
                PowerEngine.StepLease lease;
                if(!bodies.isEmpty())lease=constructLease(bodies.getFirst());
                else lease=PowerRuntime.domainsNear(f.observer().player).stream().filter(d->d.actor()==f.hunter()).findFirst().orElseThrow().lease();
                h.assertTrue(NativeCastCommits.paidLease(f.hunter(),lease),"The real native source retains its own exact committed fatigue proof");
                var unproven=PowerEngine.lease(f.hunter(),receipts.getFirst().abilityId(),receipts.getFirst().ability().steps().getFirst());
                h.assertTrue(!NativeCastCommits.paidLease(f.hunter(),unproven),"An outside lease cannot borrow an earlier native cast identity");
                PowerCombat.clear(f.hunter());h.assertTrue(!NativeCastCommits.paidLease(f.hunter(),lease),"Session cleanup retires the exact old proof permission");
            }
        }h.succeed();
    }

}
