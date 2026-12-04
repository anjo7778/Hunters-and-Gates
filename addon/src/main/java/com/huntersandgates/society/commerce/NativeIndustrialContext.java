package com.huntersandgates.society.commerce;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.equipment.EquipmentMarketValue;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.huntersandgates.history.ChronicleCarrier;
import com.huntersandgates.history.ChronicleStorage;
import com.huntersandgates.history.CivicChronicleSource;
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
        return new Quote(key,IndustrialKnowledge.terms(era(data,key),grade,state.productionEvidence(key).orElse(null)));
    }
    static boolean sameWorkshopRegion(MinecraftServer server,SocietyHunterProfile specialist,IndustrialKnowledge.Key key){
        var countries=CountryServer.data(server);
        if(!countries.healthy()||countries.state().seed()!=key.countrySeed())return false;
        var citizen=countries.state().citizen(specialist.hunterId);
        return citizen!=null&&citizen.residence()==key.country()&&key.country()<countries.state().config().countryCount();
    }
    /** Read the configured native SavedData owner. Missing or foreign chronology never supplies an era. */
    static IndustrialKnowledge.Era era(HunterSocietySavedData data,IndustrialKnowledge.Key key){
        if(data==null||key==null||!((Object)data instanceof ChronicleCarrier carrier))
            return IndustrialKnowledge.Era.UNKNOWN;
        var snapshot=carrier.hg$getChronicleSnapshot();
        if(snapshot==null||snapshot.status()!=ChronicleStorage.Status.CONFIGURED)
            return IndustrialKnowledge.Era.UNKNOWN;
        var history=snapshot.chronicle();
        if(history.seed()!=key.countrySeed())return IndustrialKnowledge.Era.UNKNOWN;
        var region=CivicChronicleSource.countryRegion(key.countrySeed(),key.country());
        if(!history.containsRegion(region))return IndustrialKnowledge.Era.UNKNOWN;
        return switch(history.recognizedEra(region)){
            case FIRST_AWAKENING -> IndustrialKnowledge.Era.FIRST_AWAKENING;
            case DEVELOPING -> IndustrialKnowledge.Era.DEVELOPING;
            case ESTABLISHED -> IndustrialKnowledge.Era.ESTABLISHED;
            case VETERAN -> IndustrialKnowledge.Era.VETERAN;
        };
    }
    private NativeIndustrialContext(){}
}
