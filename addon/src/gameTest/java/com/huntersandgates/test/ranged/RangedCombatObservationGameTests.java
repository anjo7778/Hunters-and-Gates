package com.huntersandgates.test.ranged;

import com.huntersandgates.families.sans.ranged.*;

import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.test.FamilyTestFixture;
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
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_ranged_actualsmalltargetsubsetpreservesfocusandsavesoriginalworkwithoutgrantingunseenbodies")
    public static void actualSmallTargetSubsetPreservesFocusAndSavesOriginalWorkWithoutGrantingUnseenBodies(GameTestHelper h){
        try(var f=owner(h)){
            var enemies=new java.util.ArrayList<net.minecraft.world.entity.monster.Husk>();
            try{
                for(int i=0;i<8;i++)enemies.add(h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(4+3*(i%4),2,12+3*(i/4))));
                var focus=enemies.getLast();double mana=f.state().MP;int before=RangedNativeProbe.workUse(f.player);
                var limited=RangedCombatObservation.capture(f.player,24,focus.getUUID(),enemies::contains,2).orElseThrow();
                int small=RangedNativeProbe.workUse(f.player)-before;before=RangedNativeProbe.workUse(f.player);
                var full=RangedCombatObservation.capture(f.player,24,focus.getUUID(),enemies::contains).orElseThrow();int large=RangedNativeProbe.workUse(f.player)-before;
                before=RangedNativeProbe.workUse(f.player);
                var focused=RangedNativeProbe.actionObservation(f.player,24,focus.getUUID(),enemies::contains,8).orElseThrow();
                int focusedWork=RangedNativeProbe.workUse(f.player)-before;
                h.assertTrue(focused.targets().size()==1&&focused.targets().getFirst().focused()&&focused.resolve(focus.getUUID()).orElse(null)==focus
                        &&focusedWork>0&&focusedWork<small&&focused.inspectedCandidates()==1,
                        "A focus-only action checks its exact original body without paying for unused crowd targets");
                h.assertTrue(limited.targets().size()==2&&limited.targets().getFirst().focused()&&limited.targets().getFirst().id().equals(focus.getUUID()),"Exact legal original focus survives the bounded subset");
                h.assertTrue(full.targets().size()==8&&small>0&&large>small,"Actual native work charges are lower for two usable targets, without increasing the original budget");
                var unseen=enemies.stream().filter(e->limited.targets().stream().noneMatch(t->t.id().equals(e.getUUID()))).findFirst().orElseThrow();
                h.assertTrue(limited.resolve(unseen.getUUID()).isEmpty()&&limited.resolve(focus.getUUID()).orElse(null)==focus&&f.state().MP==mana,"Subset is not completeness, unseen-body permission or native mana");
                h.assertTrue(RangedCombatObservation.capture(f.player,24,null,enemies::contains,0).isEmpty()&&RangedCombatObservation.capture(f.player,24,null,enemies::contains,33).isEmpty(),"Malformed limits cannot expand the original native target ceiling");
                h.assertTrue(focused.resolve(unseen.getUUID()).isEmpty(),"Focused action cannot grant another actually visible crowd body");
                PowerCombat.clear(f.player);h.assertTrue(!limited.current()&&limited.resolve(focus.getUUID()).isEmpty()&&!focused.current()&&focused.resolve(focus.getUUID()).isEmpty(),"Original native session retirement still revokes every subset");
            }finally{enemies.forEach(net.minecraft.world.entity.Entity::discard);}
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_ranged_renewedsubsetkeepsoriginalpressurebutcannotborrowfocusvisibilityorrights")
    public static void renewedSubsetKeepsOriginalPressureButCannotBorrowFocusVisibilityOrRights(GameTestHelper h){
        try(var f=owner(h)){
            var near=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(5,2,10));
            var prior=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,14));
            var civilian=h.spawnWithNoFreeWill(EntityType.VILLAGER,new BlockPos(12,2,12));
            try{
                double mana=f.state().MP;var remembered=java.util.List.<net.minecraft.world.entity.LivingEntity>of(prior);
                var normal=RangedCombatObservation.capture(f.player,24,null,body->body==near||body==prior,1).orElseThrow();
                h.assertTrue(normal.targets().getFirst().id().equals(near.getUUID()),"Original nearest subset is the positive control");
                var renewed=RangedNativeProbe.continuationObservation(f.player,24,null,body->body==near||body==prior,1,remembered).orElseThrow();
                h.assertTrue(renewed.targets().size()==1&&renewed.resolve(prior.getUUID()).orElse(null)==prior&&renewed.resolve(near.getUUID()).isEmpty(),"Only the freshly validated same preceding body receives renewal priority, without extra target entitlement");
                h.assertTrue(RangedNativeProbe.continuationObservation(f.player,24,near.getUUID(),body->true,1,remembered).orElseThrow().resolve(near.getUUID()).orElse(null)==near,"Explicit native focus still overrides renewal hints");
                h.assertTrue(RangedNativeProbe.continuationObservation(f.player,24,null,body->body==near,1,remembered).orElseThrow().resolve(near.getUUID()).orElse(null)==near,"Current encounter rejection cannot be bypassed by a remembered body");
                prior.setInvisible(true);
                h.assertTrue(RangedNativeProbe.continuationObservation(f.player,24,null,body->body==near||body==prior,1,remembered).orElseThrow().resolve(prior.getUUID()).isEmpty(),"Remembered invisible body cannot receive a new observation");prior.setInvisible(false);
                h.setBlock(new BlockPos(8,3,11),net.minecraft.world.level.block.Blocks.STONE);
                h.assertTrue(RangedNativeProbe.continuationObservation(f.player,24,null,body->body==near||body==prior,1,remembered).orElseThrow().resolve(prior.getUUID()).isEmpty(),"A new native wall blocks the preceding target before payment");
                h.setBlock(new BlockPos(8,3,11),net.minecraft.world.level.block.Blocks.AIR);
                h.assertTrue(RangedNativeProbe.continuationObservation(f.player,24,null,body->true,1,java.util.List.of(civilian)).orElseThrow().resolve(civilian.getUUID()).isEmpty(),"A hint cannot turn a protected civilian into a hostile");
                h.assertTrue(f.state().MP==mana,"Renewal observation grants no native resources, payment or damage");
            }finally{near.discard();prior.discard();civilian.discard();}
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_ranged_renewalhintsuseobjectidentityandcannotexpandoriginalbounds")
    public static void renewalHintsUseObjectIdentityAndCannotExpandOriginalBounds(GameTestHelper h){
        try(var f=owner(h)){
            var near=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(5,2,10));
            var original=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,14));
            var otherBody=EntityType.HUSK.create(h.getLevel());h.assertTrue(otherBody!=null,"Separate real native body required");
            try{
                otherBody.setUUID(original.getUUID());otherBody.setPos(original.position());
                var observed=RangedNativeProbe.continuationObservation(f.player,24,null,body->body==near||body==original,1,java.util.List.of(otherBody)).orElseThrow();
                h.assertTrue(observed.resolve(near.getUUID()).orElse(null)==near&&observed.resolve(original.getUUID()).isEmpty(),"A separate object with the same UUID cannot transfer renewal priority to the live original body");
                h.assertTrue(RangedNativeProbe.continuationObservation(f.player,24,null,body->true,0,java.util.List.of(original)).isEmpty()
                        &&RangedNativeProbe.continuationObservation(f.player,24,null,body->true,33,java.util.List.of(original)).isEmpty()
                        &&RangedNativeProbe.continuationObservation(f.player,24,null,body->true,1,java.util.Collections.nCopies(33,original)).isEmpty(),"Neither target nor hint lists can exceed the original32target ceiling");
                var outOfRange=RangedNativeProbe.continuationObservation(f.player,6,null,body->body==near||body==original,1,java.util.List.of(original)).orElseThrow();
                h.assertTrue(outOfRange.resolve(original.getUUID()).isEmpty()&&outOfRange.resolve(near.getUUID()).orElse(null)==near,"A remembered body cannot borrow extra native range");
            }finally{near.discard();original.discard();otherBody.discard();}
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_ranged_focusedactioncannotborrowvisibilityrangeorencounteradmission")
    public static void focusedActionCannotBorrowVisibilityRangeOrEncounterAdmission(GameTestHelper h){
        try(var f=owner(h)){
            var focus=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,12));
            var other=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(12,2,12));
            try{
                double mana=f.state().MP;
                h.assertTrue(RangedNativeProbe.actionObservation(f.player,24,focus.getUUID(),body->body==focus,8).orElseThrow().resolve(focus.getUUID()).orElse(null)==focus,
                        "Positive focus-only component resolves the exact original visible hostile");
                h.assertTrue(RangedNativeProbe.actionObservation(f.player,24,focus.getUUID(),body->body==other,8).isEmpty(),"A rejected encounter boundary cannot become another legal body's observation");
                h.assertTrue(RangedNativeProbe.actionObservation(f.player,2,focus.getUUID(),body->true,8).isEmpty(),"Original focus range remains bounded");
                focus.setInvisible(true);
                h.assertTrue(RangedNativeProbe.actionObservation(f.player,24,focus.getUUID(),body->true,8).isEmpty(),"Invisible focus cannot reveal itself or silently fall back to the other hostile");
                focus.setInvisible(false);
                h.setBlock(new BlockPos(8,3,10),net.minecraft.world.level.block.Blocks.STONE);
                h.assertTrue(RangedNativeProbe.actionObservation(f.player,24,focus.getUUID(),body->true,8).isEmpty(),"Actual native stone still blocks focus line of sight");
                h.assertTrue(RangedNativeProbe.actionObservation(f.player,24,other.getUUID(),body->true,0).isEmpty()
                        &&RangedNativeProbe.actionObservation(f.player,24,other.getUUID(),body->true,33).isEmpty()&&f.state().MP==mana,
                        "Malformed limits cannot expand focused admission or create native mana");
            }finally{focus.discard();other.discard();}
        }
        h.succeed();
    }
    private static FamilyTestFixture owner(GameTestHelper h){
        var f=FamilyTestFixture.unawakened(h);
        h.assertTrue(HunterClassRegistry.assign(f.player,HunterClassRegistry.FIGHTER),"Actual native awakening fixture");
        f.qualifyNativeJobIdentity(h,"judgment");
        var pos=h.absolutePos(new BlockPos(8,2,7));f.player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        f.player.setNoGravity(true);h.getLevel().addNewPlayer(f.player);return f;
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_ranged_observedhostilesexcluderealnativesecretaryciviliansandunprovokedneutrals")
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
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_ranged_nativeuuidreplacementcannotbecomethetargetofanoldersnapshot")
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
