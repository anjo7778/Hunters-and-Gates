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
        var probe=new PlagueProbe(helper,false);
        helper.onEachTick(probe::tick);
    }
    @GameTest(template="empty",batch="monarch_solo_paid_plague_complete",timeoutTicks=18000)
    public static void samePlagueNpcEarnsPartialAndCompleteAcrossDistinctSoloTrials(GameTestHelper helper){
        var probe=new PlagueProbe(helper,true);helper.onEachTick(probe::tick);
    }
    private static final class PlagueProbe {
        final GameTestHelper helper;final net.minecraft.server.MinecraftServer server;final PowerPolicy original;
        final ManagedFamilyFixture fixture;final java.util.UUID body;final PowerHolder holder;
        final boolean completeJourney;final AuthoritySettings originalAuthority;
        HunterEntity actor;boolean closed;long started,partialFinished=-1;java.util.UUID partialInstance;
        com.huntersandgates.power.NativeCastCommits.Subscription watch;HunterEntity watched;long refreshWatch;
        final java.util.Map<java.util.UUID,com.huntersandgates.power.NativeCastCommits.Receipt> payments=new java.util.LinkedHashMap<>();
        PlagueProbe(GameTestHelper helper,boolean completeJourney){
            this.helper=helper;this.completeJourney=completeJourney;server=helper.getLevel().getServer();original=PowerPolicyServer.policy(server);
            originalAuthority=PowerPolicyServer.authorityLedger(server).settings();
            if(completeJourney){var ledger=PowerPolicyServer.authorityLedger(server);PowerPolicyServer.updateAuthorityLedger(server,PowerPolicyServer.revision(server),ledger,
                    ledger.withSettings(new AuthoritySettings(originalAuthority.npcFragmentOwnership(),originalAuthority.npcTrading(),originalAuthority.npcPartial(),true,
                            originalAuthority.discoveryChancePerMillion(),originalAuthority.npcAccess())));}
            var families=new java.util.LinkedHashMap<>(original.families());var rule=families.get("poison");
            families.put("poison",new PowerPolicy.FamilyRule(PowerPolicy.Availability.SHARED,rule.rarity(),rule.playerWeight(),rule.npcWeight(),true,false,
                    new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.UNRESTRICTED,PowerMastery.TRANSCENDENT)));
            PowerPolicyServer.update(server,PowerPolicyServer.revision(server),new PowerPolicy(families,original.playerPools(),original.npcPools(),original.npcMastery(),original.playerStart(),
                    new MonarchRules(MonarchRules.Mode.LIVING_WORLD,false,0)));
            fixture=new ManagedFamilyFixture(helper,PowerFamily.fromId("poison").orElseThrow(),"S");actor=fixture.hunter;body=actor.getUUID();holder=MonarchDisclosure.holder(actor);
            try{
                NativeSocietyMonarchFixtures.qualify(helper,actor,"plague");actor.setNoGravity(false);actor.setHealth(actor.getMaxHealth());
                helper.getLevel().setBlock(actor.blockPosition().below(),Blocks.STONE.defaultBlockState(),3);
                MonarchAuthorityRuntimeFixture.attuned(helper,actor);fixture.target.discard();actor.setTarget(null);fixture.allowNativeDecisions();
                String result=MonarchAuthorityTrials.begin(actor,AuthorityLedger.Stage.PARTIAL);
                var realm=server.getLevel(MonarchSoloTrials.DIMENSION);
                if(realm!=null&&realm.getEntity(body) instanceof HunterEntity moved)actor=moved;
                helper.assertTrue(MonarchAuthorityTrials.observing(actor),"The actual attuned Plague holder enters alone: "+result);
                started=helper.getTick();observePayments();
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
                observePayments();
                helper.assertTrue(ledger.attempts().values().stream().filter(a->a.holder().equals(holder)&&a.stage()!=AuthorityLedger.Stage.ATTUNED).count()<=12,
                        "The diagnostic campaign has a finite twelve-attempt budget; repeated admission failures must be fixed");
                if(progress.stage()==AuthorityLedger.Stage.COMPLETE){
                    helper.assertTrue(completeJourney&&MonarchAuthorityTrials.completeQualified(actor)&&!actor.level().dimension().equals(MonarchSoloTrials.DIMENSION),
                            "The same original NPC earns Complete and actually returns");
                    var partial=ledger.attempts().get(progress.partial());var complete=ledger.attempts().get(progress.complete());
                    helper.assertTrue(!MonarchAuthorityProof.headerFact(partial).encounter().equals(MonarchAuthorityProof.headerFact(complete).encounter())
                            &&partial.fragment().equals(complete.fragment())&&ledger.transactions().values().stream().filter(t->t.kind()==AuthorityLedger.TxKind.CONSUME&&t.fragment().equals(progress.fragment())).count()==1,
                            "Two genuine solo instances consume only the one original attunement fragment");
                    assertPayments(partial);assertPayments(complete);close();helper.succeed();return;
                }
                if(!MonarchAuthorityTrials.observing(actor)){
                    helper.assertTrue(actor.isAlive()&&!actor.isRemoved(),"Only the original living character can retry a failed personal trial");
                    if(actor.level().dimension().equals(MonarchSoloTrials.DIMENSION))return; // wait for the actual server-owned return
                    if(progress.stage()==AuthorityLedger.Stage.PARTIAL){
                        helper.assertTrue(MonarchAuthorityTrials.partialQualified(actor)&&!MonarchAuthorityTrials.completeQualified(actor),"The original earned Partial remains qualified after return");
                        assertPayments(ledger.attempts().get(progress.partial()));
                        if(!completeJourney){close();helper.succeed();return;}
                        if(partialFinished<0){partialFinished=helper.getTick();partialInstance=MonarchAuthorityProof.headerFact(ledger.attempts().get(progress.partial())).encounter();
                            com.mojang.logging.LogUtils.getLogger().info("HG_SOLO_PLAGUE_PARTIAL_RETURN holder={} instance={} health={} fatigue={} power={}",holder.key(),partialInstance,actor.getHealth(),profile().combatFatigue,NativePowerStorage.state(actor));}
                    }else helper.assertTrue(completeJourney,"This exact Partial-only case must complete its first native attempt");
                    var profile=profile();long now=server.overworld().getGameTime();var power=NativePowerStorage.state(actor).orElseThrow();
                    if(profile.combatFatigue<=5&&power.ready(MonarchTechniques.PLAGUE_DOMAIN,now)&&power.ready(MonarchTechniques.PLAGUE_BROOD,now)
                            &&power.ready(MonarchTechniques.PLAGUE_MANIFESTATION,now)&&actor.getHealth()>=actor.getMaxHealth()*.9f){
                        var requested=progress.stage()==AuthorityLedger.Stage.ATTUNED?AuthorityLedger.Stage.PARTIAL:AuthorityLedger.Stage.COMPLETE;
                        String result=MonarchAuthorityTrials.begin(actor,requested);
                        var realm=server.getLevel(MonarchSoloTrials.DIMENSION);if(realm.getEntity(body) instanceof HunterEntity moved)actor=moved;
                        helper.assertTrue(MonarchAuthorityTrials.observing(actor),"The naturally recovered original character chooses its own fresh trial: "+result);
                        var active=MonarchSoloTrialSavedData.get(server).state().active(holder).orElseThrow();
                        helper.assertTrue(partialInstance==null||!active.instance().equals(partialInstance),"Every retry and Complete use distinct actual native instances");
                        observePayments();
                        com.mojang.logging.LogUtils.getLogger().info("HG_SOLO_PLAGUE_FRESH_ENTER holder={} stage={} instance={} elapsed={} health={} fatigue={} power={}",holder.key(),requested,active.instance(),
                                helper.getTick()-started,actor.getHealth(),profile.combatFatigue,NativePowerStorage.state(actor));
                    }
                    if(helper.getTick()-started>17000)helper.fail("The original NPC did not naturally recover and earn both solo stages within the diagnostic budget");
                    return;
                }
                helper.assertTrue(actor.isAlive()&&!actor.isRemoved()&&MonarchAuthorityTrials.observing(actor),"The original unaided Plague candidate remains in its continuous native trial: "+MonarchAuthorityTrials.describe(actor));
                if(helper.getTick()-started>(completeJourney?17000:3400))helper.fail("Solo Plague did not finish within the diagnostic combat budget");
            }catch(Throwable failure){close();throw failure;}
        }
        com.nexshey.huntersociety.data.SocietyHunterProfile profile(){
            var data=com.nexshey.huntersociety.data.HunterSocietySavedData.get(server.overworld());
            var profile=data.getHunterProfile(holder.id());
            helper.assertTrue(profile!=null&&com.nexshey.huntersociety.presence.HunterPresenceManager.profileFor(data,actor)==profile,
                    "Rest and reentry read the actual current canonical saved character");return profile;
        }
        void observePayments(){
            long now=server.overworld().getGameTime();
            if(watch!=null&&watched==actor&&now<refreshWatch)return;
            if(watch!=null)watch.close();watched=actor;
            watch=com.huntersandgates.power.NativeCastCommits.observe(actor,200,receipt->{
                helper.assertTrue(payments.size()<128,"Native payment observations remain bounded");
                if(!receipt.holder().equals(holder)||!receipt.actorId().equals(body)||receipt.borrowed()||receipt.paidAmount()<=0
                        ||receipt.paymentKind()!=com.huntersandgates.power.NativeCastCommits.PaymentKind.MANAGED_FATIGUE)return;
                payments.putIfAbsent(receipt.eventId(),receipt);
                com.mojang.logging.LogUtils.getLogger().info("HG_SOLO_NATIVE_PAYMENT holder={} body={} event={} ability={} paid={} tick={} world={} session={} fingerprint={}",
                        holder.key(),body,receipt.eventId(),receipt.abilityId(),receipt.paidAmount(),receipt.tick(),receipt.world().location(),receipt.castSession(),receipt.catalogueFingerprint());
            }).orElseThrow();refreshWatch=now+100;
        }
        void assertPayments(AuthorityLedger.Attempt attempt){
            for(var fact:attempt.facts().values())if(fact.nativeCast()!=null){
                var receipt=payments.get(fact.nativeCast());
                helper.assertTrue(receipt!=null&&receipt.holder().equals(holder)&&receipt.actorId().equals(body)&&receipt.paidAmount()>0
                        &&receipt.world().equals(MonarchSoloTrials.DIMENSION),"Each actual proof cast has an independently observed completed native payment");
            }
        }
        void close(){
            if(closed)return;closed=true;if(watch!=null)watch.close();
            try{MonarchAuthorityTrials.abandon(actor);for(var level:server.getAllLevels())if(level.getEntity(body) instanceof HunterEntity returned){NativeSocietyMonarchFixtures.release(returned);returned.discard();}}
            finally{try{fixture.close();}finally{PowerPolicyServer.update(server,PowerPolicyServer.revision(server),original);
                var ledger=PowerPolicyServer.authorityLedger(server);PowerPolicyServer.updateAuthorityLedger(server,PowerPolicyServer.revision(server),ledger,ledger.withSettings(originalAuthority));}}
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
