package com.huntersandgates.society.network;

import java.util.List;

/** Deliberately public projections: no native profile NBT, potential or powers. */
public final class SocietyView {
    public static final int PAGE_SIZE = 20;
    public enum Page {
        OVERVIEW("Society"), HUNTERS("Hunters"), ACADEMY("Academies"), MARKET("Market"),
        SERVICES("Services"), ASSOCIATION("Association"), NEWS("News"), SETTINGS("Policies"),
        TOURNAMENTS("Tournaments");
        private final String label;
        Page(String label) { this.label = label; }
        public String label() { return label; }
    }
    public record Action(String verb, String label, String valueHint) {}
    /** Bounded presentation values, never an inventory stack, native NBT or a transaction entitlement. */
    public sealed interface Card permits Plain, ItemPreview, WorkProgress, QuotePreview, Provider, Dossier, Crisis {}
    public record Plain() implements Card {}
    public record ItemPreview(String itemId,int count,int damage,int maxDamage) implements Card {
        public ItemPreview {
            if(itemId==null||itemId.length()>192||!itemId.matches("[a-z0-9_.-]+:[a-z0-9/._-]+")
                    ||count<1||count>1_000_000||damage<0||maxDamage<0||damage>maxDamage)
                throw new IllegalArgumentException("Invalid item preview");
        }
        public int remaining(){return maxDamage-damage;}
    }
    public record WorkProgress(int completed,int required) implements Card {
        public WorkProgress {
            if(required<1||required>30||completed<0||completed>required)
                throw new IllegalArgumentException("Invalid work progress");
        }
    }
    public record QuotePreview(long gold,int days,ItemPreview subject,ItemPreview offhand,boolean recipeOutput) implements Card {
        public QuotePreview {
            if(gold<0||gold>1_000_000_000_000L||days<1||days>30||recipeOutput&&offhand!=null)
                throw new IllegalArgumentException("Invalid quote preview");
        }
    }
    public record Provider(String profession) implements Card {
        public Provider {
            if(profession==null||profession.isBlank()||profession.length()>128)
                throw new IllegalArgumentException("Invalid provider profession");
        }
    }
    /** Only the existing public Association profile is included; no private progression or broker history. */
    public record Dossier(String rank,boolean registered,String country,String license,String title,
                          long raids,long rescues,long discoveries) implements Card {
        public Dossier {
            boundedText(rank,16);boundedText(country,128);boundedText(license,32);boundedText(title,80);
            if(raids<0||rescues<0||discoveries<0||(!registered&&
                    (!country.isEmpty()||!license.isEmpty()||!title.isEmpty()||raids!=0||rescues!=0||discoveries!=0)))
                throw new IllegalArgumentException("Invalid public dossier");
        }
    }
    public static final int MAX_WITNESSED_MARKERS=64;
    public record WitnessRegion(int x,int z) {
        public WitnessRegion {
            if(Math.abs((long)x)>117_188||Math.abs((long)z)>117_188)throw new IllegalArgumentException("Invalid witnessed region");
        }
    }
    public enum CrisisPhase { BREACH, INFESTATION, EVACUATION, DISASTER, CONTAINMENT, RECLAMATION, RECOVERY, RESOLVED }
    /** Reported severity and witnessed places, never the hidden ecology census. */
    public record Crisis(CrisisPhase phase,int severity,int originX,int originZ,int witnessedAreas,
                         int confirmedLosses,int deployedHunters,long reportedDay,List<WitnessRegion> markers) implements Card {
        public Crisis {
            java.util.Objects.requireNonNull(phase);markers=List.copyOf(markers);
            if(severity<1||severity>6||Math.abs((long)originX)>30_000_000||Math.abs((long)originZ)>30_000_000
                    ||witnessedAreas<0||witnessedAreas>1024||confirmedLosses<0||deployedHunters<0||reportedDay<0
                    ||markers.size()!=Math.min(witnessedAreas,MAX_WITNESSED_MARKERS)
                    ||new java.util.HashSet<>(markers).size()!=markers.size())
                throw new IllegalArgumentException("Invalid public crisis report");
        }
    }
    private static void boundedText(String value,int max){
        if(value==null||value.length()>max)throw new IllegalArgumentException("Invalid public card text");
    }
    public record Row(String id, String title, List<String> lines, List<Action> actions,Card card) {
        public Row { lines=List.copyOf(lines);actions=List.copyOf(actions);java.util.Objects.requireNonNull(card); }
        public Row(String id,String title,List<String> lines,List<Action> actions){this(id,title,lines,actions,new Plain());}
        public Row withCard(Card detail){return new Row(id,title,lines,actions,detail);}
    }
    public record Snapshot(Page page, int offset, int total, long revision, long cycle, boolean healthy,
                           boolean canEdit, String status, String message, List<Row> rows) {
        public Snapshot { rows = List.copyOf(rows); }
    }
    private SocietyView() {}
}
