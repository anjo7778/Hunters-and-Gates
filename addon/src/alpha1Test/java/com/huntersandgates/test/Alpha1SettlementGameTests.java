package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.AwakeningSettlementPolicy;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.ModernWorldSavedData;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native codecs and the selected production owners; terrain below is an explicit geometry fixture. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class Alpha1SettlementGameTests {
    private Alpha1SettlementGameTests() {}
    private static InfrastructurePlan plan(long seed,int regional,boolean awakening){
        var countries=CountryModel.generate(seed,new CountryConfig(1,AwakeningSettlementPolicy.COUNTRY_SIZE,regional));
        var terrain=CityTerrainSurvey.survey(seed,countries,(x,z)->new CityTerrainSurvey.Heights(72,72));
        var sites=CitySitePlan.of(seed,terrain.countries());
        var roads=RoadNetworkPlan.create(seed,terrain.countries(),sites,terrain);
        return awakening?InfrastructurePlan.createAwakening(seed,terrain.countries(),sites,terrain,roads)
                :InfrastructurePlan.create(seed,terrain.countries(),sites,terrain,roads);
    }

    @GameTest(template="empty",batch="alpha1_settlement",timeoutTicks=200)
    public static void twoLimitedSettlementsRetainRealServiceRoomsAndStableIdentity(GameTestHelper helper){
        for(long seed:new long[]{3,9,23}){
            var planned=plan(seed,1,true);
            helper.assertTrue(planned.facilities().size()==24&&planned.omissions().isEmpty(),
                    "Two admitted settlements contain exactly their selected original facilities");
            helper.assertTrue(planned.coasts().isEmpty()&&planned.islands().isEmpty()&&!planned.nativePlan(),
                    "Awakening never admits coast, island or parking infrastructure");
            for(var f:planned.facilities()){
                helper.assertTrue(AwakeningSettlementPolicy.permits(f.kind())&&!f.rooms().isEmpty()
                        &&AwakeningSettlementPolicy.TEMPLATE_ID.equals(f.templateId()),
                        "Every selected service retains its real reserved rooms: "+f.id());
                helper.assertTrue(f.footprint().contains(f.entrance().getX(),f.entrance().getZ())
                        &&f.footprint().contains(f.terminal().getX(),f.terminal().getZ())&&!f.entrance().equals(f.terminal()),
                        "Every original facility has separate reachable service and doorway anchors");
            }
            helper.assertTrue(planned.fingerprint().equals(plan(seed,1,true).fingerprint()),
                    "The same admitted terrain cannot move a saved settlement or its native hub owner");
        }
        refuse(helper,()->plan(9,0,true));
        helper.succeed();
    }

    @GameTest(template="empty",batch="alpha1_settlement",timeoutTicks=200)
    public static void completionAndOriginalWaystoneBindingSurviveNativeCodecAndRejectForeignPayloads(GameTestHelper helper){
        var registries=helper.getLevel().registryAccess();var planned=plan(9,1,true);
        var saved=InfrastructureSavedData.createAwakening(planned);
        var hubs=planned.facilities().stream().filter(f->f.kind()==FacilityKind.ASSOCIATION).toList();
        var first=hubs.getFirst();var second=hubs.getLast();UUID stone=UUID.randomUUID();
        helper.assertTrue(!saved.ready(first.id()),"A reserved Association cannot advertise readiness before native construction receipts");
        var box=first.footprint();
        for(int z=Math.floorDiv(box.minZ(),16);z<=Math.floorDiv(box.maxZ(),16);z++)
            for(int x=Math.floorDiv(box.minX(),16);x<=Math.floorDiv(box.maxX(),16);x++)saved.markComplete(x,z);
        helper.assertTrue(saved.ready(first.id())&&!saved.ready(second.id()),"Completion is exact to the original reserved footprint");
        helper.assertTrue(saved.bindWaystone(first.id(),stone)&&!saved.bindWaystone(first.id(),stone),
                "An original native UUID can bind once and reconcile idempotently");
        refuse(helper,()->saved.bindWaystone(first.id(),UUID.randomUUID()));
        refuse(helper,()->saved.bindWaystone(second.id(),stone));
        refuse(helper,()->saved.bindWaystone(planned.facilities().stream().filter(f->f.kind()==FacilityKind.SHOP).findFirst().orElseThrow().id(),UUID.randomUUID()));
        var original=saved.save(new CompoundTag(),registries);
        var loaded=InfrastructureSavedData.load(original,registries);
        helper.assertTrue(original.getInt("schema")==4&&loaded.awakening()&&loaded.ready(first.id())
                &&!loaded.ready(second.id())&&loaded.waystone(first.id()).orElseThrow().equals(stone)
                &&original.equals(loaded.save(new CompoundTag(),registries)),
                "Alpha 1 retains exact geometry, construction proof and native hub identity across native save/load");
        for(String fault:List.of("policy","duplicate","foreign","future")){
            var bad=original.copy();
            if(fault.equals("policy"))bad.putString("policy","unreviewed");
            else if(fault.equals("duplicate"))bad.getList("waystones",Tag.TAG_COMPOUND).add(bad.getList("waystones",Tag.TAG_COMPOUND).getCompound(0).copy());
            else if(fault.equals("foreign"))bad.getList("waystones",Tag.TAG_COMPOUND).getCompound(0).putString("facility","f/0/0/shop/0");
            else bad.putString("future","preserve exactly");
            var retained=InfrastructureSavedData.load(bad,registries);
            helper.assertTrue(!retained.healthy()&&bad.equals(retained.save(new CompoundTag(),registries)),
                    "Foreign or unknown settlement data must be retained and paused: "+fault);
        }
        var legacy=InfrastructureSavedData.create(plan(9,1,false)).save(new CompoundTag(),registries);
        var legacyLoaded=InfrastructureSavedData.load(legacy,registries);
        helper.assertTrue(legacy.getInt("schema")==2&&legacyLoaded.healthy()&&!legacyLoaded.awakening()
                &&legacy.equals(legacyLoaded.save(new CompoundTag(),registries)),"Legacy generated geometry retains its original codec and policy");
        var downgraded=original.copy();downgraded.putInt("schema",2);downgraded.remove("policy");downgraded.remove("waystones");
        var rejected=InfrastructureSavedData.load(downgraded,registries);
        helper.assertTrue(!rejected.healthy()&&downgraded.equals(rejected.save(new CompoundTag(),registries)),
                "The evaluator-bearing Alpha template cannot be interpreted as the legacy generation policy");
        helper.succeed();
    }

    @GameTest(template="empty",batch="alpha1_settlement",timeoutTicks=100)
    public static void activationBindsExistingCityAndRoadOwnersWithoutInventingRailProof(GameTestHelper helper){
        var registries=helper.getLevel().registryAccess();String a="a".repeat(64),b="b".repeat(64),c="c".repeat(64),d="d".repeat(64);
        var original=ModernWorldSavedData.createAwakening(a,b,c,d).save(new CompoundTag(),registries);
        var loaded=ModernWorldSavedData.load(original,registries);
        helper.assertTrue(loaded.awakening()&&loaded.matches(a,b,c,d,"")&&loaded.usesCanonicalFeatures()
                &&loaded.usesCanonicalFeatureLight()&&original.equals(loaded.save(new CompoundTag(),registries)),
                "The native Alpha 1 envelope binds four real owners and their existing generation ordering");
        for(String fault:List.of("rail","enabled","policy","roads")){
            var bad=original.copy();
            if(fault.equals("enabled"))bad.putBoolean("enabled",false);
            else bad.putString(fault,fault.equals("rail")?a:"unreviewed");
            var retained=ModernWorldSavedData.load(bad,registries);
            helper.assertTrue(!retained.healthy()&&bad.equals(retained.save(new CompoundTag(),registries)),
                    "An unbound owner or forged rail component cannot activate: "+fault);
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="alpha1_settlement",timeoutTicks=200)
    public static void selectedServicesUseOneFiniteTreasuryAndPaidRestockAcrossReopen(GameTestHelper helper){
        var planned=plan(9,1,true);var state=new CityLifeState();state.bind(planned.fingerprint());
        for(var f:planned.facilities())state.registerFacility(f.id(),f.kind().name(),f.countryId(),f.cityId(),f.id());
        long total=state.totalGold();
        helper.assertTrue(total==1_000_000&&state.initialCapital()==total&&state.properties().size()==24,
                "Two towns share their one existing national founding treasury and native deeds");
        helper.assertTrue(state.parcels().isEmpty()&&state.repairs().isEmpty(),"No freight or reconstruction receipt supplies the initial economy");
        for(var f:planned.facilities())if(f.kind()==FacilityKind.WORKSHOP){
            var business=state.business(f.id());long cash=business.cash(),treasury=state.publicBalance(f.countryId());
            helper.assertTrue(business.stock().get(CityLifeState.Good.IRON_INGOT)==0&&state.restock(f.id(),7),
                    "A selected workshop must buy its finite initial materials from the native supplier");
            long cost=8*(CityLifeState.Good.IRON_INGOT.supplierPrice()+CityLifeState.Good.STICK.supplierPrice());
            helper.assertTrue(business.cash()==cash-cost&&state.publicBalance(f.countryId())==treasury+cost
                    &&business.stock().get(CityLifeState.Good.IRON_INGOT)==8&&!state.restock(f.id(),7),
                    "Restock transfers exact existing funds and supplies only one bounded cycle");
        }
        var json=CityLifeCodec.encode(state);var reopened=CityLifeCodec.decode(json);
        for(var f:planned.facilities()){
            helper.assertTrue(!reopened.registerFacility(f.id(),f.kind().name(),f.countryId(),f.cityId(),f.id()),
                    "Reopening an admitted settlement cannot reseed people, stock or money");
            if(f.kind()==FacilityKind.WORKSHOP)helper.assertTrue(!reopened.restock(f.id(),7),"Paid supply cannot replay after save/load");
        }
        helper.assertTrue(reopened.totalGold()==total&&json.equals(CityLifeCodec.encode(reopened)),
                "Original civilian, deed, shop and treasury records remain authoritative across reopen");
        helper.succeed();
    }

    private static void refuse(GameTestHelper helper,Runnable action){
        boolean refused=false;try{action.run();}catch(IllegalArgumentException|IllegalStateException expected){refused=true;}
        helper.assertTrue(refused,"An unsupported settlement or identity replacement was accepted");
    }
}
