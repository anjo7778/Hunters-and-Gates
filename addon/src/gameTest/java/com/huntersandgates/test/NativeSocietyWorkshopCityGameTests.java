package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.Visibility;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.fml.ModList;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/**
 * Required when the actual city source is combined with Phase 6. Controlled
 * infrastructure fixture: actual frozen city plan, public deed, native worker
 * and loaded chunk proof. Not a claim of natural fresh-world generation.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyWorkshopCityGameTests {
    @SuppressWarnings("unchecked")
    @GameTest(template="empty",batch="equipment_workshop_city",timeoutTicks=200)
    public static void assignedPublicCityWorkshopFurnishesRealNativePairOnlyOnce(GameTestHelper helper)throws Exception{
        if(!ModList.get().isLoaded("slrforge")){helper.succeed();return;}
        var level=helper.getLevel();var server=level.getServer();
        var data=SocietyServices.nativeData(server);
        var carrier=(SocietyServicesCarrier)(Object)data;
        var previous=carrier.hg$getServices();Tag quarantine=carrier.hg$getQuarantinedServices();
        var infraField=InfrastructureServer.class.getDeclaredField("ACTIVE");infraField.setAccessible(true);
        var infra=(Map<ServerLevel,InfrastructureSavedData>)infraField.get(null);
        var oldInfrastructure=infra.get(level);
        var countryField=CountryServer.class.getDeclaredField("ACTIVE");countryField.setAccessible(true);
        var countryCache=(Map<MinecraftServer,CountrySavedData>)countryField.get(null);
        var previousCountry=CountryServer.data(server);
        var originalBlocks=new LinkedHashMap<BlockPos,BlockState>();
        var originalProof=new LinkedHashMap<LevelChunk,Optional<String>>();
        SocietyHunterProfile smith=null;HunterEntity actor=null;
        // The distant disposable city fixture loads block chunks explicitly.
        // That alone does not publish entities in the native visible UUID
        // index; use the real native entity manager's section-status API.
        var sections=((com.huntersandgates.society.mixin.CityEntitySectionsAccessor)(Object)level).hg$entitySections();
        ChunkPos workerChunk=null;Visibility originalVisibility=null;
        try{
            carrier.hg$setServices(new SocietyServicesState());carrier.hg$setQuarantinedServices(null);
            var services=SocietyServices.state(server);var commerce=services.commerce();
            services.life().settings(false,true);
            long cycle=Math.max(0,data.getSimulationCycle());
            var countries=new CountryState(606,new CountryConfig(2,8192,1));
            countryCache.put(server,new CountrySavedData(countries));
            smith=new SocietyHunterProfile(UUID.randomUUID(),null,"Workshop city specialist","E","Fighter");
            smith.level=1;smith.potential=50;smith.awakeningPower=100;smith.powerCeiling=500;
            smith.marketGold=1000;smith.professionalReputation=100;
            smith.markIndependent();HunterProgressionRules.recalculatePower(smith);data.putHunterProfile(smith);
            services.life().enroll(smith.hunterId,LifeState.Career.HUNTER,LifeState.Specialty.FRONTLINE,"Learn",false,25,false,cycle,0,0);
            services.life().observe(smith.hunterId,cycle,0,0,true,false,0,LifeState.Routine.AVAILABLE);
            helper.assertTrue(LifeService.changeCareer(server,smith.hunterId,LifeState.Career.BLACKSMITH),"Actual native workshop specialist");
            var capital=countries.country(0).cities().getFirst();
            countries.enroll(smith.hunterId,false,"Test",capital.x(),capital.z(),true,null,cycle);

            // The ordinary GameTest origin can be beyond the city's bounded
            // coordinates. Use the established disposable city-fixture range.
            int x=100_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),1000)*512;
            int z=100_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),1000)*512;
            int y=80;
            var footprint=new InfrastructurePlan.Footprint(x,z,x+31,z+31);
            var facility=new InfrastructurePlan.Facility("f/0/0/workshop/0",new SiteKey(0,0),FacilityKind.WORKSHOP,
                footprint,y,Direction.NORTH,InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(FacilityKind.WORKSHOP,footprint,y));
            var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);
            constructor.setAccessible(true);
            var plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),List.of(facility),List.of(),List.of());
            var completion=InfrastructureSavedData.create(plan);
            services.cityLife().bind(plan.fingerprint());
            helper.assertTrue(services.cityLife().registerFacility(facility.id(),"WORKSHOP",0,0,facility.address()),
                "Existing city deed owner registers the actual public workshop");
            infra.put(level,completion);
            for(int cx=x>>4;cx<=(x+31)>>4;cx++)for(int cz=z>>4;cz<=(z+31)>>4;cz++){
                var chunk=level.getChunk(cx,cz);
                originalProof.put(chunk,chunk.hasData(InfrastructureServer.CHUNK_PROOF)
                    ?Optional.of(chunk.getData(InfrastructureServer.CHUNK_PROOF)):Optional.empty());
                chunk.removeData(InfrastructureServer.CHUNK_PROOF);
            }
            var station=new BlockPos(x+20,y+1,z+26);var pylon=station.east();var approach=station.north(2);
            for(int bx=x+17;bx<=x+24;bx++)for(int bz=z+22;bz<=z+29;bz++)for(int by=y;by<=y+4;by++){
                var pos=new BlockPos(bx,by,bz);
                helper.assertTrue(level.getBlockEntity(pos)==null,"Controlled bay does not replace pre-existing block entities");
                var expected=ModernFacilityTemplates.block(facility,bx,by,bz);
                helper.assertTrue(expected!=null&&!expected.hasBlockEntity(),"Original bay is a clear template area: "+pos);
                originalBlocks.put(pos,level.getBlockState(pos));level.setBlock(pos,expected,3);
            }
            workerChunk=new ChunkPos(approach);
            var workerLevelChunk=level.getChunk(workerChunk.x,workerChunk.z);
            originalVisibility=Visibility.fromFullChunkStatus(workerLevelChunk.getFullStatus());
            sections.updateChunkStatus(workerChunk,Visibility.TICKING);
            actor=(HunterEntity)SololevelingModEntities.HUNTER.get().create(level);
            helper.assertTrue(actor!=null,"Real native Hunter");
            actor.setPos(approach.getX()+.5,approach.getY(),approach.getZ()+.5);
            actor.setNoGravity(true);actor.setNoAi(false);HunterPresenceManager.syncIdentity(smith,actor,level.getGameTime());
            helper.assertTrue(level.addFreshEntity(actor),"Native specialist presence is physically loaded");
            smith.presenceEntityId=actor.getUUID();
            helper.assertTrue(sections.isLoaded(actor.getUUID())&&level.getEntity(smith.presenceEntityId)==actor,
                "Real native entity UUID lookup resolves the exact specialist, not just a loaded block chunk");
            var admission=Class.forName("com.huntersandgates.society.commerce.NpcWorkshopAdmission");
            var eligible=admission.getDeclaredMethod("eligibleWorker",HunterEntity.class);eligible.setAccessible(true);
            helper.assertTrue(((Optional<?>)eligible.invoke(null,actor)).filter(smith.hunterId::equals).isPresent(),
                "The published original entity meets the native idle specialist boundary");
            var assigned=admission.getDeclaredMethod("assignedBay",HunterEntity.class);assigned.setAccessible(true);
            helper.assertTrue(((Optional<?>)assigned.invoke(null,actor)).isEmpty(),
                "A registered deed without complete infrastructure never admits workshop installation");
            for(var chunk:originalProof.keySet())completion.markComplete(chunk.getPos().x,chunk.getPos().z);
            var bay=((Optional<?>)assigned.invoke(null,actor)).orElseThrow();
            var furnishing=Class.forName("com.huntersandgates.society.commerce.WorkshopCityFurnishing");
            var ready=furnishing.getDeclaredMethod("readyOrInstall",ServerLevel.class,CommerceState.class,bay.getClass());
            ready.setAccessible(true);
            helper.assertTrue(!(Boolean)ready.invoke(null,level,commerce,bay)&&level.getBlockState(station).isAir(),
                "Completion metadata alone cannot place a machine without the actual loaded chunk proof");
            for(var chunk:originalProof.keySet())chunk.setData(InfrastructureServer.CHUNK_PROOF,plan.fingerprint());
            level.setBlock(station,Blocks.COBBLESTONE.defaultBlockState(),3);
            helper.assertTrue(!(Boolean)ready.invoke(null,level,commerce,bay)&&level.getBlockState(station).is(Blocks.COBBLESTONE)
                &&level.getBlockState(pylon).isAir(),"Altered city bay cannot be overwritten");
            level.setBlock(station,ModernFacilityTemplates.block(facility,station.getX(),station.getY(),station.getZ()),3);
            data.setDirty();level.getDataStorage().save();
            helper.assertTrue(!data.isDirty(),"Initial original native Society file is available");
            helper.assertTrue((Boolean)ready.invoke(null,level,commerce,bay),
                "Real verified public workshop bay installs the actual native Mana Anvil and Pylon");
            var anvil=level.getBlockEntity(station);var power=level.getBlockEntity(pylon);
            helper.assertTrue(anvil!=null&&power!=null&&NativeForgePowerGameTests.integer(power,"storedMana")==0,
                "Native infrastructure installs no free mana");
            var inv=NativeForgePowerGameTests.stationInventory(anvil);
            for(int slot=0;slot<inv.getSlots();slot++)helper.assertTrue(inv.getStackInSlot(slot).isEmpty(),"No free original manufacturing stock");
            helper.assertTrue((Boolean)ready.invoke(null,level,commerce,bay)&&level.getBlockEntity(station)==anvil
                &&level.getBlockEntity(pylon)==power,"Repeated installation does not replace original machines");
            // Real seller-held material, pattern and fuel enter the existing
            // native escrow. The procurement decision must not buy the first
            // ingredient until the complete reviewed route is available.
            try(var seller=TestHunters.unawakened(helper)){
                var customer=seller.player;
                countries.enroll(customer.getUUID(),true,"Test supplier",capital.x(),capital.z(),true,null,cycle);
                var supply=Class.forName("com.huntersandgates.society.commerce.NpcWorkshopSupply");
                var purchase=supply.getDeclaredMethod("tryPurchase",MinecraftServer.class,com.nexshey.huntersociety.data.HunterSocietySavedData.class,
                    CommerceState.class,SocietyHunterProfile.class,
                    com.huntersandgates.society.commerce.RegionalAuctionMarket.class,long.class,java.util.function.Consumer.class);
                purchase.setAccessible(true);
                var trace=new ArrayList<String>();
                java.util.function.Consumer<String> observer=trace::add;
                var stock=NativeForgePowerGameTests.stack(helper,"huntersgates:argentite_ingot").copyWithCount(2);
                customer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,stock.copy());
                var offered=com.huntersandgates.society.commerce.CommerceService.openFixedPrice(customer,data,commerce,1,3);
                helper.assertTrue(offered.ok()&&customer.getMainHandItem().isEmpty(),"Real supplier escrows original ingot stack: "+offered.message());
                String key="huntersgates.experimentalNativeWorkshops";String old=System.getProperty(key);
                try{
                    System.setProperty(key,"true");
                    long wallet=smith.marketGold;
                    helper.assertTrue(level.getEntity(smith.presenceEntityId)==actor,
                        "Worker remains genuinely visible after native machine and Society checkpoints");
                    helper.assertTrue(!(Boolean)purchase.invoke(null,server,data,commerce,smith,
                            com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(server,commerce,cycle),cycle,observer)
                            &&smith.marketGold==wallet&&commerce.lot(offered.id()).status==CommerceState.LotStatus.FIXED_PRICE,
                        "Incomplete route cannot spend the native worker's money");
                    for(String item:List.of("slrforge:sword_blade_pattern","sololeveling:mana_crystal_s")){
                        var actual=NativeForgePowerGameTests.stack(helper,item);
                        customer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,actual);
                        var listing=com.huntersandgates.society.commerce.CommerceService.openFixedPrice(customer,data,commerce,1,3);
                        helper.assertTrue(listing.ok()&&customer.getMainHandItem().isEmpty(),"Real exact donor supply in funded market: "+listing.message());
                    }
                    // A real hidden entity section still owns its UUID, but
                    // must not authorize a remote procurement or create a replacement.
                    sections.updateChunkStatus(workerChunk,Visibility.HIDDEN);
                    helper.assertTrue(sections.isLoaded(actor.getUUID())&&level.getEntity(actor.getUUID())==null,
                        "Hidden native specialist is not a visible purchasing actor");
                    trace.clear();
                    helper.assertTrue(!(Boolean)purchase.invoke(null,server,data,commerce,smith,
                        com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(server,commerce,cycle),cycle,observer)
                        &&smith.marketGold==wallet&&commerce.payments().isEmpty()
                        &&commerce.lot(offered.id()).status==CommerceState.LotStatus.FIXED_PRICE
                        &&trace.contains("worker-not-visible"),
                        "Even with complete supplies, hidden original cannot spend money or transfer stock: "+trace);
                    sections.updateChunkStatus(workerChunk,Visibility.TICKING);
                    helper.assertTrue(level.getEntity(smith.presenceEntityId)==actor
                        &&((Optional<?>)eligible.invoke(null,actor)).filter(smith.hunterId::equals).isPresent(),
                        "Native visibility restores the same qualified worker, never a replacement");
                    trace.clear();
                    helper.assertTrue((Boolean)purchase.invoke(null,server,data,commerce,smith,
                        com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(server,commerce,cycle),cycle,observer),
                        "Assigned native workshop specialist selects an actual complete affordable supply route: "+trace);
                    var purchased=commerce.lot(offered.id());
                    helper.assertTrue(smith.marketGold==wallet-1&&purchased.owner.equals(CommerceState.Owner.hunter(smith.hunterId))
                            &&purchased.status==CommerceState.LotStatus.STORED&&purchased.stockCountry==0
                            &&net.minecraft.world.item.ItemStack.matches(stock,
                                net.minecraft.world.item.ItemStack.parseOptional(level.registryAccess(),purchased.stack))
                            &&commerce.payments().stream().anyMatch(p->p.owner.equals(CommerceState.Owner.player(customer.getUUID()))&&p.amount==1),
                        "One exact local original stack, one real native gold debit, one seller payable");
                    helper.assertTrue(commerce.lots().stream().filter(l->l.status==CommerceState.LotStatus.FIXED_PRICE).count()==2
                            &&NativeForgePowerGameTests.integer(power,"storedMana")==0,
                        "One decision buys only one real lot and never mints or transfers mana");
                }finally{if(old==null)System.clearProperty(key);else System.setProperty(key,old);}
            }
            // A real paid civilian deed change must keep the original idle
            // civic installation, not manufacture a second privately owned pair.
            helper.assertTrue(com.huntersandgates.society.commerce.WorkshopScheduler.mayTransferCityWorkshop(server,facility.id()),
                "An empty loaded original pair has no outstanding physical custody");
            var city=services.cityLife();
            // The real city population contract commissions 12 households in
            // apartments; HOUSE /0 intentionally generates none (only /1 does).
            // Keep this controlled ledger fixture on the ordinary registration
            // boundary, never insert a fabricated Civilian into the saved map.
            helper.assertTrue(city.registerFacility("f/0/0/apartment/0","APARTMENT",0,0,"Controlled civilian residence")
                &&city.households().size()==12&&city.civilians().size()==24,
                "Real city registration funds twelve households and 24 civilian identities");
            var owner=city.civilians().stream().filter(c->c.job()!=com.huntersandgates.citylife.CityLifeState.Job.STUDENT
                &&c.job()!=com.huntersandgates.citylife.CityLifeState.Job.RETIRED).findFirst().orElseThrow(
                    ()->new IllegalStateException("Registered apartment has no employable civilian"));
            long householdCapital=city.totalGold();
            helper.assertTrue(city.employ(owner.id(),facility.id())&&city.spendPublic(0,10_000)
                    &&city.creditCivilian(owner.id(),10_000)&&city.totalGold()==householdCapital,
                "Controlled worker receives transferred existing civic funds through native ledger boundaries");
            var locationField=owner.getClass().getDeclaredField("location");locationField.setAccessible(true);locationField.set(owner,facility.id());
            var routineField=owner.getClass().getDeclaredField("routine");routineField.setAccessible(true);
            routineField.set(owner,com.huntersandgates.citylife.CityLifeState.Routine.WORKING);
            long total=city.totalGold(),version=city.property(facility.id()).version();
            helper.assertTrue(city.tryAcquireBusiness(owner.id(),facility.id())&&city.totalGold()==total
                &&city.property(facility.id()).owner().id().equals(owner.id())&&city.property(facility.id()).version()==version+1,
                "Paid transfer conserves real ledger funds and advances deed identity");
            var commercialBay=((Optional<?>)assigned.invoke(null,actor)).orElseThrow();
            helper.assertTrue(!commercialBay.equals(bay)&&(Boolean)ready.invoke(null,level,commerce,commercialBay)
                &&level.getBlockEntity(station)==anvil&&level.getBlockEntity(pylon)==power,
                "Fresh commercial deed admits the same original pair without replacement");
            bay=commercialBay;
            var recovered=CommerceState.fromTag(commerce.toTag());
            helper.assertTrue(recovered.toTag().equals(commerce.toTag()),"Exact one-time furnishing receipt survives serialization");
            level.setBlock(station,Blocks.AIR.defaultBlockState(),3);
            helper.assertTrue(!(Boolean)ready.invoke(null,level,commerce,bay)&&level.getBlockState(station).isAir(),
                "Removed public equipment cannot be minted again from a completed receipt");
        }finally{
            if(actor!=null)actor.discard();
            if(workerChunk!=null&&originalVisibility!=null)sections.updateChunkStatus(workerChunk,originalVisibility);
            if(smith!=null)data.allHunterProfiles().remove(smith);
            for(var entry:originalBlocks.entrySet())level.setBlock(entry.getKey(),entry.getValue(),3);
            for(var entry:originalProof.entrySet()){
                if(entry.getValue().isPresent())entry.getKey().setData(InfrastructureServer.CHUNK_PROOF,entry.getValue().get());
                else entry.getKey().removeData(InfrastructureServer.CHUNK_PROOF);
                entry.getKey().setUnsaved(true);
            }
            if(oldInfrastructure==null)infra.remove(level);else infra.put(level,oldInfrastructure);
            countryCache.put(server,previousCountry);
            carrier.hg$setServices(previous);carrier.hg$setQuarantinedServices(quarantine);
            data.setDirty();level.getDataStorage().save();
        }
        helper.succeed();
    }
    private NativeSocietyWorkshopCityGameTests(){}
}
