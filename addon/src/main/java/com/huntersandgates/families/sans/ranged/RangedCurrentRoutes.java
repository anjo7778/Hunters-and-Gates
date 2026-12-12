package com.huntersandgates.families.sans.ranged;

import java.util.Optional;

/** Versioned active lookup. The exact historical71 roots, destinations and
 * archive model remain owned by RangedLegacyRoutes without any extra entry. */
public final class RangedCurrentRoutes {
    public record Route(String canonicalRoot,RangedLegacyRoutes.Route legacy,RangedUtilityRules.Mode utility){
        public Route {if(canonicalRoot==null||(legacy==null)==(utility==null)
                ||legacy!=null&&!canonicalRoot.equals(legacy.destination().canonicalRoot)
                ||utility!=null&&!canonicalRoot.equals(utility.root))throw new IllegalArgumentException("One current route owner required");}
        public boolean castRequest(){return utility!=null||legacy.destination().castRequest();}
    }
    private RangedCurrentRoutes(){}
    public static Optional<Route> route(int version,String id){
        if(version!=1||id==null)return Optional.empty();
        var added=RangedUtilityRules.mode(id).orElse(null);
        if(added!=null)return Optional.of(new Route(added.root,null,added));
        return RangedLegacyRoutes.route(id).map(legacy->new Route(legacy.destination().canonicalRoot,legacy,null));
    }
}
