package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.ImportedPremises.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.citylife.ImportedPremisesTest.*;

class HunterRouteTest {
    private static Position p(int x,int y) { return new Position(x,y,0); }

    @Test void matchingParallelTreadsAreReversibleWithoutAllowingSideEntryFromFlatGround() {
        var east=p(2,69);
        var west=p(1,69);
        assertTrue(Step.UP_NORTH.connects(east,Step.UP_NORTH,west));
        assertTrue(Step.UP_NORTH.connects(west,Step.UP_NORTH,east));
        for (var other : List.of(Step.UP_SOUTH,Step.UP_EAST,Step.FLOOR,Step.LOWER_FLOOR)) {
            assertFalse(Step.UP_NORTH.connects(east,other,west));
            assertFalse(other.connects(west,Step.UP_NORTH,east));
        }
        assertFalse(Step.UP_NORTH.connects(east,Step.UP_NORTH,p(1,68)));
    }

    @Test void oneMissingRungOrLandingClosesTheRouteWithoutChangingTheDeed() {
        var start=p(2,70);
        var middle=p(2,71);
        var top=p(2,73);
        var exit=p(1,73);
        var site=new Site("elm","1",FacilityKind.HOTEL,"Short stay",DOOR,
                List.of(WALK,DOOR,END,start,middle,p(2,72),top,exit));
        var index=district(site);
        var live=new HashMap<Position,Step>();
        for (var cell:site.route()) {
            var step=cell.x()==2 ? Step.LADDER : OPEN.step(cell);
            live.put(cell,step);
        }
        var survey=new Survey() {
            public Step step(Position cell) { return live.get(cell); }
            public boolean usable(Site s) { return true; }
        };
        var state=state();
        assertTrue(index.commission(state,ID,survey));
        var deed=state.property(ID);
        for (var blocked:List.of(start,middle,p(2,72),top,exit)) {
            var step=live.put(blocked,Step.BLOCKED);
            assertFalse(index.ready(state,ID,survey));
            assertSame(deed,state.property(ID));
            live.put(blocked,step);
        }
        live.put(middle,Step.FLOOR);
        assertFalse(index.ready(state,ID,survey));
        assertThrows(IllegalArgumentException.class,()->new Site("elm","1",FacilityKind.HOTEL,
                "Gap",DOOR,List.of(WALK,DOOR,END,start,top,exit)));
    }

    @Test void climbEvidenceCannotBeSubstitutedWithStackedFlatFloors() {
        var route=List.of(WALK,DOOR,END,p(2,70),p(2,71),p(2,72),p(2,73),p(1,73),p(0,73),p(-1,73));
        var site=new Site("elm","1",FacilityKind.HOTEL,"Short stay",DOOR,route);
        var room=new ImportedRoom(p(-4,73),new Position(-1,75,2),p(0,73),p(-2,73),p(-3,73));
        var columns=new HashMap<Position,PremisesProof.Column>();
        String rung="minecraft:ladder[facing=west,waterlogged=false]";
        for (var cell:route) columns.put(cell,new PremisesProof.Column(cell.x()==2 && cell.y()>70 ? rung : "stone",
                cell.x()==2 ? rung : "air",cell.equals(WALK),false));
        // Use three blocks of separation for the stacked walkway, including headroom.
        assertDoesNotThrow(()->new PremisesProof(district(site),columns,Map.of(site,room),Map.of()));
        columns.put(p(2,71),new PremisesProof.Column("stone","air",false,false));
        assertThrows(IllegalArgumentException.class,()->new PremisesProof(district(site),columns,
                Map.of(site,room),Map.of()));
    }
}
