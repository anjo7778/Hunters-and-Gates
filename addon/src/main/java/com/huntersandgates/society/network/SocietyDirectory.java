package com.huntersandgates.society.network;

import com.huntersandgates.society.network.SocietyView.Page;
import com.huntersandgates.society.network.SocietyView.Row;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/** Sections are assigned by the authoritative row producer, never inferred from a user's name or public text. */
public final class SocietyDirectory {
    private SocietyDirectory() {}

    public enum Section {
        ALL(null,"All"),
        SUMMARY(Page.OVERVIEW,"Overview"), GUILDS(Page.OVERVIEW,"Guilds"), OFFICES(Page.OVERVIEW,"Offices"),
        INDEPENDENT(Page.HUNTERS,"Independent"), MEMBERS(Page.HUNTERS,"Guild members"),
        INSTITUTIONS(Page.ACADEMY,"Academies"), PLAYER_TRAINING(Page.ACADEMY,"Your courses"), TRAINING_INFO(Page.ACADEMY,"Training guide"),
        AUCTIONS(Page.MARKET,"Auctions"), WAREHOUSE(Page.MARKET,"Warehouse"), PAYMENTS(Page.MARKET,"Payments"),
        PROVIDERS(Page.SERVICES,"Specialists"), ORDERS(Page.SERVICES,"Work orders"), CONTRACTS(Page.SERVICES,"Contracts"), INSURANCE(Page.SERVICES,"Insurance"),
        LICENSE(Page.ASSOCIATION,"My license"), DEPARTMENTS(Page.ASSOCIATION,"Departments"), CASES(Page.ASSOCIATION,"Cases"), COUNCILS(Page.ASSOCIATION,"Councils"), EMERGENCIES(Page.ASSOCIATION,"Emergencies"),
        REPORTS(Page.NEWS,"Reports"), RANKINGS(Page.NEWS,"Standings"), CHALLENGES(Page.NEWS,"Challenges"), MEMORIALS(Page.NEWS,"Memorials"), OUTBREAKS(Page.NEWS,"Outbreaks"),
        CLOCK(Page.SETTINGS,"Clock"), CALENDAR_SETTINGS(Page.SETTINGS,"Calendar"),
        SIMULATION(Page.SETTINGS,"World settings"), NATIONAL_LAWS(Page.SETTINGS,"National laws"), RECOGNITION(Page.SETTINGS,"Recognition"),
        EVENTS(Page.TOURNAMENTS,"Events"), VENUES(Page.TOURNAMENTS,"Venues"), BOUTS(Page.TOURNAMENTS,"Bouts"), STANDINGS(Page.TOURNAMENTS,"Standings"), ORGANIZER(Page.TOURNAMENTS,"Management");

        private final Page page;
        private final String label;
        Section(Page page,String label){this.page=page;this.label=label;}
        public String label(){return label;}
        public String key(){return name().toLowerCase(Locale.ROOT);}
        public boolean belongsTo(Page candidate){return this==ALL||page==candidate;}
        public static List<Section> forPage(Page page){
            return java.util.Arrays.stream(values()).filter(s->s.belongsTo(page)).toList();
        }
        public static Optional<Section> parse(Page page,String key){
            return forPage(page).stream().filter(s->s.key().equals(key)).findFirst();
        }
    }

    public record Selection(Section section,String query) {
        public Selection {
            Objects.requireNonNull(section);
            query=Objects.requireNonNull(query).strip();
            if(query.length()>128)throw new IllegalArgumentException("Search text exceeds 128 characters");
            // Unicode lowercase may expand a valid input; enforce the wire limit before normalization.
            query=query.toLowerCase(Locale.ROOT);
        }
        public static Selection all(){return new Selection(Section.ALL,"");}
    }

    private record Entry(Section section,Row row,boolean pinned) {}
    /** An ephemeral projection only; not a second saved-data store or source of authority. */
    public static final class Projection {
        private final Page page;
        private final List<Entry> entries=new ArrayList<>();
        private Section section=Section.ALL;
        public Projection(Page page){this.page=Objects.requireNonNull(page);}
        public Projection section(Section next){
            if(!next.belongsTo(page))throw new IllegalArgumentException("Section belongs to another page");
            section=next;return this;
        }
        public void add(Row row){entries.add(new Entry(section,Objects.requireNonNull(row),false));}
        public void addAll(List<Row> rows){rows.forEach(this::add);}
        public void pinQuote(Row row){
            if(row.actions().stream().noneMatch(a->a.verb().equals("accept_offer")))
                throw new IllegalArgumentException("Only a real pending quote may be pinned");
            entries.addFirst(new Entry(Section.ALL,row,true));
        }
        public boolean isEmpty(){return entries.isEmpty();}
        public List<Row> rows(){return entries.stream().map(Entry::row).toList();}
        public List<Row> matching(Selection selection){
            if(!selection.section().belongsTo(page))throw new IllegalArgumentException("Section belongs to another page");
            return entries.stream().filter(e->e.pinned()
                    ||(selection.section()==Section.ALL||selection.section()==e.section())
                    &&(selection.query().isEmpty()||(e.row().title()+" "+String.join(" ",e.row().lines())).toLowerCase(Locale.ROOT).contains(selection.query())))
                    .map(Entry::row).toList();
        }
    }
}
