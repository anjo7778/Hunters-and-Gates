package com.huntersandgates.test.ranged;

import com.huntersandgates.families.sans.ranged.*;

import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.test.TestHunters;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.init.SololevelingModEntities;

/** Real targeting components with controlled native ownership. Staged only:
 * no executed GameTest or ranged combat/trial acceptance is claimed. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedCombatObservationGameTests {
    private static TestHunters owner(GameTestHelper h){
        var f=TestHunters.unawakened(h);
        h.assertTrue(HunterClassRegistry.assign(f.player,HunterClassRegistry.FIGHTER),"Actual native awakening fixture");
        PowerProfiles.assignForTest(f.player,PowerFamily.SANS);
        var pos=h.absolutePos(new BlockPos(8,2,7));f.player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        f.player.setNoGravity(true);h.getLevel().addNewPlayer(f.player);return f;
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void observedHostilesExcludeRealNativeSecretaryCiviliansAndUnprovokedNeutrals(GameTestHelper h){
        try(var f=owner(h)){
            var enemy=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,12));
            var secretary=h.spawnWithNoFreeWill(SololevelingModEntities.SECRETARY.get(),new BlockPos(4,2,11));
            var cow=h.spawnWithNoFreeWill(EntityType.COW,new BlockPos(11,2,11));
            var neutral=h.spawnWithNoFreeWill(EntityType.ENDERMAN,new BlockPos(11,2,13));
            var villager=h.spawnWithNoFreeWill(EntityType.VILLAGER,new BlockPos(3,2,11));
            try{
                h.assertTrue(!RangedNativeProbe.allowed(f.player,secretary,true),"Focus cannot turn a real native Secretary into an automatic enemy");
                h.assertTrue(!RangedNativeProbe.allowed(f.player,cow,false)&&!RangedNativeProbe.allowed(f.player,neutral,false)
                        &&!RangedNativeProbe.allowed(f.player,villager,true),"Neutral animals, unprovoked neutral monsters and civilians remain protected");
                double mp=f.state().MP;
                var observation=RangedCombatObservation.capture(f.player,24,secretary.getUUID(),target->true).orElseThrow();
                h.assertTrue(observation.targets().size()==1&&observation.targets().getFirst().id().equals(enemy.getUUID()),
                        "Only the visible native hostile appears in the bounded observation");
                h.assertTrue(observation.resolve(enemy.getUUID()).orElse(null)==enemy&&f.state().MP==mp,
                        "Observation resolves the original body and performs no mana debit or refill");
                PowerCombat.clear(f.player);
                h.assertTrue(!observation.current()&&observation.resolve(enemy.getUUID()).isEmpty(),"Native session replacement invalidates the old snapshot");
            }finally{enemy.discard();secretary.discard();cow.discard();neutral.discard();villager.discard();}
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void nativeUuidReplacementCannotBecomeTheTargetOfAnOlderSnapshot(GameTestHelper h){
        var f=owner(h);
        try{
            var original=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,12));
            var observation=RangedCombatObservation.capture(f.player,24,original.getUUID(),target->true).orElseThrow();
            var id=original.getUUID();var position=original.position();
            h.assertTrue(observation.resolve(id).orElse(null)==original,"Original native body was observed");original.discard();
            h.runAfterDelay(1,()->{
                try(f){
                    var replacement=EntityType.HUSK.create(h.getLevel());
                    h.assertTrue(replacement!=null,"Actual replacement native body");
                    replacement.setUUID(id);replacement.setPos(position);replacement.setNoAi(true);
                    try{
                        h.assertTrue(h.getLevel().addFreshEntity(replacement)&&h.getLevel().getEntity(id)==replacement,
                                "The native entity owner actually resolves the replacement UUID");
                        h.assertTrue(observation.current()&&observation.resolve(id).isEmpty(),
                                "An otherwise current snapshot cannot retarget a replacement body with the same UUID");
                    }finally{replacement.discard();}
                }
                h.succeed();
            });
        }catch(RuntimeException|Error failure){f.close();throw failure;}
    }
}
