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
        var probe=new SoloProbe(helper,"plague",false);
        helper.onEachTick(probe::tick);
    }
    @GameTest(template="empty",batch="monarch_solo_paid_plague_complete",timeoutTicks=18000)
    public static void samePlagueNpcEarnsPartialAndCompleteAcrossDistinctSoloTrials(GameTestHelper helper){
        var probe=new SoloProbe(helper,"plague",true);helper.onEachTick(probe::tick);
    }
    @GameTest(template="empty",batch="monarch_solo_paid_shadow",timeoutTicks=18000)
    public static void sameShadowNpcEarnsBothStagesAlone(GameTestHelper helper){
        var probe=new SoloProbe(helper,"shadow",true);helper.onEachTick(probe::tick);
    }
    @GameTest(template="empty",batch="monarch_solo_paid_destruction",timeoutTicks=18000)
    public static void sameDestructionNpcEarnsBothStagesAlone(GameTestHelper helper){
        var probe=new SoloProbe(helper,"destruction",true);helper.onEachTick(probe::tick);
    }
    @GameTest(template="empty",batch="monarch_solo_paid_judgment",timeoutTicks=18000)
    public static void sameJudgmentNpcEarnsBothStagesAlone(GameTestHelper helper){
        var probe=new SoloProbe(helper,"judgment",true);helper.onEachTick(probe::tick);
    }
    @GameTest(template="empty",batch="monarch_solo_paid_frost",timeoutTicks=18000)
    public static void sameFrostNpcEarnsBothStagesAlone(GameTestHelper helper){
        var probe=new SoloProbe(helper,"frost",true);helper.onEachTick(probe::tick);
    }
    @GameTest(template="empty",batch="monarch_solo_paid_evolution",timeoutTicks=18000)
    public static void sameEvolutionNpcEarnsBothStagesAlone(GameTestHelper helper){
        var probe=new SoloProbe(helper,"evolution",true);helper.onEachTick(probe::tick);
    }
    @GameTest(template="empty",batch="monarch_solo_paid_iron_body",timeoutTicks=18000)
    public static void sameIronBodyNpcEarnsBothStagesAlone(GameTestHelper helper){
        var probe=new SoloProbe(helper,"iron_body",true);helper.onEachTick(probe::tick);
    }
    @GameTest(template="empty",batch="monarch_solo_paid_creation",timeoutTicks=18000)
    public static void sameCreationNpcEarnsBothStagesAlone(GameTestHelper helper){
        var probe=new SoloProbe(helper,"creation",true);helper.onEachTick(probe::tick);
    }
    @GameTest(template="empty",batch="monarch_solo_paid_void",timeoutTicks=18000)
    public static void sameVoidNpcEarnsBothStagesAlone(GameTestHelper helper){
        var probe=new SoloProbe(helper,"void",true);helper.onEachTick(probe::tick);
    }
    private static final class SoloProbe {
        final GameTestHelper helper;final net.minecraft.server.MinecraftServer server;final PowerPolicy original;
        final ManagedFamilyFixture fixture;final java.util.UUID body;final PowerHolder holder;
        final String monarch,family;final java.util.List<com.huntersandgates.test.monarch.MonarchMaterialFixture.Scope> stock=new java.util.ArrayList<>();
        final java.util.List<java.util.UUID> initialGear=new java.util.ArrayList<>();
        final boolean completeJourney;final AuthoritySettings originalAuthority;
        HunterEntity actor;boolean closed;long started,partialFinished=-1,returnedAt=-1;java.util.UUID partialInstance;
        com.huntersandgates.power.NativeCastCommits.Subscription watch;HunterEntity watched;long refreshWatch;
        final java.util.Map<java.util.UUID,com.huntersandgates.power.NativeCastCommits.Receipt> payments=new java.util.LinkedHashMap<>();
        SoloProbe(GameTestHelper helper,String monarch,boolean completeJourney){
            this.helper=helper;this.monarch=monarch;this.family=MonarchRoster.byId(monarch).orElseThrow().npcFamilyId();this.completeJourney=completeJourney;server=helper.getLevel().getServer();original=PowerPolicyServer.policy(server);
            originalAuthority=PowerPolicyServer.authorityLedger(server).settings();
            if(completeJourney){var ledger=PowerPolicyServer.authorityLedger(server);PowerPolicyServer.updateAuthorityLedger(server,PowerPolicyServer.revision(server),ledger,
                    ledger.withSettings(new AuthoritySettings(originalAuthority.npcFragmentOwnership(),originalAuthority.npcTrading(),originalAuthority.npcPartial(),true,
                            originalAuthority.discoveryChancePerMillion(),originalAuthority.npcAccess())));}
            var families=new java.util.LinkedHashMap<>(original.families());var rule=families.get(family);
            families.put(family,new PowerPolicy.FamilyRule(PowerPolicy.Availability.SHARED,rule.rarity(),rule.playerWeight(),rule.npcWeight(),true,false,
                    new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.UNRESTRICTED,PowerMastery.TRANSCENDENT)));
            PowerPolicyServer.update(server,PowerPolicyServer.revision(server),new PowerPolicy(families,original.playerPools(),original.npcPools(),original.npcMastery(),original.playerStart(),
                    new MonarchRules(MonarchRules.Mode.LIVING_WORLD,false,0)));
            String role=switch(monarch){case "iron_body"->"Tanker";default->"Fighter";};
            fixture=new ManagedFamilyFixture(helper,PowerFamily.fromId(family).orElseThrow(),"S",role);actor=fixture.hunter;body=actor.getUUID();holder=MonarchDisclosure.holder(actor);
            try{
                NativeSocietyMonarchFixtures.qualify(helper,actor,monarch);prepareEarlierKit();actor.setNoGravity(false);actor.setHealth(actor.getMaxHealth());
                helper.getLevel().setBlock(actor.blockPosition().below(),Blocks.STONE.defaultBlockState(),3);
                MonarchAuthorityRuntimeFixture.attuned(helper,actor);fixture.target.discard();actor.setTarget(null);fixture.allowNativeDecisions();
                String result=MonarchAuthorityTrials.begin(actor,AuthorityLedger.Stage.PARTIAL);
                var realm=server.getLevel(MonarchSoloTrials.DIMENSION);
                if(realm!=null&&realm.getEntity(body) instanceof HunterEntity moved)actor=moved;
                helper.assertTrue(MonarchAuthorityTrials.observing(actor),"The actual attuned "+monarch+" holder enters alone: "+result);
                started=helper.getTick();observePayments();
                com.mojang.logging.LogUtils.getLogger().info("HG_SOLO_PLAGUE_BEGIN holder={} body={} health={}/{} nativePower={}",holder.key(),body,actor.getHealth(),actor.getMaxHealth(),NativePowerStorage.state(actor));
            }catch(Throwable failure){close();throw failure;}
        }
        /** Explicit earlier training and finite initial supplies, never Authority facts or in-trial refills. */
        void prepareEarlierKit(){
            var portfolio=com.huntersandgates.progression.PowerProgression.get(actor).orElseThrow();
            var progress=portfolio.families().get(family);var certificates=new java.util.HashSet<>(progress.completed());
            if(monarch.equals("frost"))MonarchFrostDevelopment.challenges().forEach(c->certificates.add(c.id()));
            if(monarch.equals("iron_body"))MonarchIronDevelopment.challenges().forEach(c->certificates.add(c.id()));
            MonarchLineages.certificates().stream().filter(c->c.monarch().equals(monarch)).forEach(c->certificates.add(c.challenge().id()));
            if(monarch.equals("judgment"))certificates.add(MonarchResearch.JUDGMENT_AID);
            helper.assertTrue(certificates.equals(progress.completed())||SocietyPowerAccess.updatePortfolio(actor,portfolio.revision(),portfolio.progress(family,
                    new com.huntersandgates.progression.FamilyProgress(progress.earned(),certificates,progress.evidence(),progress.legacyAbilities(),progress.lastOutcomeTick()))),
                    "Earlier learned kit is an explicit fixture prerequisite, not an earned Authority stage");
            // The same disclosed S-rank expedition investment for every identity.
            // Each actual original item has finite encoded charges and native cooldowns;
            // its normal NPC decision owner may spend it, including between distinct trials.
            try{
                var commerce=SocietyServices.state(server).commerce();
                var field=com.huntersandgates.society.commerce.CommerceState.class.getDeclaredField("lots");field.setAccessible(true);
                @SuppressWarnings("unchecked") var lots=(java.util.Map<java.util.UUID,com.huntersandgates.society.commerce.CommerceState.Lot>)field.get(commerce);
                for(String id:java.util.List.of("huntersgates:regeneration_ring","huntersgates:lifeweaver_pendant")){
                    var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(id));
                    var original=new net.minecraft.world.item.ItemStack(item);
                    helper.assertTrue(!original.isEmpty(),"An actual registered finite earlier expedition item exists: "+id);
                    var lot=new com.huntersandgates.society.commerce.CommerceState.Lot(java.util.UUID.randomUUID(),
                            com.huntersandgates.society.commerce.CommerceState.Owner.hunter(holder.id()),
                            (net.minecraft.nbt.CompoundTag)original.save(server.registryAccess()),"HG TEST ONLY - disclosed finite S-rank expedition supplies",0);
                    helper.assertTrue(lots.putIfAbsent(lot.id,lot)==null,"One original finite gear lot is allocated before the first trial");initialGear.add(lot.id);
                }
                com.nexshey.huntersociety.data.HunterSocietySavedData.get(server.overworld()).setDirty();
            }catch(ReflectiveOperationException error){throw new AssertionError("Cannot prepare original finite expedition items",error);}
            if(monarch.equals("creation")){
                var supplier=((NativeSocietyCombatGameTests.Fixture)fixture.nativeFixture).observer().player;
                for(int n=0;n<8;n++)stock.add(com.huntersandgates.test.monarch.MonarchMaterialFixture.prepare(actor,supplier,MonarchTechniques.CREATION_WORKSHOP));
                var armor=new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE);armor.setDamageValue(64);
                actor.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,armor);
            }
        }
        void tick(){
            if(closed)return;
            try{
                for(var level:server.getAllLevels())if(level.getEntity(body) instanceof HunterEntity current){actor=current;break;}
                var ledger=PowerPolicyServer.authorityLedger(server);var progress=ledger.progress(holder,monarch).orElseThrow();
                if(helper.getTick()%100==0)com.mojang.logging.LogUtils.getLogger().info("HG_SOLO_NATIVE_PROGRESS monarch={} elapsed={} health={}/{} target={} status={} liveFacts={}",
                        monarch,helper.getTick()-started,actor.getHealth(),actor.getMaxHealth(),actor.getTarget(),MonarchAuthorityTrials.describe(actor),
                        ledger.attempts().values().stream().filter(a->a.holder().equals(holder)&&a.status()==AuthorityLedger.AttemptStatus.ACTIVE)
                            .map(a->a.facts().values().stream().map(AuthorityLedger.Fact::objective).toList()).toList());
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
                    if(returnedAt<0)returnedAt=helper.getTick();
                    if(progress.stage()==AuthorityLedger.Stage.PARTIAL){
                        helper.assertTrue(MonarchAuthorityTrials.partialQualified(actor)&&!MonarchAuthorityTrials.completeQualified(actor),"The original earned Partial remains qualified after return");
                        assertPayments(ledger.attempts().get(progress.partial()));
                        if(!completeJourney){close();helper.succeed();return;}
                        if(partialFinished<0){partialFinished=helper.getTick();partialInstance=MonarchAuthorityProof.headerFact(ledger.attempts().get(progress.partial())).encounter();
                            com.mojang.logging.LogUtils.getLogger().info("HG_SOLO_PLAGUE_PARTIAL_RETURN holder={} instance={} health={} fatigue={} power={}",holder.key(),partialInstance,actor.getHealth(),profile().combatFatigue,NativePowerStorage.state(actor));}
                    }else helper.assertTrue(completeJourney,"This exact Partial-only case must complete its first native attempt");
                    var profile=profile();long now=server.overworld().getGameTime();var power=NativePowerStorage.state(actor).orElseThrow();
                    if(helper.getTick()-returnedAt>=20&&profile.combatFatigue<=5&&MonarchAuthorityProof.soloGoals(monarch,progress.stage()==AuthorityLedger.Stage.ATTUNED?AuthorityLedger.Stage.PARTIAL:AuthorityLedger.Stage.COMPLETE)
                            .stream().filter(g->!g.incoming()).allMatch(g->power.ready(g.ability(),now))&&actor.getHealth()>=actor.getMaxHealth()*.5f){
                        var requested=progress.stage()==AuthorityLedger.Stage.ATTUNED?AuthorityLedger.Stage.PARTIAL:AuthorityLedger.Stage.COMPLETE;
                        String result=MonarchAuthorityTrials.begin(actor,requested);
                        var realm=server.getLevel(MonarchSoloTrials.DIMENSION);if(realm.getEntity(body) instanceof HunterEntity moved)actor=moved;
                        helper.assertTrue(MonarchAuthorityTrials.observing(actor),"The naturally recovered original character chooses its own fresh trial: "+result);
                        var active=MonarchSoloTrialSavedData.get(server).state().active(holder).orElseThrow();
                        helper.assertTrue(partialInstance==null||!active.instance().equals(partialInstance),"Every retry and Complete use distinct actual native instances");
                        observePayments();
                        returnedAt=-1;
                        com.mojang.logging.LogUtils.getLogger().info("HG_SOLO_PLAGUE_FRESH_ENTER holder={} stage={} instance={} elapsed={} health={} fatigue={} power={}",holder.key(),requested,active.instance(),
                                helper.getTick()-started,actor.getHealth(),profile.combatFatigue,NativePowerStorage.state(actor));
                    }
                    if(helper.getTick()-started>17000)helper.fail("The original NPC did not naturally recover and earn both solo stages within the diagnostic budget");
                    return;
                }
                helper.assertTrue(actor.isAlive()&&!actor.isRemoved()&&MonarchAuthorityTrials.observing(actor),"The original unaided "+monarch+" candidate remains in its continuous native trial: "+MonarchAuthorityTrials.describe(actor));
                if(helper.getTick()-started>(completeJourney?17000:3400))helper.fail("Solo "+monarch+" did not finish within the diagnostic combat budget");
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
            finally{try{
                for(var supplied:stock)supplied.close();
                try{
                    var commerce=SocietyServices.state(server).commerce();var field=com.huntersandgates.society.commerce.CommerceState.class.getDeclaredField("lots");field.setAccessible(true);
                    var lots=(java.util.Map<?,?>)field.get(commerce);for(var id:initialGear)lots.remove(id);com.nexshey.huntersociety.data.HunterSocietySavedData.get(server.overworld()).setDirty();
                }catch(ReflectiveOperationException error){throw new AssertionError("Cannot retire exact disposable expedition items",error);}
                fixture.close();
            }finally{PowerPolicyServer.update(server,PowerPolicyServer.revision(server),original);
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
