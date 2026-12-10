package com.huntersandgates.test;

import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerFamily;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Controlled earlier qualification; actual native payment and source contact. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMonarchBroodAdmissionGameTests {
    @GameTest(template="empty",batch="huntersgates_monarch_brood_reach",timeoutTicks=100)
    public static void paidNpcBroodWaitsForActualControllerReachThenDealsNativeDamage(GameTestHelper helper) {
        var fixture=new ManagedFamilyFixture(helper,PowerFamily.fromId("poison").orElseThrow());
        var blocks=new LinkedHashMap<net.minecraft.core.BlockPos,net.minecraft.world.level.block.state.BlockState>();
        var origin=fixture.hunter.position();boolean[] closed={false},bit={false};
        Consumer<LivingDamageEvent.Post> damage=event->{
            if(event.getEntity()==fixture.target&&event.getSource().getEntity()==fixture.hunter&&event.getNewDamage()>=1
                    &&StackWalker.getInstance().walk(frames->frames.anyMatch(frame->
                    frame.getClassName().equals(PowerRuntime.class.getName())&&frame.getMethodName().equals("tickSummons"))))bit[0]=true;
        };
        Runnable close=()->{
            if(closed[0])return;closed[0]=true;NeoForge.EVENT_BUS.unregister(damage);fixture.close();
            blocks.forEach((at,state)->helper.getLevel().setBlockAndUpdate(at,state));
        };
        helper.testInfo.addListener(new net.minecraft.gametest.framework.GameTestListener(){
            public void testStructureLoaded(net.minecraft.gametest.framework.GameTestInfo info){}
            public void testPassed(net.minecraft.gametest.framework.GameTestInfo info,net.minecraft.gametest.framework.GameTestRunner runner){close.run();}
            public void testFailed(net.minecraft.gametest.framework.GameTestInfo info,net.minecraft.gametest.framework.GameTestRunner runner){close.run();}
            public void testAddedForRerun(net.minecraft.gametest.framework.GameTestInfo old,net.minecraft.gametest.framework.GameTestInfo next,net.minecraft.gametest.framework.GameTestRunner runner){close.run();}
        });
        for(int x=0;x<=5;x++)for(int z=0;z<=17;z++)for(int y=1;y<=5;y++){
            var at=helper.absolutePos(new net.minecraft.core.BlockPos(x,y,z));blocks.put(at,helper.getLevel().getBlockState(at));
            helper.getLevel().setBlockAndUpdate(at,(y==1?net.minecraft.world.level.block.Blocks.STONE:
                    net.minecraft.world.level.block.Blocks.AIR).defaultBlockState());
        }
        var ability=PowerCatalog.get().abilities().get(MonarchTechniques.PLAGUE_BROOD);
        helper.assertTrue(fixture.prepareForAbility(ability),"The same authentic native actor qualifies before reach checks");
        fixture.hunter.setYRot(0);fixture.hunter.setXRot(0);fixture.target.setPos(origin.add(0,0,13));
        fixture.target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(4096);fixture.target.setHealth(4096);
        fixture.target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        int fatigue=fixture.fatigue();
        helper.assertTrue(!PowerEngine.castNpc(fixture.hunter,ability)&&fixture.fatigue()==fatigue
                        &&!fixture.cooldown(ability.id())&&PowerRuntime.liveOwnedSummons(fixture.hunter).isEmpty(),
                "The old sixteen-block planning range cannot pay outside the actual twelve-block controller");
        fixture.target.setPos(origin.add(0,0,10));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDamageEvent.Post.class,damage);
        helper.assertTrue(PowerEngine.castNpc(fixture.hunter,ability)&&fixture.fatigue()>fatigue
                        &&fixture.cooldown(ability.id())&&PowerRuntime.liveOwnedSummons(fixture.hunter).size()==2,
                "Moving the existing controlled target into actual reach permits one real native payment");
        long started=helper.getLevel().getGameTime();
        helper.onEachTick(()->{
            if(closed[0])return;
            fixture.hunter.setPos(origin);fixture.hunter.setDeltaMovement(Vec3.ZERO);
            fixture.target.setPos(origin.add(0,0,10));fixture.target.setDeltaMovement(Vec3.ZERO);
            if(bit[0]){close.run();helper.succeed();}
            else helper.assertTrue(helper.getLevel().getGameTime()-started<80,
                    "The original actually paid organisms must traverse their real reach and cause native damage");
        });
    }

    @GameTest(template="empty",batch="huntersgates_monarch_brood_admission",timeoutTicks=40)
    public static void paidBroodContactsOnAdmissionWithoutAnExtraMovementStep(GameTestHelper helper) {
        try(var fixture=new ManagedFamilyFixture(helper,PowerFamily.fromId("poison").orElseThrow())) {
            var ability=PowerCatalog.get().abilities().get(MonarchTechniques.PLAGUE_BROOD);
            helper.assertTrue(fixture.prepareForAbility(ability),"Earlier qualifications are explicitly supplied for this contact control");
            var origin=fixture.hunter.position();fixture.hunter.setYRot(0);fixture.hunter.setXRot(0);
            fixture.target.setPos(origin.add(0,0,4));fixture.target.setDeltaMovement(Vec3.ZERO);
            fixture.target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(4096);fixture.target.setHealth(4096);
            fixture.target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            var joined=new HashMap<UUID,Vec3>();var order=new ArrayList<String>();
            Consumer<EntityJoinLevelEvent> joins=event->{
                if(event.getEntity() instanceof LivingEntity body&&body.getPersistentData().getBoolean("huntersgates_temporary_summon"))
                    joined.put(body.getUUID(),body.position());
            };
            Consumer<LivingDamageEvent.Post> damage=event->{
                if(event.getEntity()==fixture.target&&event.getSource().getEntity()==fixture.hunter&&event.getNewDamage()>0)
                    order.add("actual_hit");
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,EntityJoinLevelEvent.class,joins);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDamageEvent.Post.class,damage);
            try(var watch=NativeCastCommits.observe(fixture.hunter,40,receipt->{
                if(receipt.abilityId().equals(ability.id())&&receipt.paidAmount()>0&&!receipt.borrowed())order.add("paid");
            }).orElseThrow()) {
                int before=fixture.fatigue();float health=fixture.target.getHealth();
                helper.assertTrue(PowerEngine.castNpc(fixture.hunter,ability),"The real native transaction must commit");
                var bodies=PowerRuntime.liveOwnedSummons(fixture.hunter);
                helper.assertTrue(fixture.fatigue()>before&&order.size()>=2&&order.getFirst().equals("paid")
                                &&order.contains("actual_hit")&&fixture.target.getHealth()<health,
                        "Original positive payment precedes an actual source-attributed admission hit: "+order);
                helper.assertTrue(bodies.size()==2&&bodies.stream().allMatch(body->joined.containsKey(body.getUUID())
                                &&body.position().equals(joined.get(body.getUUID()))),
                        "The exact original paid organisms contact at their native admission poses without an extra movement step");
            } finally {
                NeoForge.EVENT_BUS.unregister(joins);NeoForge.EVENT_BUS.unregister(damage);
            }
        }
        helper.succeed();
    }
}
