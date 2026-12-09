package com.huntersandgates.food.economy;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Transient arbitration between two consumers of the same paid driver.
 * This grants a dispatch opportunity, never cargo, arrival or payment. A
 * restart may change the next opportunity; saved shipments remain authoritative. */
public final class FoodDispatchSchedule {
    private final Set<UUID> lastCity=new HashSet<>();

    public boolean yieldInternal(UUID driver,boolean fundedCityRequest){
        return driver!=null&&fundedCityRequest&&!lastCity.contains(driver);
    }
    public void internalDispatched(UUID driver){if(driver!=null)lastCity.remove(driver);}
    public void cityDispatched(UUID driver){if(driver!=null)lastCity.add(driver);}
}
