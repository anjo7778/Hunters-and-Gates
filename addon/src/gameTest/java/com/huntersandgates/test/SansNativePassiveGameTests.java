package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerProfiles;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Original native registry, food regeneration, damage/death and resource clocks in a transformed Minecraft server. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansNativePassiveGameTests {
    private static TestHunters prepare(GameTestHelper h) {
        var f=FormationGameTests.prepare(h,PowerMastery.MASTER);
        f.state().Level=100;f.state().prevLevel=100;PowerProfiles.ensureAwakening(f.player);
        f.state().Mana=HunterMana.maximum(f.player);f.state().MP=f.state().Mana;
        net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
        f.player.getFoodData().setFoodLevel(10);f.player.getFoodData().setSaturation(0);
        return f;
    }
    private static SansStanceController cast(GameTestHelper h,TestHunters f,String id,double percent) {
        double before=HunterMana.current(f.player);int price=(int)Math.ceil(HunterMana.maximum(f.player)*percent/100);
        HunterAbilityRegistry.cast(f.player,PowerCatalog.get().abilities().get(id).name());
        h.assertTrue(HunterMana.current(f.player)==before-price,"Exactly one native stance payment");
        return f.player.serverLevel().getEntitiesOfClass(SansStanceController.class,f.player.getBoundingBox().inflate(5),s->s.ownedBy(f.player)&&!s.isRemoved()).stream()
                .filter(s->s.sourceAbility().equals(id)).findFirst().orElseThrow();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_sansnativepassivegametests_37b24f6c9cf0")
    public static void sansNativeStancesPayUpkeepAndReplaceWithoutResourceReset(GameTestHelper h) {
        try(var f=prepare(h)) {
            try {
                var overdrive=cast(h,f,"sans_soul_overdrive",2);double balance=HunterMana.current(f.player);
                overdrive.tick();h.assertTrue(SansCombatStates.overdrive(f.player),"Paid first tick admits Overdrive");
                for(int tick=2;tick<=20;tick++)overdrive.tick();
                h.assertTrue(HunterMana.current(f.player)==balance,"First second was prepaid, with no double debit");
                overdrive.tick();int upkeep=(int)Math.ceil(HunterMana.maximum(f.player)*.02);
                h.assertTrue(HunterMana.current(f.player)==balance-upkeep,"Exactly one mandatory native second paid");
                var trance=cast(h,f,"sans_battle_trance",10);balance=HunterMana.current(f.player);trance.tick();
                h.assertTrue(overdrive.isRemoved()&&!SansCombatStates.overdrive(f.player)&&SansCombatStates.battleTrance(f.player),"One exclusive paid stance replaces the old source");
                h.assertTrue(AbilityCooldowns.remainingTicks(f.player,"huntersgates","sans_soul_overdrive")>=200,"Exit starts original Overdrive cooldown");
                h.assertTrue(HunterMana.current(f.player)==balance,"Replacement does not refill or spend again");
                h.assertTrue(SansCombatStates.requestExit(f.player)&&trance.isRemoved(),"Safe manual exit removes the paid state");
                h.assertTrue(AbilityCooldowns.isOnCooldown(f.player,"huntersgates","sans_battle_trance"),"Exit preserves Battle Trance native cooldown");
            } finally {PowerCombat.clear(f.player);}
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_sansnativepassivegametests_272da78581ea")
    public static void sansNativeHealthRegenChangesOnlyOriginalFoodTick(GameTestHelper h) {
        try(var f=prepare(h)) {
            var player=f.player;player.setHealth(Math.min(10,player.getMaxHealth()/2));float before=player.getHealth();
            var food=new net.minecraft.world.food.FoodData();food.setFoodLevel(20);food.setSaturation(6);
            for(int i=0;i<10;i++)food.tick(player);
            h.assertTrue(SansQualification.stage(player)==JudgmentTrialRules.Stage.SOUL_WARDEN,
                    "The actual earned native Soul Warden, without a later certificate, owns this regeneration fixture");
            h.assertTrue(Math.abs(player.getHealth()-before-1.2f)<.001,"Original saturation regen receives exactly its10% learned modifier plus the actual Soul Warden's10% stage modifier once");
            before=player.getHealth();player.heal(1);
            h.assertTrue(Math.abs(player.getHealth()-before-1)<.001,"An ordinary heal is not amplified as natural regeneration");
            PowerCombat.clear(player);
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_sansnativepassivegametests_65442cac562f")
    public static void sansLastBreathRequiresPermissionPaysNativeManaAndSharesOneClock(GameTestHelper h) {
        try(var f=prepare(h)) {
            var p=f.player;var enemy=FormationGameTests.enemy(h);
            try {
                h.assertTrue(!SansReactionPreferences.enabled(p,"survival"),"A newly learned automatic rescue is not silently armed");
                h.assertTrue(SansReactionPreferences.set(p,"survival",true),"Owner explicitly arms earned survival");
                double mana=HunterMana.current(p);int price=(int)Math.ceil(HunterMana.maximum(p)*.10);
                p.invulnerableTime=0;p.setHealth(2);p.hurt(p.damageSources().mobAttack(enemy),100000);
                h.assertTrue(p.isAlive()&&Math.abs(p.getHealth()-p.getMaxHealth()*.15)<.01,"The actual otherwise-lethal native hit rescues to15% health");
                h.assertTrue(HunterMana.current(p)==mana-price&&AbilityCooldowns.remainingTicks(p,"huntersgates","sans_last_breath")==4800,"One real10% payment and240-second native clock");
                p.invulnerableTime=0;p.setHealth(2);mana=HunterMana.current(p);p.hurt(p.damageSources().mobAttack(enemy),100000);
                h.assertTrue(!p.isAlive()&&HunterMana.current(p)==mana,"The same rescue cannot chain through its cooldown");
            } finally {enemy.discard();PowerCombat.clear(p);}
        }h.succeed();
    }
}
