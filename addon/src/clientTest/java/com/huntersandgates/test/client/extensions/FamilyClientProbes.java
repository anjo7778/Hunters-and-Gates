package com.huntersandgates.test.client.extensions;

import com.huntersandgates.platform.PowerCatalog;
import java.util.*;

/** Generated family test providers dispatch without per-family edits to the shared gallery. */
public final class FamilyClientProbes {
    private static final List<FamilyClientProbe> PROBES=List.copyOf(GeneratedFamilyClientProbes.create());
    private FamilyClientProbes(){}
    public static Optional<FamilyClientProbe> find(PowerCatalog.Ability ability){
        var matches=PROBES.stream().filter(p->p.familyId().equals(ability.family())&&p.supports(ability)).toList();
        if(matches.size()>1)throw new IllegalStateException("Two client probes claim the same family ability");return matches.stream().findFirst();
    }
}
