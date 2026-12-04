package com.huntersandgates.test;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;
import java.util.*;


/** Equivalent V2 personal certificate: real native payments/hits, three targets and three naturally separated encounter clocks.
 * Prior Transcendent mastery is disclosed setup; no current certificate or useful outcome is seeded. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ColossusMasteryNativeGameTests {
    @GameTest(template="formation_arena",batch="sans_v2_personal_certificate",setupTicks=4,timeoutTicks=2000)
    public static void sansV2PersonalCertificateRequiresRealPaidHostileCombatAndSurvivesCleanup(GameTestHelper h){
        var f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);var targets=new ArrayList<net.minecraft.world.entity.Mob>();
        final int[] paid={0};final boolean[] closed={false};
        Runnable cleanup=()->{if(!closed[0]){closed[0]=true;targets.forEach(net.minecraft.world.entity.Entity::discard);PowerCombat.clear(f.player);f.close();}};
        try{
            f.state().Level=f.state().prevLevel=100;PowerProfiles.ensureAwakening(f.player);net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);f.state().MP=HunterMana.maximum(f.player);
            double opening=HunterMana.current(f.player);var a=PowerCatalog.get().abilities().get("sans_bone_lance");
            java.util.function.Consumer<Boolean> encounter=farm->{
                targets.forEach(net.minecraft.world.entity.Entity::discard);var target=(net.minecraft.world.entity.Mob)FormationGameTests.enemy(h);
                target.getPersistentData().putBoolean("huntersgates_mastery_farm",farm);target.setTarget(f.player);targets.add(target);
            };
            Runnable cast=()->{
                var target=targets.getLast();f.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,target.getEyePosition());f.player.setYHeadRot(f.player.getYRot());
                double before=HunterMana.current(f.player);var receipts=new ArrayList<NativeCastCommits.Receipt>();
                try(var watch=NativeCastCommits.observe(f.player,100,receipts::add).orElseThrow()){HunterAbilityRegistry.cast(f.player,a.name());}
                h.assertTrue(receipts.size()==1&&receipts.getFirst().paidAmount()>0&&HunterMana.current(f.player)<before,"Every attempted combat outcome has its own actual positive native debit");paid[0]++;
            };
            encounter.accept(true);cast.run();
            for(int at:new int[]{140,900,1660})h.runAfterDelay(at,()->{try{encounter.accept(false);cast.run();}catch(RuntimeException|Error e){cleanup.run();throw e;}});
            // A second target in the same encounter is required: the shared anti-farming owner correctly rejects repeat hits on one target/encounter pair.
            for(int at:new int[]{260,1020,1780})h.runAfterDelay(at,()->{try{encounter.accept(false);cast.run();}catch(RuntimeException|Error e){cleanup.run();throw e;}});
            h.runAfterDelay(100,()->{try{
                var progress=PowerProgression.get(f.player).orElseThrow().families().get("sans");
                h.assertTrue(!progress.completed().contains("sans_cert_blaster_personal")&&!progress.evidence().containsKey("sans_cert_blaster_personal"),"Actual paid damage against a farm-tagged hostile grants no personal certificate progress");
            }catch(RuntimeException|Error e){cleanup.run();throw e;}});
            h.runAfterDelay(1500,()->{try{h.assertTrue(!PowerProgression.get(f.player).orElseThrow().families().get("sans").completed().contains("sans_cert_blaster_personal"),"Two real encounters cannot substitute for the independent three-encounter requirement");}catch(RuntimeException|Error e){cleanup.run();throw e;}});
            h.runAfterDelay(1740,()->{try{
                var evidence=PowerProgression.get(f.player).orElseThrow().families().get("sans").evidence().get("sans_cert_blaster_personal");
                h.assertTrue(evidence!=null&&evidence.outcomes()==5&&evidence.targets().size()==5&&evidence.encounters().size()==3,"Measured partial native evidence contains five distinct target/encounter outcomes across three actual encounters before the final paid hit: "+evidence);
            }catch(RuntimeException|Error e){cleanup.run();throw e;}});
            h.runAfterDelay(1850,()->{try{
                var progress=PowerProgression.get(f.player).orElseThrow().families().get("sans");
                h.assertTrue(progress.completed().contains("sans_cert_blaster_personal")&&!progress.evidence().containsKey("sans_cert_blaster_personal"),"The sixth actual paid useful hit completes the native six-outcome/three-target/three-encounter certificate and retires its partial journal");
                h.assertTrue(paid[0]==7&&HunterMana.current(f.player)>0&&HunterMana.current(f.player)<opening&&ColossusSessions.earnedLimit(f.player)==0,"One starting native balance funds all casts without admitting or requiring a creature");
                PowerCombat.clear(f.player);var snapshot=f.player.saveWithoutId(new net.minecraft.nbt.CompoundTag());f.player.load(snapshot);
                h.assertTrue(PowerProgression.get(f.player).orElseThrow().families().get("sans").completed().contains("sans_cert_blaster_personal"),"Actual native cleanup and save/load preserve the independently earned personal certificate");
                h.succeed();
            }finally{cleanup.run();}});
        }catch(RuntimeException|Error e){cleanup.run();throw e;}
    }
}
