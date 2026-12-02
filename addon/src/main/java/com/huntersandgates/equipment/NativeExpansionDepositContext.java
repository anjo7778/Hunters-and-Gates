package com.huntersandgates.equipment;

import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.dungeon.data.DungeonDataManager;
import net.solocraft.entity.DatapackGateEntity;

/**
 * Exact optional-Expansion eligibility contract, not a placement hook.
 * Native SLR's S carrier, a difficulty level, or a raw saved numeric rank
 * alone must never authorize upper-rank ore. The authoritative Expansion
 * gate rank and loaded content entry must agree with a reviewed pilot.
 */
public final class NativeExpansionDepositContext {
    public record Pilot(ResourceLocation dungeon,String rank,int threat){}
    public record Binding(UUID gateId,Pilot pilot,ResourceKey<Level> destination){}
    private static final List<Pilot> PILOTS=List.of(
        new Pilot(ResourceLocation.parse("slrdungeons:demon_kingdoms_deep"),"SS",7),
        new Pilot(ResourceLocation.parse("slrdungeons:kamishs_ember"),"NATIONAL",8),
        new Pilot(ResourceLocation.parse("slrdungeons:the_absolute_being"),"GOD",9)
    );
    private static final ResourceKey<Level> CARRIER=ResourceKey.create(Registries.DIMENSION,
        ResourceLocation.parse("sololeveling:dungeon_dimension_s"));
    public static List<Pilot> pilots(){return PILOTS;}
    public static Optional<Pilot> pilot(ResourceLocation dungeon){
        return PILOTS.stream().filter(p->p.dungeon().equals(dungeon)).findFirst();
    }

    private record Api(Method gateRank,Method dungeon,Method entryRank,Method entryId,Method redGate,
                       Method numeric,Method beyond,Method carrier,Method dimension){
        static Api load()throws ReflectiveOperationException{
            var rank=Class.forName("fr.saruki.slrdungeons.api.DungeonRank");
            var access=Class.forName("fr.saruki.slrdungeons.dungeon.access.GateAccessHandler");
            var index=Class.forName("fr.saruki.slrdungeons.dungeon.definition.ContentIndex");
            var entry=Class.forName("fr.saruki.slrdungeons.dungeon.definition.DungeonEntry");
            var compat=Class.forName("fr.saruki.slrdungeons.compat.solocraft.SoloCraftCompat");
            return new Api(access.getMethod("gateRank",Entity.class),index.getMethod("dungeon",String.class),
                entry.getMethod("rank"),entry.getMethod("id"),entry.getMethod("redGate"),rank.getMethod("numeric"),
                rank.getMethod("beyondSoloCraft"),compat.getMethod("toSoloCraftRank",rank),
                compat.getMethod("dungeonDimensionPath",rank));
        }
    }
    // Lazy, optional dependency resolution. A missing/incompatible API fails
    // closed without making optional Expansion a required production class.
    private static final class Lazy {
        static final Optional<Api> API=load();
        private static Optional<Api> load(){
            try{return Optional.of(Api.load());}
            catch(ReflectiveOperationException|LinkageError|RuntimeException e){return Optional.empty();}
        }
    }

    /**
     * Read-only identity and donor routing declaration. A declaration is not
     * placement eligibility: a dedicated test server may not load that level.
     */
    public static Optional<Binding> identify(DatapackGateEntity gate){
        if(gate==null||gate.isRemoved()||!(gate.level() instanceof ServerLevel source)
            ||!source.getServer().isSameThread()||!ModList.get().isLoaded("slrdungeons"))return Optional.empty();
        var dungeon=DatapackDungeonGateHandler.binding(gate).orElse(null);
        var pilot=pilot(dungeon).orElse(null);
        if(pilot==null||DatapackDungeonGateHandler.rank(gate).orElse(null)!=ProceduralDungeonRank.S)return Optional.empty();
        var definition=DungeonDataManager.snapshot().dungeon(dungeon).orElse(null);
        if(definition==null||!definition.allowedRanks().equals(Set.of(ProceduralDungeonRank.S)))return Optional.empty();
        var api=Lazy.API.orElse(null);
        if(api==null)return Optional.empty();
        try{
            var entry=((Optional<?>)api.dungeon.invoke(null,dungeon.getPath())).orElse(null);
            if(entry==null||!dungeon.getPath().equals(api.entryId.invoke(entry))
                &&!dungeon.toString().equals(api.entryId.invoke(entry))||(Boolean)api.redGate.invoke(entry))
                return Optional.empty();
            var rank=api.entryRank.invoke(entry);
            var actual=((Optional<?>)api.gateRank.invoke(null,gate)).orElse(null);
            if(rank==null||actual!=rank||!(rank instanceof Enum<?> symbol)||!symbol.name().equals(pilot.rank())
                ||((Number)api.numeric.invoke(rank)).intValue()!=pilot.threat()
                ||!(Boolean)api.beyond.invoke(rank)||api.carrier.invoke(null,rank)!=ProceduralDungeonRank.S)
                return Optional.empty();
            var dimension=(String)api.dimension.invoke(null,rank);
            if(!CARRIER.location().getPath().equals(dimension)&&!CARRIER.location().toString().equals(dimension))
                return Optional.empty();
            return Optional.of(new Binding(gate.getUUID(),pilot,CARRIER));
        }catch(ReflectiveOperationException|LinkageError|RuntimeException failure){return Optional.empty();}
    }
    /**
     * Require the real destination to exist on this same server in addition
     * to identity. Do not load a missing level, fabricate a dimension or
     * let a valid rank alone authorize placement.
     */
    public static Optional<Binding> resolve(DatapackGateEntity gate){
        var identity=identify(gate);
        if(identity.isEmpty()||!(gate.level() instanceof ServerLevel source))return Optional.empty();
        return identity.filter(binding->source.getServer().getLevel(binding.destination())!=null);
    }
    private NativeExpansionDepositContext(){}
}
