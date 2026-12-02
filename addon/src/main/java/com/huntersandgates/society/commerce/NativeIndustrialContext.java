package com.huntersandgates.society.commerce;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.equipment.EquipmentMarketValue;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

/** Actual region/recipe evidence. The history owner, when present, supplies read-only era context. */
final class NativeIndustrialContext {
    record Quote(IndustrialKnowledge.Key key,IndustrialKnowledge.Terms terms){}
    private static IndustrialKnowledge.Key key(MinecraftServer server,SocietyHunterProfile specialist,
                                               ResourceLocation recipe,ItemStack result){
        if(specialist==null||recipe==null||result.isEmpty()||!server.isSameThread())return null;
        var reviewed=EquipmentMarketValue.profile(result).orElse(null);
        if(reviewed==null||reviewed.unique()||reviewed.discoveryOnly())return null;
        var countries=CountryServer.data(server);
        if(!countries.healthy())return null;
        var citizen=countries.state().citizen(specialist.hunterId);
        if(citizen==null||citizen.residence()<0||citizen.residence()>=countries.state().config().countryCount())return null;
        return new IndustrialKnowledge.Key(countries.state().seed(),citizen.residence(),recipe.toString(),
            BuiltInRegistries.ITEM.getKey(result.getItem()).toString());
    }
    static Quote quote(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                       SocietyHunterProfile specialist,ResourceLocation recipe,ItemStack result){
        var key=key(server,specialist,recipe,result);
        if(key==null)return new Quote(null,new IndustrialKnowledge.Terms(IndustrialKnowledge.Status.UNOBSERVED,0));
        var grade=EquipmentMarketValue.profile(result).orElseThrow().grade();
        return new Quote(key,IndustrialKnowledge.terms(HistoryReader.era(data,key),grade,state.productionEvidence(key).orElse(null)));
    }
    static boolean sameWorkshopRegion(MinecraftServer server,SocietyHunterProfile specialist,IndustrialKnowledge.Key key){
        var countries=CountryServer.data(server);
        if(!countries.healthy()||countries.state().seed()!=key.countrySeed())return false;
        var citizen=countries.state().citizen(specialist.hunterId);
        return citizen!=null&&citizen.residence()==key.country()&&key.country()<countries.state().config().countryCount();
    }
    /** Temporary optional cross-branch adapter; never guesses an era from calendar age or absent metadata. */
    private static final class HistoryReader{
        private record Api(Class<?> carrier,java.lang.reflect.Method snapshot,java.lang.reflect.Method status,
                           java.lang.reflect.Method chronicle,java.lang.reflect.Method region,
                           java.lang.reflect.Method contains,java.lang.reflect.Method era){}
        private static final Api API=resolve();
        private static Api resolve(){
            try{
                var carrier=Class.forName("com.huntersandgates.history.ChronicleCarrier",false,NativeIndustrialContext.class.getClassLoader());
                var snapshot=carrier.getMethod("hg$getChronicleSnapshot");
                var snapshotType=snapshot.getReturnType();
                var chronicle=snapshotType.getMethod("chronicle");
                var history=chronicle.getReturnType();
                var civic=Class.forName("com.huntersandgates.history.CivicChronicleSource",false,carrier.getClassLoader());
                return new Api(carrier,snapshot,snapshotType.getMethod("status"),chronicle,
                    civic.getMethod("countryRegion",long.class,int.class),history.getMethod("containsRegion",UUID.class),
                    history.getMethod("recognizedEra",UUID.class));
            }catch(ReflectiveOperationException|LinkageError|RuntimeException missing){return null;}
        }
        static IndustrialKnowledge.Era era(HunterSocietySavedData data,IndustrialKnowledge.Key key){
            if(API==null||!API.carrier.isInstance(data))return IndustrialKnowledge.Era.UNKNOWN;
            try{
                var snapshot=API.snapshot.invoke(data);
                var status=API.status.invoke(snapshot);
                if(!(status instanceof Enum<?> e)||!e.name().equals("CONFIGURED"))return IndustrialKnowledge.Era.UNKNOWN;
                var chronicle=API.chronicle.invoke(snapshot);
                var region=API.region.invoke(null,key.countrySeed(),key.country());
                if(!Boolean.TRUE.equals(API.contains.invoke(chronicle,region)))return IndustrialKnowledge.Era.UNKNOWN;
                var era=API.era.invoke(chronicle,region);
                return era instanceof Enum<?> value?IndustrialKnowledge.Era.valueOf(value.name()):IndustrialKnowledge.Era.UNKNOWN;
            }catch(ReflectiveOperationException|LinkageError|RuntimeException invalid){return IndustrialKnowledge.Era.UNKNOWN;}
        }
    }
    private NativeIndustrialContext(){}
}
