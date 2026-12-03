package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.EquipmentPriceRules.Profile;
import com.huntersandgates.society.network.SocietyView.Row;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Read-only market presentation; never an appraisal or transaction authority. */
public final class MarketListingDetails {
    private MarketListingDetails() {}
    public static String classification(Profile profile) {
        return profile == null ? "Grade: UNGRADED · Rarity: UNCLASSIFIED · Type: UNCLASSIFIED"
            : "Grade: " + profile.grade().name() + " · Rarity: " + profile.rarity().name() + " · Type: " + profile.kind().name();
    }
    public static String durability(int maximum, int damage) {
        if(maximum < 1 || damage < 0 || damage >= maximum) return "Durability: unavailable";
        return "Durability: " + (maximum-damage) + "/" + maximum;
    }
    public static List<String> append(List<String> base,List<String> details) {
        var lines=new ArrayList<>(base);
        lines.addAll(details);
        if(lines.size()>5)throw new IllegalArgumentException("Market row exceeds native wire limit");
        return List.copyOf(lines);
    }
    public static boolean structured(String query) {
        String q=query.strip().toLowerCase(Locale.ROOT);
        return q.startsWith("grade:")||q.startsWith("rarity:")||q.startsWith("type:");
    }
    public static boolean matches(Row row,String query) {
        String q=query.strip().toLowerCase(Locale.ROOT);
        if(!structured(q))return false;
        if(row.id().equals("proceeds")||row.id().equals("fixed-listing")
            ||row.actions().stream().anyMatch(a->a.verb().equals("lot_claim")||a.verb().equals("accept_offer")))return true;
        if(row.lines().isEmpty())return false;
        String first=row.lines().getFirst();
        if(!first.startsWith("Fixed price · ")&&!first.startsWith("Reserve "))return false;
        return matchesClassification(row.lines(),q);
    }
    /** Shared by the phone's server-projected equipment records. */
    public static boolean matchesClassification(List<String> lines,String query){
        String q=query.strip().toLowerCase(Locale.ROOT);
        if(!structured(q))return false;
        int i=q.indexOf(':');
        String value=q.substring(i+1).strip();
        if(value.isEmpty())return false;
        String expected=q.substring(0,i)+": "+value;
        return lines.stream().filter(line->line.startsWith("Grade: "))
            .flatMap(line->java.util.Arrays.stream(line.split(" · ",-1)))
            .map(part->part.toLowerCase(Locale.ROOT)).anyMatch(expected::equals);
    }
}
