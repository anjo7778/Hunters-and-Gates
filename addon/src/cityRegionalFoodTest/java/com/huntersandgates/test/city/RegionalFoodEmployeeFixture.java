package com.huntersandgates.test.city;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.society.SocietyServices;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;

/** Declared initial employment fixture in the ORIGINAL CityLife owner.
 * Native storefront registration does not claim or convert CityWorld's own
 * shopkeepers and does not generate CityLife households. This probe therefore
 * qualifies an existing employee, not generated native city population.
 * After setup, only the original runtime creates the body and pays the wage. */
public final class RegionalFoodEmployeeFixture {
    private RegionalFoodEmployeeFixture(){}

    public static UUID declareInitialEmployee(ServerLevel level,InfrastructurePlan.Facility store){
        if(!level.getServer().isSameThread())throw new IllegalStateException("Fixture setup requires the native server thread");
        var city=CityLifeService.state(level.getServer());
        if(city==null||city.business(store.id())==null||!city.civilians().isEmpty())
            throw new IllegalStateException("Declared employee setup requires the original fresh storefront owner");
        long money=city.totalGold(),capital=city.initialCapital();
        String home="regional-acceptance/declared-house/1";
        if(!city.registerFacility(home,"HOUSE",store.countryId(),store.cityId(),"Declared employee fixture household"))
            throw new IllegalStateException("Original CityLife household fixture was not registered");
        var employee=city.civilians().stream().filter(c->c.home().equals(home)&&c.job()!=CityLifeState.Job.STUDENT)
                .sorted(Comparator.comparing(CityLifeState.Civilian::id)).findFirst().orElseThrow();
        if(!city.employ(employee.id(),store.id())||city.totalGold()!=money||city.initialCapital()!=capital)
            throw new IllegalStateException("Original household/employment setup changed conserved city capital");
        // This is the declared initial workplace before any freight exists.
        // It is not a journey arrival or a receiver handoff.
        initial(employee,"location",store.id());
        initial(employee,"position",new CityLifeState.Position(store.entrance().getX(),store.entrance().getY(),store.entrance().getZ()));
        initial(employee,"routine",CityLifeState.Routine.WORKING);initial(employee,"lastRoutineSlot",-1L);
        SocietyServices.changed(level.getServer());return employee.id();
    }
    private static void initial(CityLifeState.Civilian employee,String name,Object value){
        try{var field=CityLifeState.Civilian.class.getDeclaredField(name);field.setAccessible(true);field.set(employee,value);}
        catch(ReflectiveOperationException unavailable){throw new IllegalStateException("Original declared employee fixture field is unavailable: "+name,unavailable);}
    }
}
