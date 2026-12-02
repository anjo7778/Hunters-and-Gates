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
    public sealed interface Card permits Plain, ItemPreview, WorkProgress, QuotePreview, Provider {}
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
