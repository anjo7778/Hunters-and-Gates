package com.huntersandgates.test;

import com.huntersandgates.families.sans.SansTechniqueRules;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.integration.NativeHunterAccess;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;
import java.util.ArrayList;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansTechniqueNativeGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void soulRestorationNeedsNativePaymentAndHealsActualHealth(GameTestHelper h){
        try(var f=FormationGameTests.prepare(h,PowerMastery.INTERMEDIATE)){
            var p=f.player;var a=PowerCatalog.get().abilities().get("sans_soul_restoration");
            f.state().Level=37;f.state().prevLevel=37;PowerProfiles.ensureAwakening(p);
            h.assertTrue(!PowerEvolution.canUse(p,a)&&!NativeHunterAccess.hasLearned(p,a.name()),"Restoration has a real level gate");
            f.state().Level=38;f.state().prevLevel=38;PowerProfiles.ensureAwakening(p);
            h.assertTrue(PowerEvolution.canUse(p,a)&&NativeHunterAccess.hasLearned(p,a.name()),"Qualified hunter can learn Restoration");
            p.setHealth(p.getMaxHealth()*.5f);float before=p.getHealth(),expected=SansTechniqueRules.restoration(before,p.getMaxHealth());
            f.state().MP=0;
            HunterAbilityRegistry.cast(p,a.name());
            h.assertTrue(p.getHealth()==before&&!AbilityCooldowns.isOnCooldown(p,"huntersgates",a.id()),"No mana means no heal");
            f.state().MP=HunterMana.maximum(p);
            h.assertTrue(!PowerEngine.execute(p,a)&&p.getHealth()==before,"Unfunded direct invocation must not heal");
            var receipts=new ArrayList<NativeCastCommits.Receipt>();double mana=HunterMana.current(p);
            try(var watch=NativeCastCommits.observe(p,80,receipts::add).orElseThrow()){
                HunterAbilityRegistry.cast(p,a.name());
                h.assertTrue(receipts.size()==1&&receipts.getFirst().paidAmount()>0
                        &&HunterMana.current(p)==mana-receipts.getFirst().paidAmount(),"Confirmed native payment precedes healing");
                h.assertTrue(Math.abs(p.getHealth()-before-expected)<.01f,"Actual heal is fifteen percent of maximum health");
                float healed=p.getHealth();HunterAbilityRegistry.cast(p,a.name());
                h.assertTrue(p.getHealth()==healed&&receipts.size()==1,"No duplicate healing on cooldown");
            }
            PowerCombat.clear(p);
        }
        h.succeed();
    }
}
