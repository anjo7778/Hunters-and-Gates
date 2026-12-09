package com.huntersandgates.test;

import com.huntersandgates.monarch.*;
import com.huntersandgates.policy.*;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.*;
import com.huntersandgates.test.equipment.MonarchAuthorityRuntimeFixture;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.solocraft.entity.HunterEntity;
import net.neoforged.neoforge.gametest.*;

/** Earned identity/mastery are explicit prerequisites; admission and body return use production owners. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyMonarchSoloGameTests {
    @GameTest(template="empty",batch="monarch_solo_npc",timeoutTicks=100)
    public static void npcPersonalTrialTransfersItsCanonicalBodyAndPreventsASecondHomePresence(GameTestHelper helper){
        var server=helper.getLevel().getServer();var policy=PowerPolicyServer.policy(server);
        try(var fixture=new ManagedFamilyFixture(helper,PowerFamily.fromId("adaptation").orElseThrow())){
            NativeSocietyMonarchFixtures.qualify(helper,fixture.hunter,"evolution");
            PowerPolicyServer.update(server,PowerPolicyServer.revision(server),PowerPolicyServer.policy(server).withMonarchs(new MonarchRules(MonarchRules.Mode.LIVING_WORLD,false,0)));
            var actor=fixture.hunter;var holder=MonarchDisclosure.holder(actor);var id=actor.getUUID();
            helper.getLevel().setBlock(actor.blockPosition().below(),Blocks.STONE.defaultBlockState(),3);
            MonarchAuthorityRuntimeFixture.attuned(helper,actor);
            var before=NativePowerStorage.state(actor).orElseThrow();var home=actor.position();
            String message=MonarchAuthorityTrials.begin(actor,AuthorityLedger.Stage.PARTIAL);
            HunterEntity moved=null,returned=null;
            try{
                var realm=server.getLevel(MonarchSoloTrials.DIMENSION);
                if(realm!=null&&realm.getEntity(id) instanceof HunterEntity body)moved=body;
                helper.assertTrue(moved!=null&&MonarchAuthorityTrials.observing(moved),"The real canonical NPC body enters its own trial without a player: "+message);
                helper.assertTrue(NativePowerStorage.state(moved).orElseThrow().equals(before)
                        &&MonarchDisclosure.holder(moved).equals(holder),"Dimension entry preserves the exact earned native character and payment state");
                var profile=(com.nexshey.huntersociety.data.SocietyHunterProfile)fixture.profile;
                helper.assertTrue(NativeSocietyMonarchAccess.soloHeld(profile)&&!profile.isAvailable(),"The saved canonical profile cannot materialize a second home presence");
                MonarchAuthorityTrials.abandon(moved);
                if(helper.getLevel().getEntity(id) instanceof HunterEntity body)returned=body;
                helper.assertTrue(returned!=null&&returned.position().distanceToSqr(home)<.01
                        &&NativePowerStorage.state(returned).orElseThrow().equals(before)&&!NativeSocietyMonarchAccess.soloHeld(profile)
                        &&MonarchSoloTrialSavedData.get(server).state().active(holder).isEmpty(),"The same NPC returns with its real resources and releases only its own reservation");
            }finally{
                if(moved!=null)MonarchAuthorityTrials.abandon(moved);
                if(returned!=null){NativeSocietyMonarchFixtures.release(returned);returned.discard();}
            }
        }finally{PowerPolicyServer.update(server,PowerPolicyServer.revision(server),policy);}
        helper.succeed();
    }
}
