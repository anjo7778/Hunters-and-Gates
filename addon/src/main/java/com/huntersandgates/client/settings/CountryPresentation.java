package com.huntersandgates.client.settings;

import com.huntersandgates.country.CountryModel.Relation;

/** Pure presentation helpers: do not reorder standings or infer diplomatic state. */
final class CountryPresentation {
    private CountryPresentation(){}
    static int positionColor(int position){
        return position>=1&&position<=3?CivicStyle.WARNING:CivicStyle.ACCENT;
    }
    static int relationColor(Relation relation){
        return switch(relation){
            case COOPERATIVE -> CivicStyle.GOOD;
            case CLOSED -> CivicStyle.WARNING;
            case NEUTRAL -> CivicStyle.MUTED;
        };
    }
    static String guild(String name){return name.isBlank()?"Independent":name;}
}
