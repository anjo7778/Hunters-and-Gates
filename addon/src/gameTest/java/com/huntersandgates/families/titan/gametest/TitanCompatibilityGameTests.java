package com.huntersandgates.families.titan.gametest;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.power.*;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Real native casts against body clearance, held combat and transient persistence.
 * The ceiling case is required FORMS-004 acceptance, not a current pass claim.
 */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class TitanCompatibilityGameTests {
    private static final ResourceLocation FOREIGN=ResourceLocation.parse("forms_fixture:foreign_scale");
    private static final List<Trial> LIVE=new ArrayList<>();
    static {
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class,event->{
            for(var trial:List.copyOf(LIVE)) {
                var player=trial.fixture.player;
                if(trial.closed||trial.tickFailure!=null||player.server!=event.getServer())continue;
                long tick=player.server.getTickCount();if(trial.lastConnectionTick==tick)continue;trial.lastConnectionTick=tick;
                // Mock login has no ServerConnectionListener registration. Drive
                // its ordinary connection/body tick once per REAL server tick;
                // never double-tick a transport the native listener already owns.
                if(!player.server.getConnection().getConnections().contains(player.connection.getConnection()))
                    try{player.connection.tick();}catch(RuntimeException|Error error){trial.tickFailure=error;}
            }
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class,event->{
            for(var trial:List.copyOf(LIVE))if(trial.fixture.player.server==event.getServer())trial.close();
        });
    }

    private static final class Trial implements AutoCloseable {
        final GameTestHelper helper;final FamilyTestFixture fixture;
        boolean closed;
        long lastConnectionTick=-1;Throwable tickFailure;
        Trial(GameTestHelper helper,boolean ceiling) {
            if(LIVE.size()>=4)throw new IllegalStateException("Too many native Titan fixtures");
            this.helper=helper;fixture=FamilyTestFixture.opposing(helper);fixture.observeNativePresences();
            fixture.player.setNoGravity(true);
            var at=helper.absolutePos(new BlockPos(8,2,8));fixture.player.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
            for(int x=6;x<=10;x++)for(int z=6;z<=10;z++) {
                helper.setBlock(new BlockPos(x,1,z),Blocks.STONE);
                if(ceiling)helper.setBlock(new BlockPos(x,4,z),Blocks.STONE);
            }
            PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("titan").orElseThrow());
            helper.testInfo.addListener(new GameTestListener() {
                public void testStructureLoaded(GameTestInfo test) {}
                public void testPassed(GameTestInfo test,GameTestRunner runner) { close(); }
                public void testFailed(GameTestInfo test,GameTestRunner runner) { close(); }
                public void testAddedForRerun(GameTestInfo oldTest,GameTestInfo newTest,GameTestRunner runner) { close(); }
            });
            LIVE.add(this);
        }
        GameTestSequence start(Runnable action) {
            return helper.startSequence().thenIdle(65).thenExecute(()->guard(()->{
                fixture.state().Intelligence=100;fixture.state().MP=HunterMana.maximum(fixture.player);action.run();
            }));
        }
        void guard(Runnable action) {
            if(closed)return;
            try{if(tickFailure!=null)throw new IllegalStateException("Native mock connection/body tick failed",tickFailure);action.run();}
            catch(RuntimeException|Error error){close();throw error;}
        }
        void cast() { HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("titan_1").name()); }
        @Override public void close() {
            if(closed)return;closed=true;LIVE.remove(this);
            try{PowerCombat.clear(fixture.player);}finally{fixture.close();}
        }
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=120,batch="forms_titan_body")
    public static void loadedLowCeilingRejectsTitanExpansionBeforeNativePayment(GameTestHelper helper) {
        var trial=new Trial(helper,true);trial.start(()->{
            var player=trial.fixture.player;double scale=player.getScale(),mana=HunterMana.current(player);
            helper.assertTrue(player.level().noCollision(player,player.getBoundingBox()),"The ordinary native body fits below the loaded ceiling");
            trial.cast();
            helper.assertTrue(player.getScale()==scale&&HunterMana.current(player)==mana
                &&!AbilityCooldowns.isOnCooldown(player,"huntersgates","titan_1")&&PowerRuntime.activeCount(player)==0,
                "A full Titan body that intersects solid ceiling must be denied without scale, effect, native debit or cooldown; scale="+player.getScale()
                +" prior="+scale+" mana_debit="+(mana-HunterMana.current(player))+" cooldown="+AbilityCooldowns.isOnCooldown(player,"huntersgates","titan_1"));
            trial.close();helper.succeed();
        });
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=120,batch="forms_titan_body")
    public static void paidTitanChangesActualBodyKeepsNativeWeaponAndRestoresForeignScale(GameTestHelper helper) {
        var trial=new Trial(helper,false);var body=new double[3];var sword=new ItemStack(Items.IRON_SWORD);
        trial.start(()->{
            var player=trial.fixture.player;
            player.getAttribute(Attributes.SCALE).addPermanentModifier(new AttributeModifier(FOREIGN,.1,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,sword);
        }).thenIdle(2).thenExecute(()->trial.guard(()->{
            var player=trial.fixture.player;
            body[0]=player.getScale();body[1]=player.getBoundingBox().getXsize();body[2]=player.getBoundingBox().getYsize();
            double mana=HunterMana.current(player);int cost=HunterMana.cost(player,PowerAbilities.byId("titan_1").cost());
            trial.cast();
            helper.assertTrue(mana-HunterMana.current(player)==cost&&cost>0
                &&AbilityCooldowns.isOnCooldown(player,"huntersgates","titan_1")
                &&player.getScale()>body[0],"One actual native payment changes the scale attribute");
        })).thenIdle(2).thenExecute(()->trial.guard(()->{
            var player=trial.fixture.player;
            helper.assertTrue(player.getBoundingBox().getXsize()>body[1]&&player.getBoundingBox().getYsize()>body[2],
                "Real native ticks update the transformed collision body; scale="+player.getScale()+" body="+player.getBoundingBox()
                +" prior_width="+body[1]+" prior_height="+body[2]+" native_tick_count="+player.tickCount
                +" expected_dimensions="+player.getDimensions(player.getPose()));
            var target=helper.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,10));target.setNoGravity(true);
            try {
                float health=target.getHealth();player.attack(target);
                helper.assertTrue(target.getHealth()<health&&ItemStack.isSameItemSameComponents(player.getMainHandItem(),sword),
                    "Ordinary held-weapon melee still settles real damage with the pinned Epic Fight stack loaded");
            } finally { target.discard(); }
            PowerCombat.clear(player);
        })).thenIdle(2).thenExecute(()->trial.guard(()->{
            var player=trial.fixture.player;
            helper.assertTrue(player.getScale()==body[0]&&player.getAttribute(Attributes.SCALE).getModifier(FOREIGN)!=null
                &&Math.abs(player.getBoundingBox().getXsize()-body[1])<.0001&&Math.abs(player.getBoundingBox().getYsize()-body[2])<.0001,
                "Source cleanup restores the precise prior native body and preserves a foreign permanent modifier");
            trial.close();helper.succeed();
        }));
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=120,batch="forms_titan_body")
    public static void activeTitanSaveRetainsIdentityWithoutPersistingTemporaryScale(GameTestHelper helper) {
        var trial=new Trial(helper,false);trial.start(()->{
            var player=trial.fixture.player;
            player.getAttribute(Attributes.SCALE).addPermanentModifier(new AttributeModifier(FOREIGN,.1,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            double scale=player.getScale();trial.cast();
            helper.assertTrue(player.getScale()>scale&&PowerRuntime.activeCount(player)>0,"Save fixture contains an actual native active transformation");
            try(var restored=FamilyTestFixture.unawakened(helper)) {
                restored.player.load(player.saveWithoutId(new CompoundTag()));
                helper.assertTrue(PowerProfiles.family(restored.player).orElseThrow().id().equals("titan")
                    &&restored.player.getScale()==scale&&PowerRuntime.activeCount(restored.player)==0
                    &&restored.player.getAttribute(Attributes.SCALE).getModifier(FOREIGN)!=null
                    &&NativeHunterAccess.hasLearned(restored.player,PowerAbilities.byId("titan_1").name()),
                    "Actual native NBT reload preserves Titan ownership/skills and foreign scale while temporary form state remains unsaved");
            }
            trial.close();helper.succeed();
        });
    }
}
