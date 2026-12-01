package com.huntersandgates.families.portals.gametest;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class PortalMasteryGameTests {
    @GameTest(template="formation_arena",timeoutTicks=22000,batch="spatial_portal_journey")
    public static void sixStagesRequireActualGateStepsCrosscutsChainsCombinationsAndNetworks(GameTestHelper h) { new Journey(h).start(); }
    private static final class Journey {
        final GameTestHelper h; final FamilyTestFixture fixture; final double level; final String rank;
        LivingEntity target; net.minecraft.world.phys.Vec3 origin,departure; int stage=1,index;
        Journey(GameTestHelper h) { this.h=h; fixture=FamilyTestFixture.awakened(h); level=fixture.state().Level; rank=NativeHunterAccess.rank(fixture.player); }
        void start() { guard(()-> {
            for(int x=4;x<=28;x++) for(int z=4;z<=13;z++) {
                h.setBlock(new BlockPos(x,1,z),Blocks.STONE); for(int y=2;y<=5;y++) h.setBlock(new BlockPos(x,y,z),Blocks.AIR);
            }
            var pos=h.absolutePos(new BlockPos(8,2,8)); origin=new net.minecraft.world.phys.Vec3(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            fixture.player.setPos(origin); fixture.player.setNoGravity(true); h.getLevel().addNewPlayer(fixture.player); fixture.state().Intelligence=100;
            PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("portals").orElseThrow());
            h.assertTrue(progress().earned()==PowerMastery.BEGINNER,"Portals begins with no seeded mastery milestones"); next();
        }); }
        FamilyProgress progress() { return PowerProgression.get(fixture.player).orElseThrow().families().get("portals"); }
        MasteryChallenge challenge() { return PowerMasteryCatalog.challenges("portals").stream().filter(c->c.unlocks()==PowerMastery.values()[stage]).findFirst().orElseThrow(); }
        void next() { guard(()-> {
            // Independent fixture placement is neither a native ability nor
            // evidence. Every measured movement below follows its paid cast.
            fixture.player.connection.teleport(origin.x,origin.y,origin.z,-90,0); fixture.player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(24,2,8)); target.setNoGravity(true); ((Mob)target).setNoAi(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500); target.setHealth(500); departure=fixture.player.position();
            if(stage==PowerMastery.MASTER.ordinal()) {
                cast("portals_2"); h.runAfterDelay(27,()->guard(()-> {
                    h.assertTrue(target.getHealth()<500,"A real native Crosscut hit opens the combination");
                    cast("portals_portal_chain",false); h.runAfterDelay(18,this::finish);
                }));
            } else { cast(challenge().abilities().iterator().next()); h.runAfterDelay(stage==PowerMastery.ADVANCED.ordinal()?27:18,this::finish); }
        }); }
        void cast(String id) { cast(id,true); }
        void cast(String id,boolean independentSetup) {
            PowerCombat.clear(fixture.player);
            if(independentSetup) { AbilityCooldowns.clear(fixture.player,"huntersgates",id); fixture.state().MP=HunterMana.maximum(fixture.player); }
            double mana=HunterMana.current(fixture.player); HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(id).name());
            h.assertTrue(HunterMana.current(fixture.player)<mana&&AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id),"Each Portal journey action is an actual paid native cast: "+id);
        }
        void finish() { guard(()-> {
            if(stage==PowerMastery.ADVANCED.ordinal()) h.assertTrue(target.getHealth()<500,"A real native beam hit confirms the Crosscut transition");
            else h.assertTrue(fixture.player.position().distanceToSqr(departure)>=4&&com.huntersandgates.platform.PowerTargets.standable(fixture.player,fixture.player.position()),"A confirmed native teleport reaches an actual supported solid destination");
            target.discard(); PowerCombat.clear(fixture.player); var c=challenge(); index++;
            var evidence=progress().evidence().get(c.id()); h.assertTrue(progress().completed().contains(c.id())||evidence!=null&&evidence.outcomes()>=index,"The exact stable Portal milestone receives the real native outcome: "+c.id()+" #"+index+" "+progress());
            if(index<c.outcomes()) { h.runAfterDelay(index%2==0?650:Math.max(125,c.minimumInterval()+30),this::next); return; }
            h.assertTrue(progress().earned()==PowerMastery.values()[stage],"Individual Portal mastery earns the next stage in order");
            var saved=PowerPortfolioNbt.read(PowerPortfolioNbt.write(PowerProgression.get(fixture.player).orElseThrow())); h.assertTrue(saved.families().get("portals").equals(progress()),"Stable earned Portal milestones round-trip through the native codec");
            h.runAfterDelay(25,()->guard(()-> {
                PowerProfiles.ensureAwakening(fixture.player);
                String owned=switch(PowerMastery.values()[stage]) { case INTERMEDIATE -> "portals_linked_pair"; case ADVANCED,EXPERT -> "portals_portal_chain"; case MASTER -> "portals_gate_network"; default -> "portals_interlinked_thresholds"; };
                h.assertTrue(NativeHunterAccess.hasLearned(fixture.player,PowerAbilities.byId(owned).name()),"Ordinary native profile synchronization retains the genuinely earned technique");
                if(++stage<PowerMastery.values().length) { index=0; h.runAfterDelay(650,this::next); return; }
                h.assertTrue(progress().completed().size()==5&&fixture.state().Level==level&&NativeHunterAccess.rank(fixture.player).equals(rank)&&!NativeHunterAccess.isSystemPlayer(fixture.player),"Individual Portal mastery grants no native level, rank, System or Authority");
                close(); h.succeed();
            }));
        }); }
        void guard(Runnable action) { try { action.run(); } catch(Throwable error) { close(); throw error; } }
        void close() { PowerCombat.clear(fixture.player); if(target!=null) target.discard(); fixture.close(); }
    }
}
