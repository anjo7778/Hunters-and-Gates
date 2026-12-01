package com.huntersandgates.appearance;

import java.util.Locale;
import java.util.Optional;

/** Only explicitly disclosed, bounded native rank labels. Never infer a rank from gate color, timer or hunter rank. */
public final class NativeGateDisclosure {
    private NativeGateDisclosure(){}
    public static Optional<GateInspection> rankOnly(String label){
        if(label==null||label.length()>32)return Optional.empty();
        String value=label.strip().toUpperCase(Locale.ROOT);
        if(value.startsWith("RANK "))value=value.substring(5).strip();
        if(value.endsWith("-RANK"))value=value.substring(0,value.length()-5).strip();
        else if(value.endsWith(" RANK"))value=value.substring(0,value.length()-5).strip();
        if(value.equals("OMEGA (\u03A9)"))value="OMEGA";
        var appearance=GateAppearance.of(value,null,null);
        return appearance.rank()==GateAppearance.Rank.UNKNOWN?Optional.empty():
                Optional.of(GateInspection.unreported(appearance));
    }
}
