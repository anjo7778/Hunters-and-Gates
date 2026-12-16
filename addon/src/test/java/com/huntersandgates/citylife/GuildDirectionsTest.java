package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.ui.ImportedDeskRouting.RoadOffice;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.ImportedPremises.Site;
import com.huntersandgates.citylife.ImportedPremises.Step;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GuildDirectionsTest implements ImportedPremises.Survey {
    final Position street=cell(0), door=cell(1), lobby=cell(2), members=cell(3), terminal=cell(4);
    final Site site=new Site("tower","hq",FacilityKind.GUILD_HQ,"Guild Hall",door,
            List.of(street,door,lobby,members,terminal));
    final Map<Position,Step> cells=new HashMap<>(Map.of(street,Step.SIDEWALK,door,Step.DOOR,
            lobby,Step.FLOOR,members,Step.DOOR,terminal,Step.FLOOR));
    final String plan="d".repeat(64);
    final UUID actor=UUID.randomUUID(), installation=UUID.randomUUID();
    CityLifeState city=new CityLifeState();

    GuildDirectionsTest(){
        city.bind(plan);
        city.registerFacility("hq","GUILD_HQ",0,0,"Guild Hall");
    }
    static Position cell(int z){return new Position(1,69,z);}
    public Step step(Position p){return cells.get(p);}
    public boolean usable(Site s){return true;}

    @Test void nonmemberDirectionsStopAtTheExteriorDoorEvenWithAPrivateDesk(){
        assertTrue(city.property("hq").guests().isEmpty());
        assertNotNull(read(actor,installation));
        var path=ImportedGuild.publicEntrance(site,3,this).orElseThrow();
        assertEquals(List.of(street,door),path);
        assertThrows(UnsupportedOperationException.class,()->path.add(lobby));
        cells.put(members,Step.FLOOR);
        assertTrue(ImportedGuild.publicEntrance(site,3,this).isEmpty());
        assertEquals(path,ImportedGuild.publicEntrance(site,site.route().size(),this).orElseThrow());
    }
    @Test void missingReceptionOrEitherDoorRefusesThePublicEndpoint(){
        assertTrue(ImportedGuild.publicEntrance(site,2,this).isEmpty());
        for(var p:List.of(door,lobby,members)){
            var before=cells.put(p,Step.BLOCKED);
            assertTrue(ImportedGuild.publicEntrance(site,3,this).isEmpty());
            cells.put(p,before);
        }
        cells.put(lobby,Step.DOOR);
        assertTrue(ImportedGuild.publicEntrance(site,3,this).isEmpty());
    }
    @Test void theCompleteSurveyStillGovernsThePublicSegment(){
        var index = new ImportedPremises(plan,"hg:fixture","central",0,0,List.of(site));
        assertTrue(index.institutionApproach(site,this,FacilityKind.GUILD_HQ,0,0));
        assertFalse(index.institutionApproach(site,this,FacilityKind.GUILD_HQ,0,1));
        assertFalse(index.institutionApproach(site,this,FacilityKind.ASSOCIATION,0,0));
        for (var p:site.route()){
            var previous=cells.put(p,Step.BLOCKED);
            assertFalse(index.institutionApproach(site,this,FacilityKind.GUILD_HQ,0,0));
            cells.put(p,previous);
        }
        assertTrue(index.institutionApproach(site,this,FacilityKind.GUILD_HQ,0,0));
    }
    private RoadOffice read(UUID viewer, UUID installed){
        var visit=InstitutionVisit.current(city,plan,"hq",FacilityKind.GUILD_HQ,0,0,viewer,12);
        return visit==null?null:new RoadOffice("hq",plan,installed,visit);
    }
    @Test void leaseCannotCrossViewerReinstallTitleChangeOrRestart(){
        var saved=read(actor,installation);
        assertTrue(saved.matches(read(actor,installation)));
        assertFalse(saved.matches(null));
        assertFalse(saved.matches(new RoadOffice("hq",plan,null,null)));
        assertFalse(saved.matches(read(UUID.randomUUID(),installation)));
        assertFalse(saved.matches(read(actor,UUID.randomUUID())));
        city.property("hq").version++;
        assertFalse(saved.matches(read(actor,installation)));
        var fresh=read(actor,installation);
        city=CityLifeCodec.decode(CityLifeCodec.encode(city));
        assertFalse(fresh.matches(read(actor,installation)));
        assertTrue(read(actor,installation).matches(read(actor,installation)));
    }
    @Test void lockListingAndOngoingRepairsInvalidateDirections(){
        var deed=city.property("hq");
        var original=read(actor,installation);
        deed.locked=true;
        assertFalse(original.matches(read(actor,installation)));
        deed.locked=false;
        deed.listed=true;
        assertNull(read(actor,installation));
        deed.listed=false;
        var job=new CityLifeState.RepairJob(UUID.randomUUID(),"hq",List.of(
                new CityLifeState.RepairBlock(door,"minecraft:stone",Map.of())),9);
        city.repairs.put(job.id(),job);
        assertNull(read(actor,installation));
        job.cursor=1;
        var fresh=read(actor,installation);
        assertNotNull(fresh);
        assertFalse(original.matches(fresh),"Another inspection must retire the previous road quote");
        assertTrue(fresh.matches(read(actor,installation)));
        city.repairs.clear();
        assertTrue(fresh.matches(read(actor,installation)),"Routine cleanup must keep the current route");
    }
}
