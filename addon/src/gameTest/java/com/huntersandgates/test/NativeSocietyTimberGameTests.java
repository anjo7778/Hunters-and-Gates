package com.huntersandgates.test;

import com.huntersandgates.country.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.*;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent.NeighborNotifyEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;
import static com.huntersandgates.society.commerce.CommerceState.*;

/** Real elapsed movement/harvest on an explicit disposable timber permission.
 * Native test host identity is installed/restored for the genuine owner API;
 * ordinary visitors remain unable to grant any terrain rights. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyTimberGameTests {
    private NativeSocietyTimberGameTests(){}

    @GameTest(template="empty",batch="huntersgates_native_timber",timeoutTicks=1000)
    @SuppressWarnings("unchecked")
    public static void originalCollectorWalksChopsAndListsFiniteOriginalOak(GameTestHelper helper)throws Exception{
        collectorWalksChopsAndListsFiniteOriginalOak(helper,false);
    }

    @GameTest(template="empty",batch="huntersgates_native_timber_post_control_isolation",timeoutTicks=1000)
    public static void postHarvestCallbackSetupKeepsBusyNavigationDenialAndIsolatesNativeControls(GameTestHelper helper)throws Exception{
        collectorWalksChopsAndListsFiniteOriginalOak(helper,true);
    }

    @SuppressWarnings("unchecked")
    private static void collectorWalksChopsAndListsFiniteOriginalOak(GameTestHelper helper,boolean exerciseBusyPostControl)throws Exception{
        var cleanup=new ArrayList<Runnable>();boolean[] closed={false},armed={false};
        Runnable close=()->{if(closed[0])return;closed[0]=true;for(int i=cleanup.size()-1;i>=0;i--)cleanup.get(i).run();};
        try{
            var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true);cleanup.add(fixture::close);
            var level=fixture.level;var server=level.getServer();var data=fixture.data;
            var services=SocietyServices.state(server);services.life().settings(false,true);var state=services.commerce();
            var field=CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var cached=(Map<MinecraftServer,CountrySavedData>)field.get(null);var previous=cached.get(server);
            var countries=new CountryState(level.getSeed(),CountryConfig.defaults());cached.put(server,new CountrySavedData(countries));
            cleanup.add(()->{if(previous==null)cached.remove(server);else cached.put(server,previous);});
            var home=countries.country(0).cities().getFirst();
            BlockPos origin=new BlockPos(home.x()+48,100,home.z()+48),root=origin.east(6);
            var chunks=new ArrayList<ChunkPos>();var forced=new ArrayList<ChunkPos>();
            for(int cx=(origin.getX()-3)>>4;cx<=(origin.getX()+10)>>4;cx++)for(int cz=(origin.getZ()-4)>>4;cz<=(origin.getZ()+4)>>4;cz++){
                var chunk=new ChunkPos(cx,cz);chunks.add(chunk);
                if(!level.getForcedChunks().contains(chunk.toLong())){level.setChunkForced(cx,cz,true);forced.add(chunk);}
            }
            cleanup.add(()->{for(var chunk:forced)level.setChunkForced(chunk.x,chunk.z,false);});
            var originalBlocks=new LinkedHashMap<BlockPos,BlockState>();
            cleanup.add(()->originalBlocks.forEach((p,b)->level.setBlock(p,b,3)));
            for(int x=-3;x<=10;x++)for(int z=-4;z<=4;z++)for(int y=-1;y<=5;y++){
                var p=origin.offset(x,y,z);level.getChunkAt(p);
                helper.assertTrue(level.getBlockEntity(p)==null,"Disposable timber lane preserves all pre-existing block entities");
                originalBlocks.put(p,level.getBlockState(p));level.setBlock(p,(y<0?Blocks.DIRT:Blocks.AIR).defaultBlockState(),3);
            }
            for(int y=0;y<3;y++)level.setBlock(root.above(y),Blocks.OAK_LOG.defaultBlockState(),3);
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.setBlock(root.offset(x,3,z),Blocks.OAK_LEAVES.defaultBlockState(),3);
            var observer=TestHunters.unawakened(helper);cleanup.add(observer::close);
            observer.player.setPos(Vec3.atBottomCenterOf(origin.south(3)));observer.player.setNoGravity(true);
            level.addNewPlayer(observer.player);fixture.registerPlayer(observer.player);
            observer.state().golds=100_000;
            helper.assertTrue(com.huntersandgates.citylife.CityLifeService.purchase(observer.player,fixture.home.id(),0).ok(),
                    "The protected property control uses a real purchased native player deed");
            var oldHost=server.getSingleplayerProfile();cleanup.add(()->server.setSingleplayerProfile(oldHost));
            boolean oldGrief=level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
            level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true,server);
            cleanup.add(()->level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(oldGrief,server));
            var lotsField=CommerceState.class.getDeclaredField("lots");lotsField.setAccessible(true);
            var lots=(Map<UUID,Lot>)lotsField.get(state);
            HunterEntity[] actor={null};SocietyHunterProfile[] worker={null};TimberState.Job[] permission={null};
            UUID[] axeId={null};Payment[] axePayment={null};TimberMoneyBoundary[] moneyBoundary={null};
            int[] ticks={0},elapsed={0},replayTicks={0};Vec3[] last={null};boolean[] reloaded={false};
            int[] previousOutputs={0};
            boolean[] interrupted={false},interruptionObserved={false};
            boolean[] wasWorking={false};String[] firstStop={"none"};
            String[] economyBaseline={"unrecorded"};long[] previousEconomyCycle={-1},previousEconomyGold={-1};
            cleanup.add(()->{if(actor[0]!=null)TimberService.stop(actor[0]);if(worker[0]!=null){HunterPresenceManager.clearProfile(server,worker[0]);data.allHunterProfiles().remove(worker[0]);}TimberService.stopped(server);});
            helper.onEachTick(()->{
                if(closed[0])return;
                try{
                    requireLiveCommerce(helper,fixture,state);
                    if(++ticks[0]>=950)helper.fail("Native timber did not complete; elapsed="+elapsed[0]+" original="+(actor[0]==null?"uncreated":actor[0].position())
                            +" nativeTicks="+(actor[0]==null?-1:actor[0].tickCount)+" active="+TimberService.ownsActivity(actor[0])
                            +" remaining="+(permission[0]==null?"uncommissioned":permission[0].remaining().size())+" stopped="+firstStop[0]
                            +" now="+(actor[0]==null?"none":diagnostic(actor[0],worker[0])));
                    if(actor[0]==null){
                        for(var chunk:chunks)if(!level.areEntitiesLoaded(chunk.toLong())
                                ||!level.isPositionEntityTicking(new BlockPos(chunk.getMiddleBlockX(),origin.getY(),chunk.getMiddleBlockZ())))return;
                        long cycle=Math.max(0,data.getSimulationCycle());
                        var p=new SocietyHunterProfile(UUID.randomUUID(),null,"HG original timber collector","E","Fighter");
                        p.level=1;p.potential=50;p.awakeningPower=100;p.powerCeiling=500;p.marketGold=1000;p.markIndependent();
                        HunterProgressionRules.recalculatePower(p);data.putHunterProfile(p);worker[0]=p;
                        countries.enroll(p.hunterId,false,"HG timber fixture",home.x(),home.z(),true,null,cycle);
                        services.life().enroll(p.hunterId,LifeState.Career.MATERIAL_COLLECTOR,LifeState.Specialty.GENERAL,"Original timber",false,25,false,cycle,0,0);
                        services.life().observe(p.hunterId,cycle,0,0,true,false,0,LifeState.Routine.WORKING);
                        helper.assertTrue(HunterPresenceManager.anchorProfileAt(server,p,origin,UUID.randomUUID()),
                                "The native presence owner admits the collector's actual supported anchor");
                        var actual=p.presenceEntityId==null?null:level.getEntity(p.presenceEntityId);
                        helper.assertTrue(actual instanceof HunterEntity,"The genuine native presence factory supplies the actual collector");
                        var body=(HunterEntity)actual;actor[0]=body;body.setOnGround(true);
                        helper.assertTrue(p.presenceAnchored&&!p.presenceAmbient&&!body.isNoAi(),"Original native AI and anchored lifetime remain enabled");
                        countries.enroll(observer.player.getUUID(),true,"HG actual axe seller",home.x(),home.z(),true,null,cycle);
                        var axe=new ItemStack(Items.IRON_AXE);observer.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,axe.copy());
                        long sellerGold=com.nexshey.huntersociety.market.PlayerGuildFunds.balance(observer.player);
                        var offeredAxe=CommerceService.openFixedPrice(observer.player,data,state,1,3);
                        helper.assertTrue(offeredAxe.ok()&&observer.player.getMainHandItem().isEmpty(),
                                "One real player-held iron axe enters ordinary finite fixed-price escrow");axeId[0]=offeredAxe.id();
                        helper.assertTrue(!CommerceService.buyFixedPriceHunter(server,data,state,p.hunterId,offeredAxe.id(),1).ok()
                                &&p.marketGold==1000&&state.lot(offeredAxe.id()).owner.equals(Owner.player(observer.player.getUUID())),
                                "The existing combat-equipment purchase API still refuses work axes without transferring money or custody");
                        helper.assertTrue(!CountryServer.canEdit(observer.player)&&!TimberService.commission(observer.player,body,root).ok()
                                &&state.timber().size()==0&&p.marketGold==1000&&state.lot(offeredAxe.id()).owner.equals(Owner.player(observer.player.getUUID())),
                                "An ordinary visitor cannot grant timber permission, purchase an axe or transfer original stock");
                        server.setSingleplayerProfile(observer.player.getGameProfile());
                        helper.assertTrue(CountryServer.canEdit(observer.player),"Actual native test host is the singleplayer world owner");
                        p.marketGold=0;
                        helper.assertTrue(!TimberService.commission(observer.player,body,root).ok()&&p.marketGold==0&&state.timber().size()==0
                                &&state.lot(offeredAxe.id()).owner.equals(Owner.player(observer.player.getUUID())),
                                "An unfunded collector cannot acquire the original axe or gain a harvest permission");p.marketGold=1000;
                        state.lot(offeredAxe.id()).stockCountry=1;
                        helper.assertTrue(!TimberService.commission(observer.player,body,root).ok()&&p.marketGold==1000&&state.timber().size()==0,
                                "Foreign axe stock is not silently relocated to this physical worksite");state.lot(offeredAxe.id()).stockCountry=0;
                        var filled=new ArrayList<UUID>();
                        try{
                            while(lots.size()<MAX_LOTS){var fill=new Lot(UUID.randomUUID(),Owner.player(observer.player.getUUID()),
                                    (CompoundTag)new ItemStack(Items.DIRT).save(server.registryAccess()),"Tool capacity fixture",cycle);filled.add(fill.id);lots.put(fill.id,fill);}
                            helper.assertTrue(!TimberService.commission(observer.player,body,root).ok()&&p.marketGold==1000&&state.timber().size()==0,
                                    "A full warehouse prevents an unplanned tool purchase without charging the collector");
                        }finally{for(UUID id:filled)lots.remove(id);}
                        helper.assertTrue(p.marketGold==1000&&state.payments().isEmpty(),
                                "The actual funded axe purchase begins with the original buyer wallet and no payable");
                        var grant=TimberService.commission(observer.player,body,root);
                        helper.assertTrue(grant.ok(),"Native owner commissioning validates real collector, original axe, tree and country: "+grant.message());
                        var boughtAxe=state.lot(axeId[0]);
                        helper.assertTrue(boughtAxe.owner.equals(Owner.hunter(p.hunterId))&&boughtAxe.equipped&&p.marketGold==999
                                &&ItemStack.matches(axe,body.getMainHandItem())&&body.getPersistentData().getUUID("huntersgates:commerce_owned_view").equals(boughtAxe.id)
                                &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(observer.player)==sellerGold,
                                "The actual collector buys, selects and draws the original axe with exactly one native wallet debit");
                        var axePayments=state.payments();
                        helper.assertTrue(axePayments.size()==1&&axePayments.getFirst().owner.equals(Owner.player(observer.player.getUUID()))
                                &&axePayments.getFirst().amount==1&&p.marketGold+sellerGold+axePayments.getFirst().amount==1000+sellerGold,
                                "The sole original axe seller receipt holds exactly the one gold debited from the collector");
                        axePayment[0]=axePayments.getFirst();
                        var beforeWrongOwner=state.toTag();
                        try(var stranger=TestHunters.unawakened(helper)){
                            long strangerGold=com.nexshey.huntersociety.market.PlayerGuildFunds.balance(stranger.player);
                            helper.assertTrue(!CommerceService.claimProceeds(stranger.player,data,state).ok()
                                    &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(stranger.player)==strangerGold
                                    &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(observer.player)==sellerGold
                                    &&p.marketGold==999&&state.toTag().equals(beforeWrongOwner),
                                    "Another real native player cannot collect or change the original axe seller's funded receipt");
                        }
                        requireLiveCommerce(helper,fixture,state);requireOriginalPayment(helper,state,axePayment[0]);
                        helper.assertTrue(CommerceService.claimProceeds(observer.player,data,state).ok()
                                &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(observer.player)==sellerGold+1
                                &&p.marketGold==999&&state.payments().isEmpty(),
                                "The authorized axe seller receives exactly its one funded gold without another collector debit");
                        requireLiveCommerce(helper,fixture,state);
                        var paidAxe=state.toTag();
                        helper.assertTrue(!CommerceService.claimProceeds(observer.player,data,state).ok()
                                &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(observer.player)==sellerGold+1
                                &&p.marketGold==999&&state.toTag().equals(paidAxe),
                                "Immediate axe-payment replay cannot credit, debit or change any original ledger entry");
                        requireLiveCommerce(helper,fixture,state);
                        var sameAxe=CommerceService.prepareTimberAxe(body);
                        helper.assertTrue(sameAxe.ok()&&sameAxe.id().equals(boughtAxe.id)&&p.marketGold==999&&state.payments().isEmpty()
                                &&state.lots().stream().filter(l->l.owner.equals(Owner.hunter(p.hunterId))).count()==1,
                                "Repeated tool preparation reuses the same original without a second purchase, debit, payable or item");
                        permission[0]=state.timber().job(grant.job());
                        helper.assertTrue(permission[0]!=null,"One exact finite original trunk is commissioned through the production owner API");
                        long beforeControlsGold=p.marketGold;
                        negativeControls(helper,fixture,observer.player,body,p,permission[0],root,lots);
                        var restarted=TimberService.commission(observer.player,body,root);
                        helper.assertTrue(restarted.ok(),"An explicit new owner grant is required after cancellation: "+restarted.message());
                        permission[0]=state.timber().job(restarted.job());
                        requireLiveCommerce(helper,fixture,state);
                        helper.assertTrue(p.marketGold==beforeControlsGold&&state.payments().isEmpty()
                                &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(observer.player)==sellerGold+1,
                                "Synchronous denials, native save callbacks and recommission preserve the already settled axe payment");
                        moneyBoundary[0]=new TimberMoneyBoundary(fixture,state,body,p,permission[0]);
                        cleanup.add(moneyBoundary[0]::close);
                        economyBaseline[0]="cycle="+data.getSimulationCycle()+", marketGold="+p.marketGold
                                +", dailySalary="+p.dailySalary+", marketValue="+p.marketValue;
                        previousEconomyCycle[0]=data.getSimulationCycle();
                        previousEconomyGold[0]=p.marketGold;
                        last[0]=body.position();return;
                    }
                    var body=actor[0];var p=worker[0];elapsed[0]++;
                    moneyBoundary[0].requireValid(helper);
                    boolean working=TimberService.ownsActivity(body);
                    if(wasWorking[0]&&!working&&firstStop[0].equals("none"))firstStop[0]=diagnostic(body,p);
                    wasWorking[0]=working;
                    helper.assertTrue(level.getEntity(body.getUUID())==body&&body.isAlive()&&HunterPresenceManager.profileFor(data,body)==p,
                            "Only the original live native collector owns the work");
                    var axeLot=state.lot(axeId[0]);
                    helper.assertTrue(axeLot!=null&&axeLot.owner.equals(Owner.hunter(p.hunterId))&&axeLot.status==LotStatus.STORED&&axeLot.equipped
                            &&state.lots().stream().filter(l->l.owner.equals(Owner.hunter(p.hunterId))
                                    &&ItemStack.parseOptional(server.registryAccess(),l.stack).is(Items.IRON_AXE)).count()==1,
                            "Elapsed native work retains exactly the same purchased original axe and its collector owner");
                    helper.assertTrue(body.position().distanceToSqr(last[0])<=4,"Real native walking has no discontinuous relocation");last[0]=body.position();
                    var harvested=state.lots().stream().filter(l->l.owner.equals(Owner.hunter(p.hunterId))
                            &&ItemStack.parseOptional(server.registryAccess(),l.stack).is(Items.OAK_LOG)).toList();
                    String economyEvidence="";
                    boolean economyChanged=p.marketGold!=previousEconomyGold[0]||data.getSimulationCycle()!=previousEconomyCycle[0];
                    if(economyChanged||!state.payments().isEmpty()){
                        // Native daily income can change the wallet between work events.
                        // The read-only event brackets separately forbid money from a chop.
                        var payments=state.payments();var originalLots=new ArrayList<String>();
                        originalLots.add("axe="+axeId[0]+":"+(axeLot==null?"absent":axeLot.owner+"/"+axeLot.status));
                        for(var cell:permission[0].original()){
                            var id=permission[0].lotId(cell);var originalLot=state.lot(id);
                            originalLots.add(cell+"="+id+":"+(originalLot==null?"absent":originalLot.owner+"/"+originalLot.status));
                        }
                        economyEvidence="; baseline={"+economyBaseline[0]+"}, previousCycle="+previousEconomyCycle[0]
                                +", currentCycle="+data.getSimulationCycle()+", worldTick="+level.getGameTime()
                                +", elapsed="+elapsed[0]+", bodyTicks="+body.tickCount+", replayTicks="+replayTicks[0]
                                +", previousMarketGold="+previousEconomyGold[0]+", marketGold="+p.marketGold
                                +", dailySalary="+p.dailySalary+", marketValue="+p.marketValue
                                +", marketSales="+p.marketSales+", marketPurchases="+p.marketPurchases
                                +", paymentsEmpty="+payments.isEmpty()+", paymentCount="+payments.size()
                                +", samplesTruncated="+(payments.size()>64)
                                +", payments="+payments.stream().limit(64).map(payment->payment.id+"/"+payment.owner
                                        +"/amount="+payment.amount+"/reason="+payment.reason).toList()
                                +", originalLots="+originalLots+", commerceChanges="+state.changes()
                                +", pendingCommerceActors="+state.pendingActors();
                    }
                    if(economyChanged)com.mojang.logging.LogUtils.getLogger().info("HG_TIMBER_ECONOMY_OBSERVATION {}",economyEvidence);
                    helper.assertTrue(state.payments().isEmpty(),
                            "Unsold original timber has no funded proceeds and cannot replay the already settled axe receipt"+economyEvidence);
                    previousEconomyCycle[0]=data.getSimulationCycle();
                    previousEconomyGold[0]=p.marketGold;
                    helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class,body.getBoundingBox().inflate(14),e->e.getItem().is(Items.OAK_LOG)).isEmpty(),
                            "The native block emits no duplicate ground log after exact escrow transfer");
                    if(working&&!interrupted[0]){
                        com.nexshey.huntersociety.equipment.HunterEquipmentManager.clearHands(body);interrupted[0]=true;
                        helper.assertTrue(body.getMainHandItem().isEmpty()&&!body.getPersistentData().hasUUID("huntersgates:commerce_owned_view")
                                &&permission[0].remaining().size()==3&&harvested.isEmpty()
                                &&ItemStack.parseOptional(server.registryAccess(),state.lot(axeId[0]).stack).getDamageValue()==0,
                                "An explicit native clearHands interruption remains authoritative and retains the unspent original axe and tree");return;
                    }
                    if(interrupted[0]&&!interruptionObserved[0]&&!working){
                        interruptionObserved[0]=true;
                        helper.assertTrue(permission[0].remaining().size()==3&&harvested.isEmpty(),
                                "The next ordinary native entity tick cancels interrupted work without output or source removal");
                    }
                    if(!harvested.isEmpty()){
                        // Observe movement at each new output. Ordinary native
                        // idle AI resumes between chops and after the job ends.
                        if(harvested.size()>previousOutputs[0]){
                            String observation="elapsed="+elapsed[0]+" worldTick="+level.getGameTime()+" bodyTicks="+body.tickCount
                                    +" outputs="+harvested.size()+" previousOutputs="+previousOutputs[0]+" replayTicks="+replayTicks[0]
                                    +" position="+body.position()+" distanceSq="+body.position().distanceToSqr(Vec3.atBottomCenterOf(origin));
                            com.mojang.logging.LogUtils.getLogger().info("HG_TIMBER_OUTPUT_OBSERVATION {}",observation);
                            helper.assertTrue(elapsed[0]>=40&&body.position().distanceToSqr(Vec3.atBottomCenterOf(origin))>4,
                                    "The original collector actually walks and spends native chopping time before output; "+observation);
                        }
                        helper.assertTrue(harvested.stream().allMatch(l->l.status==LotStatus.FIXED_PRICE&&l.stockCountry==0
                                &&ItemStack.matches(ItemStack.parseOptional(server.registryAccess(),l.stack),new ItemStack(Items.OAK_LOG))),
                                "Only exact native original oak outputs become ordinary local supplier offers");
                        if(!reloaded[0]){
                            long beforeSaveGold=p.marketGold;
                            var saved=data.save(new CompoundTag(),level.registryAccess());
                            var load=NativeSocietyCityLifeGameTests.class.getDeclaredMethod("load",CompoundTag.class,net.minecraft.core.HolderLookup.Provider.class);load.setAccessible(true);
                            var restored=(SocietyServicesCarrier)(Object)load.invoke(null,saved,level.registryAccess());
                            var recovered=restored.hg$getServices().commerce();
                            helper.assertTrue(recovered.timber().job(permission[0].id()).remaining().equals(permission[0].remaining())
                                    &&recovered.lot(harvested.getFirst().id).stack.equals(harvested.getFirst().stack)
                                    &&recovered.lot(axeId[0]).owner.equals(Owner.hunter(p.hunterId))&&recovered.payments().isEmpty(),
                                    "The actual native save envelope retains original-cell retirement, exact output and settled axe custody together");reloaded[0]=true;
                            requireLiveCommerce(helper,fixture,state);
                            helper.assertTrue(p.marketGold==beforeSaveGold&&state.payments().isEmpty(),
                                    "The native save and decode leave the current collector wallet and already settled payments unchanged");
                        }
                    }
                    previousOutputs[0]=harvested.size();
                    if(harvested.size()!=3)return;
                    var originalAxe=ItemStack.parseOptional(server.registryAccess(),state.lot(axeId[0]).stack);
                    helper.assertTrue(interruptionObserved[0]&&!permission[0].active()&&state.timber().forWorker(p.hunterId)==null
                            &&originalAxe.is(Items.IRON_AXE)&&originalAxe.getDamageValue()==3
                            &&(body.getMainHandItem().isEmpty()||ItemStack.matches(originalAxe,body.getMainHandItem())),
                            "Three actual log removals exhaust the finite commission and wear the original axe exactly three times");
                    if(replayTicks[0]++==0){
                        helper.assertTrue(level.getBlockState(root).isAir()&&level.getBlockState(root.above()).isAir()&&level.getBlockState(root.above(2)).isAir(),
                                "All credited original blocks were actually removed");
                        level.setBlock(root,Blocks.OAK_LOG.defaultBlockState(),3);
                    }
                    if(replayTicks[0]<100)return;
                    helper.assertTrue(level.getBlockState(root).is(Blocks.OAK_LOG)&&harvested.size()==3
                            &&originalAxe.getDamageValue()==3,"An identical replacement cannot replay the retired permission");
                    moneyBoundary[0].requireComplete(helper);moneyBoundary[0].close();
                    var buyer=new SocietyHunterProfile(UUID.randomUUID(),null,"HG timber buyer","E","Fighter");
                    buyer.level=1;buyer.potential=50;buyer.awakeningPower=100;buyer.powerCeiling=500;buyer.marketGold=1000;buyer.markIndependent();
                    HunterProgressionRules.recalculatePower(buyer);data.putHunterProfile(buyer);cleanup.add(()->data.allHunterProfiles().remove(buyer));
                    long cycle=data.getSimulationCycle();countries.enroll(buyer.hunterId,false,"HG wood buyer",home.x(),home.z(),true,null,cycle);
                    services.life().enroll(buyer.hunterId,LifeState.Career.BLACKSMITH,LifeState.Specialty.GENERAL,"Buy original timber",false,25,false,cycle,0,0);
                    services.life().observe(buyer.hunterId,cycle,0,0,true,false,0,LifeState.Routine.WORKING);
                    var iron=new ItemStack(Items.IRON_INGOT,2);var input=new Lot(UUID.randomUUID(),Owner.hunter(buyer.hunterId),(CompoundTag)iron.save(server.registryAccess()),"Original iron fixture",cycle);
                    input.stockCountry=0;lots.put(input.id,input);
                    Lot offered=harvested.getFirst();long quote=offered.reserve;
                    long supplierBeforeSale=p.marketGold,buyerBeforeSale=buyer.marketGold;
                    long supplierSales=p.marketSales,buyerPurchases=buyer.marketPurchases;
                    var originalWood=offered.stack.copy();
                    var step=CommerceService.class.getDeclaredMethod("autonomousBlacksmith",MinecraftServer.class,
                            com.nexshey.huntersociety.data.HunterSocietySavedData.class,CommerceState.class,SocietyHunterProfile.class,long.class);step.setAccessible(true);
                    step.invoke(null,server,data,state,buyer,cycle);
                    requireLiveCommerce(helper,fixture,state);
                    var woodPayments=state.payments();
                    helper.assertTrue(offered.owner.equals(Owner.hunter(buyer.hunterId))&&offered.status==LotStatus.STORED
                            &&offered.stack.equals(originalWood)&&buyer.marketGold==buyerBeforeSale-quote&&p.marketGold==supplierBeforeSale
                            &&p.marketSales==supplierSales+1&&buyer.marketPurchases==buyerPurchases+1
                            &&woodPayments.size()==1&&woodPayments.getFirst().owner.equals(Owner.hunter(p.hunterId))&&woodPayments.getFirst().amount==quote
                            &&buyer.marketGold+p.marketGold+woodPayments.getFirst().amount==buyerBeforeSale+supplierBeforeSale,
                            "The actual blacksmith purchase conserves both current native wallets and one exact funded supplier receipt for the same original wood");
                    var woodPayment=woodPayments.getFirst();
                    rejectMaterialPurchaseReplay(helper,fixture,state,p,buyer,offered.id,quote);
                    long sellerBeforeClaim=com.nexshey.huntersociety.market.PlayerGuildFunds.balance(observer.player);
                    var beforeClaim=state.toTag();
                    helper.assertTrue(!CommerceService.claimProceeds(observer.player,data,state).ok()
                            &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(observer.player)==sellerBeforeClaim
                            &&p.marketGold==supplierBeforeSale&&buyer.marketGold==buyerBeforeSale-quote&&state.toTag().equals(beforeClaim),
                            "The player cannot claim the Hunter supplier's payable or replay the earlier axe seller payment");
                    requireOriginalPayment(helper,state,woodPayment);
                    if(exerciseBusyPostControl)busyPostControlNavigation(helper,fixture,observer.player,body,p,root,origin);
                    postDestroyControls(helper,fixture,observer.player,body,p,root,axeId[0]);
                    requireLiveCommerce(helper,fixture,state);requireOriginalPayment(helper,state,woodPayment);
                    helper.assertTrue(p.marketGold==supplierBeforeSale&&buyer.marketGold==buyerBeforeSale-quote
                            &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(observer.player)==sellerBeforeClaim,
                            "The synchronous native callback and authority-replacement controls preserve all actual transaction balances");
                    var restored=(SocietyServicesCarrier)(Object)NativeSocietyCityLifeGameTests.load(
                            data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
                    var recovered=restored.hg$getServices().commerce();
                    requireOriginalPayment(helper,recovered,woodPayment);
                    helper.assertTrue(recovered.lot(offered.id).owner.equals(Owner.hunter(buyer.hunterId))
                            &&recovered.lot(offered.id).stack.equals(originalWood)
                            &&recovered.payments().stream().noneMatch(payment->payment.id.equals(axePayment[0].id)),
                            "The native save retains the funded wood receipt and exact transferred original without restoring the spent axe receipt");
                    var current=fixture.carrier.hg$getServices();
                    fixture.carrier.hg$setServices(new SocietyServicesState(current.life(),recovered,current.civic(),current.policyRevision(),
                            current.autonomousSummits(),current.autonomousTactics(),current.raidDebriefs(),current.cityLife(),current.transport()));
                    requireLiveCommerce(helper,fixture,recovered);
                    var savedLedger=recovered.toTag();
                    helper.assertTrue(!CommerceService.claimProceeds(observer.player,data,recovered).ok()
                            &&com.nexshey.huntersociety.market.PlayerGuildFunds.balance(observer.player)==sellerBeforeClaim
                            &&p.marketGold==supplierBeforeSale&&buyer.marketGold==buyerBeforeSale-quote&&recovered.toTag().equals(savedLedger),
                            "The installed native save preserves receipt ownership and cannot replay the already paid player receipt");
                    rejectMaterialPurchaseReplay(helper,fixture,recovered,p,buyer,offered.id,quote);
                    requireOriginalPayment(helper,recovered,woodPayment);
                    close.run();helper.succeed();
                }catch(Exception failure){close.run();throw new RuntimeException(failure);}catch(Error failure){close.run();throw failure;}
            });armed[0]=true;
        }finally{if(!armed[0])close.run();}
    }

    private static void requireLiveCommerce(GameTestHelper helper,NativeSocietyCityLifeGameTests.Fixture fixture,CommerceState expected){
        var services=fixture.carrier.hg$getServices();
        helper.assertTrue(SocietyServices.nativeData(fixture.level.getServer())==fixture.data
                        &&fixture.carrier.hg$getQuarantinedServices()==null&&services!=null&&services.commerce()==expected,
                "Every timber payment observation uses the actual installed native commerce owner");
    }

    private static void requireOriginalPayment(GameTestHelper helper,CommerceState state,Payment original){
        var payments=state.payments();
        helper.assertTrue(payments.size()==1&&payments.getFirst().id.equals(original.id)
                        &&payments.getFirst().owner.equals(original.owner)&&payments.getFirst().amount==original.amount
                        &&payments.getFirst().reason.equals(original.reason),
                "The sole funded original receipt retains its exact identity, owner, amount and reason");
    }

    /** Replay the same material transaction primitive used by autonomousBlacksmith,
     * not the combat-equipment API which independently rejects wooden supplies. */
    private static void rejectMaterialPurchaseReplay(GameTestHelper helper,NativeSocietyCityLifeGameTests.Fixture fixture,
            CommerceState state,SocietyHunterProfile supplier,SocietyHunterProfile buyer,UUID original,long quote)throws Exception{
        requireLiveCommerce(helper,fixture,state);
        long sellerGold=supplier.marketGold,buyerGold=buyer.marketGold;
        long sales=supplier.marketSales,purchases=buyer.marketPurchases;
        var before=state.toTag();
        var purchase=CommerceService.class.getDeclaredMethod("placeFixedPurchase",MinecraftServer.class,
                com.nexshey.huntersociety.data.HunterSocietySavedData.class,CommerceState.class,Lot.class,Owner.class,
                long.class,long.class,net.minecraft.server.level.ServerPlayer.class);purchase.setAccessible(true);
        var replay=(CommerceService.Result)purchase.invoke(null,fixture.level.getServer(),fixture.data,state,state.lot(original),
                Owner.hunter(buyer.hunterId),quote,fixture.data.getSimulationCycle(),null);
        requireLiveCommerce(helper,fixture,state);
        helper.assertTrue(!replay.ok()&&fixture.data.getHunterProfile(supplier.hunterId)==supplier
                        &&fixture.data.getHunterProfile(buyer.hunterId)==buyer&&supplier.marketGold==sellerGold&&buyer.marketGold==buyerGold
                        &&supplier.marketSales==sales&&buyer.marketPurchases==purchases&&state.toTag().equals(before),
                "The actual material-purchase primitive rejects replay of the same transferred original without another debit, payable or sale");
    }

    /** Read-only brackets around the original actor's natural post-tick work.
     * Timber runs at NORMAL; LOW observes it before ordinary LOWEST commerce.
     * Daily income between these events remains owned by the native simulation. */
    private static final class TimberMoneyBoundary implements AutoCloseable{
        private record Snapshot(long gold,List<Payment> payments,Set<UUID> outputs,int bodyTick,long cycle){}
        private final NativeSocietyCityLifeGameTests.Fixture fixture;
        private final CommerceState state;
        private final HunterEntity body;
        private final SocietyHunterProfile worker;
        private final Set<UUID> originalIds;
        private final Set<UUID> credited=new HashSet<>();
        private final java.util.function.Consumer<EntityTickEvent.Post> before=this::before,after=this::after;
        private EntityTickEvent.Post pending;
        private Snapshot snapshot;
        private int pairs;
        private boolean closed;
        private String violation;

        TimberMoneyBoundary(NativeSocietyCityLifeGameTests.Fixture fixture,CommerceState state,HunterEntity body,
                SocietyHunterProfile worker,TimberState.Job permission){
            this.fixture=fixture;this.state=state;this.body=body;this.worker=worker;
            originalIds=Set.copyOf(permission.original().stream().map(permission::lotId).toList());
            if(originalIds.size()!=3)throw new IllegalArgumentException("The original timber fixture has exactly three output identities");
            try{
                NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,EntityTickEvent.Post.class,before);
                NeoForge.EVENT_BUS.addListener(EventPriority.LOW,false,EntityTickEvent.Post.class,after);
            }catch(RuntimeException failure){close();throw failure;}
        }

        private boolean current(){
            var services=fixture.carrier.hg$getServices();
            return SocietyServices.nativeData(fixture.level.getServer())==fixture.data
                    &&fixture.carrier.hg$getQuarantinedServices()==null&&services!=null&&services.commerce()==state
                    &&fixture.data.getHunterProfile(worker.hunterId)==worker&&fixture.level.getEntity(body.getUUID())==body;
        }
        private Set<UUID> outputs(){
            var result=new HashSet<UUID>();
            for(UUID id:originalIds)if(state.lot(id)!=null)result.add(id);
            return Set.copyOf(result);
        }
        private void fail(String message){if(violation==null)violation=message+" bodyTicks="+body.tickCount+" actor="+body.getUUID();}
        private void before(EntityTickEvent.Post event){
            if(closed||event.getEntity()!=body)return;
            try{
                // Do not overwrite the original snapshot if a native callback reenters this event.
                if(pending!=null){fail("Overlapping native timber money observation");return;}
                if(!current()){fail("Detached original commerce, profile or body before native work");return;}
                pending=event;snapshot=new Snapshot(worker.marketGold,state.payments(),outputs(),body.tickCount,fixture.data.getSimulationCycle());
            }catch(RuntimeException failure){fail("Native work observation failed before dispatch: "+failure);}
        }
        private void after(EntityTickEvent.Post event){
            if(closed||event.getEntity()!=body)return;
            if(pending!=event||snapshot==null){fail("Unpaired native timber money observation");return;}
            try{
                pairs++;
                if(!current()||body.tickCount!=snapshot.bodyTick())fail("Native work changed its original authority or event tick");
                var payments=state.payments();
                if(worker.marketGold!=snapshot.gold()||!payments.equals(snapshot.payments()))
                    fail("Native timber work changed money or payment escrow: before="+snapshot.gold()+" after="+worker.marketGold
                            +" paymentsBefore="+snapshot.payments().size()+" paymentsAfter="+payments.size()
                            +" cycleBefore="+snapshot.cycle()+" cycleAfter="+fixture.data.getSimulationCycle());
                var afterOutputs=outputs();
                if(!afterOutputs.containsAll(snapshot.outputs()))fail("Native work removed an already credited original output");
                for(UUID id:afterOutputs)if(!snapshot.outputs().contains(id)){
                    var lot=state.lot(id);
                    if(!credited.add(id)||!lot.owner.equals(Owner.hunter(worker.hunterId))||lot.status!=LotStatus.FIXED_PRICE)
                        fail("Native work duplicated or reassigned original output "+id);
                }
            }catch(RuntimeException failure){fail("Native work observation failed after dispatch: "+failure);}
            finally{pending=null;snapshot=null;}
        }
        void requireValid(GameTestHelper helper){
            helper.assertTrue(violation==null&&pending==null,
                    "Each paired original native timber work event preserves its current wallet and payment escrow; violation="+violation
                            +" pairedEvents="+pairs+" pending="+(pending!=null)+" observedOriginals="+credited.size());
        }
        void requireComplete(GameTestHelper helper){
            requireValid(helper);
            helper.assertTrue(pairs>0&&credited.equals(originalIds),
                    "All three actual original timber outputs were credited inside the unchanged-money native event brackets");
            com.mojang.logging.LogUtils.getLogger().info("HG_TIMBER_MONEY_BOUNDARY actor={} pairedEvents={} originalOutputs={} noWorkMoney=true",
                    body.getUUID(),pairs,credited.size());
        }
        @Override public void close(){
            if(closed)return;closed=true;
            NeoForge.EVENT_BUS.unregister(before);NeoForge.EVENT_BUS.unregister(after);
        }
    }

    private static String diagnostic(HunterEntity body,SocietyHunterProfile profile)throws Exception{
        var eligible=TimberService.class.getDeclaredMethod("eligible",HunterEntity.class);eligible.setAccessible(true);
        return "tick="+body.tickCount+" eligible="+(eligible.invoke(null,body)==profile)+" hand="+body.getMainHandItem()
                +" view="+body.getPersistentData().get("huntersgates:commerce_owned_view")+" navDone="+body.getNavigation().isDone()
                +" target="+body.getTarget()+" ai="+!body.isNoAi()+" ground="+body.onGround()+" idle="+profile.isOperationallyIdle()
                +" independent="+profile.hasIndependentWorldActivity()+" damage="+body.getLastDamageSource();
    }

    /** Deterministically exercise a non-timber native path only after all original
     * elapsed harvesting, replay, conservation and paid-sale assertions pass.
     * This is a callback-fixture precondition regression, not evidence of the
     * unobserved branch behind an earlier hosted failure. */
    private static void busyPostControlNavigation(GameTestHelper helper,NativeSocietyCityLifeGameTests.Fixture fixture,
            net.minecraft.server.level.ServerPlayer owner,HunterEntity body,SocietyHunterProfile worker,
            BlockPos root,BlockPos origin)throws Exception{
        var state=SocietyServices.state(fixture.level.getServer()).commerce();
        var eligible=TimberService.class.getDeclaredMethod("eligible",HunterEntity.class);eligible.setAccessible(true);
        helper.assertTrue(eligible.invoke(null,body)==worker&&!TimberService.ownsActivity(body),
                "The completed original collector remains eligible and has no timber-owned activity before the isolated busy-navigation control");
        BlockPos first=origin.west(2),second=origin.east(9);
        BlockPos destination=body.distanceToSqr(Vec3.atBottomCenterOf(first))>body.distanceToSqr(Vec3.atBottomCenterOf(second))?first:second;
        var path=body.getNavigation().createPath(destination,0);
        helper.assertTrue(path!=null&&path.canReach()&&body.getNavigation().moveTo(path,.8)
                        &&body.getNavigation().getPath()==path&&!body.getNavigation().isDone(),
                "A real non-timber native path is pending on the already-verified supported fixture lane");
        long gold=worker.marketGold;int jobs=state.timber().size(),lots=state.lots().size();
        var tool=body.getMainHandItem().copy();var refused=TimberService.commission(owner,body,root);
        helper.assertTrue(!refused.ok()&&refused.message().equals("Use an available native material collector beside the loaded tree.")
                        &&worker.marketGold==gold&&state.timber().size()==jobs&&state.lots().size()==lots
                        &&ItemStack.matches(tool,body.getMainHandItem())&&body.getNavigation().getPath()==path
                        &&!body.getNavigation().isDone()&&!TimberService.ownsActivity(body),
                "Production commissioning rejects the genuine busy native path without stopping it or changing gold, tool, lots or timber grants");
        com.mojang.logging.LogUtils.getLogger().info("HG_TIMBER_POST_CONTROL_BUSY_PATH bodyTicks={} pathNodes={} destination={} navDone={} originalWorkComplete=true",
                body.tickCount,path.getNodeCount(),destination,body.getNavigation().isDone());
    }

    private static void negativeControls(GameTestHelper helper,NativeSocietyCityLifeGameTests.Fixture fixture,
            net.minecraft.server.level.ServerPlayer owner,HunterEntity body,SocietyHunterProfile worker,
            TimberState.Job permission,BlockPos root,Map<UUID,Lot> lots)throws Exception{
        var level=fixture.level;var server=level.getServer();var state=SocietyServices.state(server).commerce();
        var target=permission.next();var before=body.getMainHandItem().copy();int originalLots=lots.size();
        Vec3 setupPosition=body.position();
        // Independent denial controls finish before the elapsed walking clock.
        // Their real attempted native mutation is within reach, so a different
        // range denial cannot accidentally make the callback tests pass.
        body.setPos(Vec3.atBottomCenterOf(root.west(2)));body.setOnGround(true);
        try{
        var reach=TimberService.class.getDeclaredMethod("inReach",HunterEntity.class,BlockPos.class);reach.setAccessible(true);
        var actualHit=level.clip(new net.minecraft.world.level.ClipContext(body.getEyePosition(),Vec3.atCenterOf(root),
                net.minecraft.world.level.ClipContext.Block.OUTLINE,net.minecraft.world.level.ClipContext.Fluid.NONE,body));
        helper.assertTrue((Boolean)reach.invoke(null,body,root),"Callback denial controls use actual physical reach; root="+root
                +" block="+level.getBlockState(root)+" position="+body.position()+" eye="+body.getEyePosition()+" box="+body.getBoundingBox()
                +" hit="+actualHit.getType()+":"+actualHit.getBlockPos());
        var safe=TimberService.class.getDeclaredMethod("safeCell",net.minecraft.server.level.ServerLevel.class,BlockPos.class);safe.setAccessible(true);
        helper.assertTrue((Boolean)safe.invoke(null,level,root)&&!(Boolean)safe.invoke(null,level,fixture.workshop.entrance()),
                "A finite woodland site is admitted while even a public registered facility remains protected");
        helper.assertTrue(fixture.state.property(fixture.home.id()).owner().kind()==com.huntersandgates.citylife.CityLifeState.OwnerKind.PLAYER
                &&!(Boolean)safe.invoke(null,level,fixture.home.entrance().atY(fixture.home.privateFloorY())),
                "The real player-owned property is denied even to the world's forestry commissioner");
        var capacity=TimberService.class.getDeclaredMethod("capacity",CommerceState.class,TimberState.Job.class,TimberState.Cell.class);capacity.setAccessible(true);
        var fillers=new ArrayList<UUID>();
        try{
            while(lots.size()<MAX_LOTS){var dirt=new ItemStack(Items.DIRT);var fill=new Lot(UUID.randomUUID(),Owner.player(owner.getUUID()),
                    (CompoundTag)dirt.save(server.registryAccess()),"Capacity fixture",0);fillers.add(fill.id);lots.put(fill.id,fill);}
            helper.assertTrue(!(Boolean)capacity.invoke(null,state,permission,target)&&level.getBlockState(root).is(Blocks.OAK_LOG),
                    "A full original-item warehouse refuses extraction before any original block is removed");
        }finally{for(UUID id:fillers)lots.remove(id);}
        var settle=TimberService.class.getDeclaredMethod("settle",HunterEntity.class,
                com.nexshey.huntersociety.data.HunterSocietySavedData.class,CommerceState.class,SocietyHunterProfile.class,
                TimberState.Job.class,TimberState.Cell.class,ItemStack.class);settle.setAccessible(true);
        boolean grief=level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
        level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false,server);
        try{helper.assertTrue(!(Boolean)settle.invoke(null,body,fixture.data,state,worker,permission,target,before),
                "The native mob-griefing policy vetoes timber settlement");}
        finally{level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(grief,server);}
        boolean[] called={false};java.util.function.Consumer<LivingDestroyBlockEvent> veto=event->{if(event.getEntity()==body){called[0]=true;event.setCanceled(true);}};
        NeoForge.EVENT_BUS.addListener(LivingDestroyBlockEvent.class,veto);
        try{helper.assertTrue(!(Boolean)settle.invoke(null,body,fixture.data,state,worker,permission,target,before)&&called[0],
                "An actual native block-protection listener can veto the attempted chop");}
        finally{NeoForge.EVENT_BUS.unregister(veto);}
        var carrier=(SocietyServicesCarrier)(Object)fixture.data;var previous=carrier.hg$getServices();
        var load=NativeSocietyCityLifeGameTests.class.getDeclaredMethod("load",CompoundTag.class,net.minecraft.core.HolderLookup.Provider.class);load.setAccessible(true);
        var reloaded=(SocietyServicesCarrier)(Object)load.invoke(null,fixture.data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
        boolean[] swapped={false};java.util.function.Consumer<LivingDestroyBlockEvent> swap=event->{
            if(event.getEntity()==body){swapped[0]=true;carrier.hg$setServices(reloaded.hg$getServices());}
        };
        NeoForge.EVENT_BUS.addListener(LivingDestroyBlockEvent.class,swap);
        try{helper.assertTrue(!(Boolean)settle.invoke(null,body,fixture.data,state,worker,permission,target,before)&&swapped[0],
                "A native protection callback replacing the authoritative save cannot settle into the detached original warehouse");}
        finally{NeoForge.EVENT_BUS.unregister(swap);carrier.hg$setServices(previous);}
        helper.assertTrue(reloaded.hg$getServices().commerce().timber().job(permission.id()).remaining().size()==3
                &&reloaded.hg$getServices().commerce().lots().size()==originalLots,
                "The live reloaded authority receives neither a hidden source retirement nor an original output from a stale transaction");
        helper.assertTrue(permission.remaining().size()==3&&lots.size()==originalLots&&ItemStack.matches(before,body.getMainHandItem())
                &&level.getBlockState(root).is(Blocks.OAK_LOG),"Denials preserve original cells, inventory, tool wear and permission");
        level.setBlock(root.above(2),Blocks.AIR.defaultBlockState(),3);level.setBlock(root.above(2),Blocks.OAK_LOG.defaultBlockState(),3);
        helper.assertTrue(permission.remaining().size()==2&&!permission.remaining().contains(new TimberState.Cell(root.getX(),root.getY()+2,root.getZ())),
                "Actual loaded-chunk mutation permanently retires a changed original, including an identical replacement");
        helper.assertTrue(TimberService.cancel(owner,permission.id()).ok()&&!permission.active()
                &&state.timber().forWorker(worker.hunterId)==null&&!TimberService.cancel(owner,permission.id()).ok(),
                "The genuine world owner revokes only remaining work and a canceled job cannot replay");
        }finally{body.setPos(setupPosition);body.setDeltaMovement(Vec3.ZERO);body.setOnGround(true);}
    }

    /** Adversarial native callbacks are separate from the completed elapsed
     * movement/conservation run above. Each control gets a new explicit grant. */
    private static void postDestroyControls(GameTestHelper helper,NativeSocietyCityLifeGameTests.Fixture fixture,
            net.minecraft.server.level.ServerPlayer owner,HunterEntity body,SocietyHunterProfile worker,
            BlockPos root,UUID axeId)throws Exception{
        var level=fixture.level;var server=level.getServer();var state=SocietyServices.state(server).commerce();
        var carrier=(SocietyServicesCarrier)(Object)fixture.data;var services=carrier.hg$getServices();
        var settle=TimberService.class.getDeclaredMethod("settle",HunterEntity.class,
                com.nexshey.huntersociety.data.HunterSocietySavedData.class,CommerceState.class,SocietyHunterProfile.class,
                TimberState.Job.class,TimberState.Cell.class,ItemStack.class);settle.setAccessible(true);
        // All real elapsed work, replay and funded-sale checks have finished.
        // These synchronous adversarial callbacks already reposition the actor;
        // isolate their idle setup from any unrelated native stroll path without
        // changing ordinary commission eligibility or natural harvesting AI.
        helper.assertTrue(!TimberService.ownsActivity(body),"The callback fixture starts only after the original timber-owned activity has finished");
        body.getNavigation().stop();
        var initial=body.position();TimberService.stop(body);body.setPos(Vec3.atBottomCenterOf(root.west(2)));body.setOnGround(true);
        try{
            for(int y=0;y<3;y++)level.setBlock(root.above(y),Blocks.OAK_LOG.defaultBlockState(),3);
            var grant=TimberService.commission(owner,body,root);
            helper.assertTrue(grant.ok(),"Post-destroy hand replacement has its own explicit native owner grant: "+grant.message());
            var job=state.timber().job(grant.job());var cell=job.next();var tool=body.getMainHandItem().copy();
            int lotsBefore=state.lots().size();boolean[] swapped={false};
            var replacement=new ItemStack(Items.IRON_PICKAXE);
            java.util.function.Consumer<NeighborNotifyEvent> replace=event->{
                if(!swapped[0]&&event.getLevel()==level&&event.getPos().equals(root)&&level.getBlockState(root).isAir()){
                    swapped[0]=true;CommerceService.captureOwnedEquipment(body,true);
                    body.setItemSlot(EquipmentSlot.MAINHAND,replacement);
                }
            };
            NeoForge.EVENT_BUS.addListener(NeighborNotifyEvent.class,replace);
            try{helper.assertTrue((Boolean)settle.invoke(null,body,fixture.data,state,worker,job,cell,tool)&&swapped[0],
                    "An actual native neighbor callback replaces the hand only after the original log is removed");}
            finally{NeoForge.EVENT_BUS.unregister(replace);}
            helper.assertTrue(level.getBlockState(root).isAir()&&job.remaining().size()==2&&state.lots().size()==lotsBefore+1
                    &&state.lot(job.lotId(cell))!=null&&state.lot(job.lotId(cell)).status==LotStatus.FIXED_PRICE
                    &&ItemStack.matches(tool,ItemStack.parseOptional(server.registryAccess(),state.lot(axeId).stack))
                    &&body.getMainHandItem()==replacement&&replacement.getDamageValue()==0,
                    "The changed original is credited once, and neither the stored original nor unrelated replacement is charged wear after the swap");
            helper.assertTrue(TimberService.cancel(owner,job.id()).ok(),"The callback control revokes its unworked original cells");
            // The unmarked replacement is fixture-owned and removed before the
            // next control; the genuine purchased axe remains the same lot.
            body.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
            for(int y=0;y<3;y++)level.setBlock(root.above(y),Blocks.OAK_LOG.defaultBlockState(),3);
            var nextGrant=TimberService.commission(owner,body,root);
            helper.assertTrue(nextGrant.ok(),"Post-destroy authority replacement has its own explicit native owner grant: "+nextGrant.message());
            var nextJob=state.timber().job(nextGrant.job());var nextCell=nextJob.next();var nextTool=body.getMainHandItem().copy();
            var load=NativeSocietyCityLifeGameTests.class.getDeclaredMethod("load",CompoundTag.class,net.minecraft.core.HolderLookup.Provider.class);load.setAccessible(true);
            var restored=(SocietyServicesCarrier)(Object)load.invoke(null,fixture.data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            int before=state.lots().size();boolean[] reloaded={false};
            java.util.function.Consumer<NeighborNotifyEvent> reload=event->{
                if(!reloaded[0]&&event.getLevel()==level&&event.getPos().equals(root)&&level.getBlockState(root).isAir()){
                    reloaded[0]=true;carrier.hg$setServices(restored.hg$getServices());
                }
            };
            NeoForge.EVENT_BUS.addListener(NeighborNotifyEvent.class,reload);
            try{helper.assertTrue(!(Boolean)settle.invoke(null,body,fixture.data,state,worker,nextJob,nextCell,nextTool)&&reloaded[0],
                    "A native neighbor callback replacing the save after removal cannot credit a detached or newly loaded warehouse");}
            finally{NeoForge.EVENT_BUS.unregister(reload);carrier.hg$setServices(services);}
            var recovered=restored.hg$getServices().commerce();
            helper.assertTrue(level.getBlockState(root).isAir()&&state.lots().size()==before&&recovered.lots().size()==before
                    &&nextJob.remaining().size()==2&&recovered.timber().job(nextJob.id()).remaining().size()==2
                    &&state.lot(nextJob.lotId(nextCell))==null&&recovered.lot(nextJob.lotId(nextCell))==null,
                    "Both authorities retire the observed changed original; fail-closed loss has no paid output or identical-cell replay");
            helper.assertTrue(TimberService.cancel(owner,nextJob.id()).ok(),"The last callback control revokes its remaining source permission");
        }finally{carrier.hg$setServices(services);body.setPos(initial);body.setDeltaMovement(Vec3.ZERO);body.setOnGround(true);}
    }
}
