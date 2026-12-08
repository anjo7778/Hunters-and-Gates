package com.huntersandgates.food;

import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.fml.ModList;

/** Explicit one-way enrollment of existing retail and food owners. Inspection
 * never creates owners, requests chunks, changes stock or reserves a shipment. */
public final class NativeCitySupplyEnrollment {
    private NativeCitySupplyEnrollment(){}
    public record Result(boolean ok,String message){}
    private record Context(FoodSavedData food,SavedData society,CityLifeState city,
                           NativeCitySupplyScheduler.LocalRoute route,boolean enrolled){}

    public static boolean authorized(CommandSourceStack source){
        return source!=null&&(source.getServer().isDedicatedServer()?source.hasPermission(4)
                :source.getEntity() instanceof ServerPlayer player&&CountryServer.canEdit(player));
    }
    static java.util.List<String> shops(CommandSourceStack source){
        if(!authorized(source)||!ModList.get().isLoaded("hunter_society"))return java.util.List.of();
        return SocietyServices.publishedCityState(source.getServer()).map(city->city.properties().stream()
                .filter(p->java.util.Set.of("SHOP","SUPERMARKET","RESTAURANT").contains(p.kind()))
                .map(CityLifeState.Property::id).sorted().toList()).orElse(java.util.List.of());
    }
    static java.util.List<String> suppliers(CommandSourceStack source){
        if(!authorized(source))return java.util.List.of();
        var food=FoodRuntime.existingData(source.getServer());
        return food==null||!food.healthy()?java.util.List.of():food.economy().businesses().stream()
                .filter(b->b.kind()==com.huntersandgates.food.economy.FoodEconomy.BusinessKind.WAREHOUSE
                        ||b.kind()==com.huntersandgates.food.economy.FoodEconomy.BusinessKind.AGRICULTURAL_CENTER)
                .map(com.huntersandgates.food.economy.FoodEconomy.BusinessView::id).sorted().toList();
    }
    private static Context context(CommandSourceStack source,String destination,String supplier){
        if(!authorized(source))throw new IllegalStateException("Only the world owner or a dedicated permission-4 operator may inspect or enroll city food supply.");
        CountryServer.requireThread(source.getServer());
        if(!ModList.get().isLoaded("hunter_society")||!source.getLevel().dimension().equals(Level.OVERWORLD))
            throw new IllegalStateException("City food supply requires the original Society owner in the Overworld.");
        var food=FoodRuntime.existingData(source.getServer());
        var society=SocietyServices.publishedNativeOwner(source.getServer()).orElse(null);
        var city=SocietyServices.publishedCityState(source.getServer()).orElse(null);
        if(food==null||!food.healthy()||society==null||city==null)
            throw new IllegalStateException("Existing healthy Food and published CityLife owners are required; no owner was created.");
        if(!city.mayBindFiniteFoodSupplier(destination,supplier))
            throw new IllegalStateException("The registered shop cannot enroll this supplier: check its existing binding, deed, repair status and retail kind. Supplier changes are not supported.");
        var route=NativeCitySupplyScheduler.candidateRoute(source.getLevel(),food,city,destination,supplier);
        if(route==null)throw new IllegalStateException("No exact commissioned warehouse/agricultural source and registered retail doorway mapping more than 3 and at most 24 blocks apart. Generated CityWorld storefronts are not commissioned by this command.");
        return new Context(food,society,city,route,city.hasFiniteFoodSupplier(destination,supplier));
    }
    public static Result inspect(CommandSourceStack source,String destination,String supplier){
        try{
            var c=context(source,destination,supplier);
            boolean operational=c.route.operational(source.getLevel(),c.food,c.city);
            return new Result(true,"Shop "+destination+"; supplier "+supplier+"; dock "+c.route.site().loadingDock()
                    +"; doorway "+c.route.destination()+"; enrolled="+c.enrolled
                    +"; pilot="+NativeCitySupplyScheduler.enabled(c.food)+"; food="+c.food.settings().enabled()
                    +"; endpointsReady="+operational+". Enrollment preserves stock and money and permanently disables abstract food replenishment for this shop. Delivery still requires a paid available driver and a navigable loaded route.");
        }catch(IllegalArgumentException|IllegalStateException unavailable){return new Result(false,unavailable.getMessage());}
    }
    public static Result enroll(CommandSourceStack source,String destination,String supplier){
        try{
            var c=context(source,destination,supplier);
            return commit(source.getLevel(),c,destination,supplier,false);
        }catch(IllegalArgumentException|IllegalStateException unavailable){return new Result(false,unavailable.getMessage());}
    }

    /** Internal policy path, never an impersonated operator command. Exact live
     * owners and independently saved policy are checked before the transition. */
    static Result enrollAutomatic(net.minecraft.server.level.ServerLevel level,FoodSavedData food,SavedData society,
                                  CityLifeState city,NativeCitySupplyScheduler.LocalRoute route){
        if(level==null||food==null||!food.automaticCitySupply()||route==null||city==null
                ||SocietyServices.publishedNativeOwner(level.getServer()).orElse(null)!=society
                ||SocietyServices.publishedCityState(level.getServer()).orElse(null)!=city)
            return new Result(false,"Automatic supply policy or original owners unavailable.");
        return commit(level,new Context(food,society,city,route,city.hasFiniteFoodSupplier(route.destinationId(),route.supplier())),
                route.destinationId(),route.supplier(),true);
    }
    private static Result commit(net.minecraft.server.level.ServerLevel level,Context c,String destination,String supplier,boolean automatic){
        if(!c.enrolled&&(!NativeCitySupplyScheduler.enabled(c.food)||!c.food.settings().enabled()))
            return new Result(false,"Enable city food supply and the food controller before fresh enrollment. No binding changed.");
        if(!c.enrolled&&!c.route.operational(level,c.food,c.city))
            return new Result(false,"The exact source premises or retail doorway is unloaded, obstructed, closed or under repair. No binding changed.");
        if(!NativeCitySupplySettlement.canSaveEnrollment(level,c.food,c.society,c.city,destination,supplier,automatic))
            return new Result(false,"The original Food/CityLife primary checkpoints do not admit this binding. No binding changed.");
        if(!c.city.bindFiniteFoodSupplier(destination,supplier))return new Result(false,"Shop enrollment is no longer eligible.");
        c.society.setDirty();
        if(!NativeCitySupplySettlement.saveEnrollment(level,c.food,c.society,c.city,destination,supplier))
            return new Result(false,"Enrollment is retained in memory with abstract food supply disabled, but its original owner save is unverified. Retry the same enrollment; do not rebind or replace the owners.");
        return new Result(true,(c.enrolled?"Verified the existing":"Saved the new")+" finite supplier binding. Stock and balances are unchanged. The ordinary scheduler owns delivery; enrollment creates no shipment.");
    }
    public static Result automatic(CommandSourceStack source,boolean enabled){
        if(!authorized(source))return new Result(false,"Only the world owner or a dedicated permission-4 operator may change automatic supply.");
        var food=FoodRuntime.existingData(source.getServer());
        if(food==null||!food.healthy())return new Result(false,"An existing healthy food owner is required.");
        food.automaticCitySupply(enabled);
        return new Result(true,"Automatic local supplier selection "+(enabled?"enabled; new bindings wait for the original food checkpoint.":"disabled; existing finite bindings and cargo remain owned by their original suppliers.")
                +" Existing finite deliveries continue when the food controller is enabled.");
    }
}
