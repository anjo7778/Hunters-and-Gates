package com.huntersandgates.country;

import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.UUID;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.TreeMap;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import com.huntersandgates.country.network.CountryNetwork;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.ProviderStreetLayout;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

/** Pure generation/persistence contracts. Native buildings and traffic require their separate world tests. */
final class CountrySettlementLayoutTest {
    @Test void legacyConstructorsAndOldJsonRetainOriginalFootprints(){
        var config=new CountryConfig(4,4096,3,471170,-150613);
        assertEquals(CountryConfig.SettlementLayout.LEGACY,config.settlementLayout());
        var original=new CountryState(9,config);
        var json=JsonParser.parseString(CountryCodec.write(original)).getAsJsonObject();
        json.getAsJsonObject("config").remove("settlementLayout");
        var restored=CountryCodec.read(json.toString());
        assertEquals(config,restored.config());assertEquals(original.countries(),restored.countries());
        assertEquals(96,restored.countries().getFirst().cities().getFirst().radius());
        assertEquals(64,restored.countries().getFirst().cities().get(1).radius());
    }
    @Test void nativeWorldSelectionKeepsNumericalDraftsAndExplicitModernChoices(){
        var draft=new CountryConfig(4,8192,2,100,-100);
        var modern=draft.forNativeConstruction(true);
        assertEquals(CountryConfig.SettlementLayout.CITIES,modern.settlementLayout());
        assertEquals(4,modern.countryCount());assertEquals(8192,modern.countrySize());assertEquals(2,modern.regionalCities());
        var large=modern.withLayout(CountryConfig.SettlementLayout.LARGE_CITIES);
        assertEquals(large,large.forNativeConstruction(true));
        assertEquals(large.settlementLayout(),large.atOrigin(123,456).settlementLayout());
        assertEquals(draft,large.forNativeConstruction(false));
        assertEquals(512,CountryConfig.defaults().forNativeConstruction(true).cityRadius(true));
        assertEquals(320,CountryConfig.defaults().forNativeConstruction(true).cityRadius(false));
    }
    @Test void boundedLayoutsRemainDeterministicInsideNonoverlappingCountries(){
        for(var layout:CountryConfig.SettlementLayout.values())for(int count:new int[]{1,8,32})
            for(int size:new int[]{1024,4096,65536})for(int cities:new int[]{0,3,8}){
                var config=new CountryConfig(count,size,cities,0,0,layout);
                var generated=CountryModel.generate(91,config);
                assertEquals(generated,CountryModel.generate(91,config));
                for(var country:generated)for(var city:country.cities()){
                    assertTrue(country.bounds().containsFootprint(city.x(),city.z(),city.radius()));
                    assertEquals(config.cityRadius(city.capital()),city.radius());
                }
            }
    }
    @Test void modernSavedSchemaKeepsTheExactLayoutAndOriginalGeometry(){
        var original=new CountrySavedData(new CountryState(91,CountryConfig.defaults().forNativeConstruction(true)));
        var tag=original.save(new CompoundTag(),null);assertEquals(2,tag.getInt("schema"));
        var restored=CountrySavedData.load(tag,null);assertTrue(restored.healthy());
        assertEquals(original.state().config(),restored.state().config());
        assertEquals(original.state().countries(),restored.state().countries());
        var legacy=new CountrySavedData(new CountryState(91,CountryConfig.defaults()));
        assertEquals(1,legacy.save(new CompoundTag(),null).getInt("schema"));
    }
    @Test void modernSchemaCannotSilentlyDropAnExplicitLayout(){
        var data=new CountrySavedData(new CountryState(91,CountryConfig.defaults().forNativeConstruction(true)));
        var tag=data.save(new CompoundTag(),null);
        var json=JsonParser.parseString(new String(tag.getByteArray("state_json"),StandardCharsets.UTF_8)).getAsJsonObject();
        json.getAsJsonObject("config").remove("settlementLayout");tag.putByteArray("state_json",json.toString().getBytes(StandardCharsets.UTF_8));
        var rejected=CountrySavedData.load(tag,null);assertFalse(rejected.healthy());
        assertEquals(tag,rejected.save(new CompoundTag(),null));
    }
    @Test void exactWorldOwnerHandoffPreservesTheChosenSettlementLayout(){
        var config=new CountryConfig(4,8192,3,0,0,CountryConfig.SettlementLayout.LARGE_CITIES);
        var owner=UUID.randomUUID();var world=Path.of("build/owned-layout-handoff").toAbsolutePath();
        try{
            NewWorldCountryHandoff.stage(world,owner,config);
            assertEquals(config,NewWorldCountryHandoff.consume(world,owner).orElseThrow());
            assertTrue(NewWorldCountryHandoff.consume(world,owner).isEmpty());
        }finally{NewWorldCountryHandoff.cancel();}
    }
    @Test void liveCountryReplyRetainsTheSelectedLayout(){
        var config=new CountryConfig(4,8192,3,100,200,CountryConfig.SettlementLayout.LARGE_CITIES);
        var snapshot=new CountryServer.Snapshot(0,false,false,config,List.of(),List.of(),null,-1,0,"Unavailable fixture; codec only");
        var payload=new CountryNetwork.Reply(1,"loaded","Codec fixture",snapshot);
        var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
        try{
            CountryNetwork.Reply.CODEC.encode(buffer,payload);
            var actual=CountryNetwork.Reply.CODEC.decode(buffer);
            assertEquals(config,actual.snapshot().config());assertEquals(0,buffer.readableBytes());
        }finally{buffer.release();}
    }
    @Test void requestedNativeStreetsFitExistingOwnerBounds(){
        for(var config:List.of(CountryConfig.defaults().forNativeConstruction(true),
                new CountryConfig(32,1024,8,0,0,CountryConfig.SettlementLayout.CITIES),
                new CountryConfig(32,65536,8,0,0,CountryConfig.SettlementLayout.LARGE_CITIES))){
            var countries=CountryModel.generate(91,config);
            var survey=CityTerrainSurvey.survey(91,countries,(x,z)->new CityTerrainSurvey.Heights(72,72));
            var geometry=CitySitePlan.of(91,survey.countries());
            var graph=RoadNetworkPlan.create(91,survey.countries(),geometry,survey,ProviderStreetLayout.anchors(geometry,survey));
            assertTrue(graph.nodes().size()<=RoadNetworkPlan.MAX_NODES);
            var streets=ProviderStreetLayout.streets(geometry,survey);
            assertTrue(streets.size()<=RoadConstructionPlan.MAX_RAW_SEGMENTS);
            var vertical=new TreeMap<RoadNetworkPlan.SiteKey,HashSet<Integer>>();var horizontal=new TreeMap<RoadNetworkPlan.SiteKey,HashSet<Integer>>();
            for(var street:streets){
                if(street.first().x()==street.second().x())vertical.computeIfAbsent(street.city(),k->new HashSet<>()).add(street.first().x());
                else horizontal.computeIfAbsent(street.city(),k->new HashSet<>()).add(street.first().z());
            }
            long crossings=vertical.entrySet().stream().mapToLong(e->(long)e.getValue().size()*horizontal.getOrDefault(e.getKey(),new HashSet<>()).size()).sum();
            assertTrue(crossings+streets.size()*2L<RoadConstructionPlan.MAX_POINTS,"Finite requested street grid must leave capacity in the original vertex owner");
        }
    }
}
