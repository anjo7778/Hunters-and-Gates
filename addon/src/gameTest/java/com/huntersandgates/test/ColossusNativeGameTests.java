package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.integration.NativeHunterAccess;
import java.util.ArrayList;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ColossusNativeGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void realNativeLevelGateCostAndCleanup(GameTestHelper h){
        var f=FormationGameTests.prepare(h,PowerMastery.ADVANCED);
        var p=f.player;var a=PowerCatalog.get().abilities().get(ColossusSkillRules.ID);
        try{
            f.state().Level=49;f.state().prevLevel=49;
            PowerProfiles.ensureAwakening(p);
            h.assertTrue(!PowerEvolution.canUse(p,a)&&!NativeHunterAccess.hasLearned(p,a.name()),"Level 49 cannot learn Colossus");
            f.state().Level=50;f.state().prevLevel=50;PowerProfiles.ensureAwakening(p);
            h.assertTrue(PowerEvolution.canUse(p,a)&&NativeHunterAccess.hasLearned(p,a.name()),"Level 50 Advanced hunter learns Colossus");
            net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);
            f.state().Mana=HunterMana.maximum(p);f.state().MP=f.state().Mana;
            int price=ColossusSkillRules.summonCost(HunterMana.maximum(p));
            f.state().MP=price-1;
            HunterAbilityRegistry.cast(p,a.name());
            h.assertTrue(HunterMana.current(p)==price-1&&!AbilityCooldowns.isOnCooldown(p,"huntersgates",a.id()),"Insufficient exact cost pays no mana or cooldown");
            f.state().MP=HunterMana.maximum(p);double before=HunterMana.current(p);
            var receipts=new ArrayList<NativeCastCommits.Receipt>();
            try(var watch=NativeCastCommits.observe(p,80,receipts::add).orElseThrow()){
                HunterAbilityRegistry.cast(p,a.name());
                h.assertTrue(receipts.size()==1&&receipts.getFirst().paidAmount()==price&&HunterMana.current(p)==before-price
                        &&AbilityCooldowns.isOnCooldown(p,"huntersgates",a.id()),"Real native cast debits exactly 18% and commits cooldown");
            }
            h.runAfterDelay(45,()->{try(f){
                var bodies=h.getLevel().getEntitiesOfClass(ColossusBody.class,p.getBoundingBox().inflate(40),
                        e->e.getPersistentData().getString("huntersgates_summoner").equals(p.getUUID().toString()));
                h.assertTrue(bodies.size()==1&&bodies.getFirst().isAlive(),"Actual paid dragon survives assembly");
                h.assertTrue(HunterMana.current(p)<=before-price-ColossusCombatController.cost(HunterMana.maximum(p),1),"Idle upkeep paid");
                PowerCombat.clear(p);h.assertTrue(bodies.getFirst().isRemoved(),"Lease cleanup removes real body");
                h.succeed();
            }});
        }catch(RuntimeException|Error failed){PowerCombat.clear(p);f.close();throw failed;}
    }
}
