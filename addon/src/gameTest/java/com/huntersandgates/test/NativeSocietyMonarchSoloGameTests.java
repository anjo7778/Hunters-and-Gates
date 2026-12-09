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
    @GameTest(template="empty",batch="monarch_solo_paid_plague",timeoutTicks=3600)
    public static void plagueNpcEarnsPartialInItsOwnNativeTrialWithoutPartyAssistance(GameTestHelper helper){
        var probe=new PlagueProbe(helper);
        helper.onEachTick(probe::tick);
    }
    private static final class PlagueProbe {
        final GameTestHelper helper;final net.minecraft.server.MinecraftServer server;final PowerPolicy original;
        final ManagedFamilyFixture fixture;final java.util.UUID body;final PowerHolder holder;
        HunterEntity actor;boolean closed;long started;
        PlagueProbe(GameTestHelper helper){
            this.helper=helper;server=helper.getLevel().getServer();original=PowerPolicyServer.policy(server);
            var families=new java.util.LinkedHashMap<>(original.families());var rule=families.get("poison");
            families.put("poison",new PowerPolicy.FamilyRule(PowerPolicy.Availability.SHARED,rule.rarity(),rule.playerWeight(),rule.npcWeight(),true,false,
                    new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.UNRESTRICTED,PowerMastery.TRANSCENDENT)));
            PowerPolicyServer.update(server,PowerPolicyServer.revision(server),new PowerPolicy(families,original.playerPools(),original.npcPools(),original.npcMastery(),original.playerStart(),
                    new MonarchRules(MonarchRules.Mode.LIVING_WORLD,false,0)));
            fixture=new ManagedFamilyFixture(helper,PowerFamily.fromId("poison").orElseThrow());actor=fixture.hunter;body=actor.getUUID();holder=MonarchDisclosure.holder(actor);
            try{
                NativeSocietyMonarchFixtures.qualify(helper,actor,"plague");actor.setNoGravity(false);actor.setHealth(actor.getMaxHealth());
                helper.getLevel().setBlock(actor.blockPosition().below(),Blocks.STONE.defaultBlockState(),3);
                MonarchAuthorityRuntimeFixture.attuned(helper,actor);fixture.allowNativeDecisions();
                String result=MonarchAuthorityTrials.begin(actor,AuthorityLedger.Stage.PARTIAL);
                var realm=server.getLevel(MonarchSoloTrials.DIMENSION);
                if(realm!=null&&realm.getEntity(body) instanceof HunterEntity moved)actor=moved;
                helper.assertTrue(MonarchAuthorityTrials.observing(actor),"The actual attuned Plague holder enters alone: "+result);
                started=helper.getTick();
                com.mojang.logging.LogUtils.getLogger().info("HG_SOLO_PLAGUE_BEGIN holder={} body={} health={}/{} nativePower={}",holder.key(),body,actor.getHealth(),actor.getMaxHealth(),NativePowerStorage.state(actor));
            }catch(Throwable failure){close();throw failure;}
        }
        void tick(){
            if(closed)return;
            try{
                for(var level:server.getAllLevels())if(level.getEntity(body) instanceof HunterEntity current){actor=current;break;}
                var ledger=PowerPolicyServer.authorityLedger(server);var progress=ledger.progress(holder,"plague").orElseThrow();
                if(helper.getTick()%100==0||helper.getTick()-started<100&&helper.getTick()%10==0)com.mojang.logging.LogUtils.getLogger().info("HG_SOLO_PLAGUE_TICK elapsed={} health={}/{} target={} status={} proof={}",
                        helper.getTick()-started,actor.getHealth(),actor.getMaxHealth(),actor.getTarget(),MonarchAuthorityTrials.describe(actor),
                        ledger.attempts().values().stream().filter(a->a.holder().equals(holder)&&a.stage()!=AuthorityLedger.Stage.ATTUNED).toList());
                if(progress.stage()==AuthorityLedger.Stage.PARTIAL){
                    helper.assertTrue(MonarchAuthorityTrials.partialQualified(actor)&&!MonarchAuthorityTrials.completeQualified(actor)
                            &&!actor.level().dimension().equals(MonarchSoloTrials.DIMENSION),"Actual paid native proof and original boss death award Partial and return the one candidate");
                    close();helper.succeed();return;
                }
                helper.assertTrue(actor.isAlive()&&!actor.isRemoved()&&MonarchAuthorityTrials.observing(actor),"The original unaided Plague candidate remains in its continuous native trial: "+MonarchAuthorityTrials.describe(actor));
                if(helper.getTick()-started>3400)throw new AssertionError("Solo Plague did not finish within the diagnostic combat budget");
            }catch(Throwable failure){close();throw failure;}
        }
        void close(){
            if(closed)return;closed=true;
            try{MonarchAuthorityTrials.abandon(actor);for(var level:server.getAllLevels())if(level.getEntity(body) instanceof HunterEntity returned){NativeSocietyMonarchFixtures.release(returned);returned.discard();}}
            finally{try{fixture.close();}finally{PowerPolicyServer.update(server,PowerPolicyServer.revision(server),original);}}
        }
    }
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
