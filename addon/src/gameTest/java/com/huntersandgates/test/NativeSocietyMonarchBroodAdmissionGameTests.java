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
