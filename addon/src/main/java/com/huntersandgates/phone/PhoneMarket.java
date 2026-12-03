package com.huntersandgates.phone;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/** Bounded view of existing auction escrow. No item stacks, bidder identities or raw NPC data on the wire. */
public final class PhoneMarket {
    public static final int MAX_ROWS = 48, MAX_TOTAL = 526, MAX_TITLE = 160, MAX_ITEM = 256, MAX_MESSAGE = 256;
    public static final long MAX_PRICE = 1_000_000_000_000L, LEASE_TICKS = 1200;
    public enum Action { NONE, BID_MINIMUM, CANCEL, CLAIM, BID_CUSTOM, OPEN_AUCTION, BUY_SHOP, OPEN_FIXED_PRICE, BUY_FIXED_PRICE, CANCEL_FIXED_PRICE }
    public record Shop(String address,long unitPrice,int maximum){
        public Shop{
            text(address,MAX_TITLE);
            if(address.isBlank()||unitPrice<1||unitPrice>MAX_PRICE||maximum<1||maximum>16)
                throw new IllegalArgumentException("Invalid fixed-price shop offer");
        }
        public long cost(long count){
            if(count<1||count>maximum)throw new IllegalArgumentException("Invalid shop quantity");
            return count*unitPrice;
        }
    }
    public static final int MAX_ENCHANTMENTS=8,MAX_ENCHANTMENT_ID=96;
    /** Actual vanilla item rarity, deliberately distinct from native Hunter rank
     * or an optional mod's separately owned equipment progression metadata. */
    public enum NativeRarity { UNKNOWN, COMMON, UNCOMMON, RARE, EPIC;
        public String label(){return switch(this){
            case UNKNOWN->"Unavailable";case COMMON->"Common";case UNCOMMON->"Uncommon";case RARE->"Rare";case EPIC->"Epic";
        };}
    }
    public record EnchantmentLine(String id,int level,boolean stored){
        public EnchantmentLine{
            text(id,MAX_ENCHANTMENT_ID);
            if(!id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")||level<1||level>255)
                throw new IllegalArgumentException("Invalid enchantment preview");
        }
    }
    public record Preview(NativeRarity rarity,List<EnchantmentLine> enchantments,boolean partial){
        public Preview{
            Objects.requireNonNull(rarity);enchantments=List.copyOf(enchantments);
            if(enchantments.size()>MAX_ENCHANTMENTS||new java.util.HashSet<>(enchantments).size()!=enchantments.size()
                    ||rarity==NativeRarity.UNKNOWN&&(!enchantments.isEmpty()||partial))
                throw new IllegalArgumentException("Invalid item preview");
        }
        public static Preview unknown(){return new Preview(NativeRarity.UNKNOWN,List.of(),false);}
    }
    public enum RarityFilter { ANY, COMMON, UNCOMMON, RARE, EPIC, UNKNOWN;
        public RarityFilter next(){return values()[(ordinal()+1)%values().length];}
        public String label(){return this==ANY?"Any":NativeRarity.valueOf(name()).label();}
        boolean includes(Row row){return this==ANY||row.preview().rarity().name().equals(name());}
    }
    public record Row(String title, String item, int quantity, int damage, int maxDamage,
                      String status, long reserve, long bid, long nextBid, long debit,
                      long endsCycle, boolean owned, boolean leading, Action action,Shop shop,List<String> details,Preview preview) {
        public static final int MAX_DETAILS=3, MAX_DETAIL=256;
        public Row(String title,String item,int quantity,int damage,int maxDamage,String status,long reserve,long bid,
                   long nextBid,long debit,long endsCycle,boolean owned,boolean leading,Action action,Shop shop,List<String> details){
            this(title,item,quantity,damage,maxDamage,status,reserve,bid,nextBid,debit,endsCycle,owned,leading,action,shop,details,Preview.unknown());
        }
        public Row(String title,String item,int quantity,int damage,int maxDamage,String status,long reserve,long bid,
                   long nextBid,long debit,long endsCycle,boolean owned,boolean leading,Action action,Shop shop,Preview preview){
            this(title,item,quantity,damage,maxDamage,status,reserve,bid,nextBid,debit,endsCycle,owned,leading,action,shop,List.of(),preview);
        }
        public Row(String title,String item,int quantity,int damage,int maxDamage,String status,long reserve,long bid,
                   long nextBid,long debit,long endsCycle,boolean owned,boolean leading,Action action,Shop shop){
            this(title,item,quantity,damage,maxDamage,status,reserve,bid,nextBid,debit,endsCycle,owned,leading,action,shop,Preview.unknown());
        }
        public Row(String title,String item,int quantity,int damage,int maxDamage,String status,long reserve,long bid,
                   long nextBid,long debit,long endsCycle,boolean owned,boolean leading,Action action){
            this(title,item,quantity,damage,maxDamage,status,reserve,bid,nextBid,debit,endsCycle,owned,leading,action,null);
        }
        public Row {
            Objects.requireNonNull(action);Objects.requireNonNull(preview); text(title, MAX_TITLE); text(item, MAX_ITEM); text(status, 40);
            details=List.copyOf(details);
            if(details.size()>MAX_DETAILS||shop!=null&&!details.isEmpty())throw new IllegalArgumentException("Invalid market details");
            for(String detail:details)text(detail,MAX_DETAIL);
            if (quantity < 1 || damage < 0 || maxDamage < 0 || (maxDamage > 0 && damage > maxDamage)
                    || reserve < 0 || reserve > MAX_PRICE || bid < 0 || bid > MAX_PRICE
                    || nextBid < 0 || nextBid > MAX_PRICE || debit < 0 || debit > nextBid || endsCycle < 0)
                throw new IllegalArgumentException("Invalid market row");
            if (action == Action.BID_MINIMUM && (owned || nextBid < 1 || debit < 1)
                    || action == Action.BID_CUSTOM
                    || ((action == Action.CANCEL || action == Action.CLAIM || action == Action.OPEN_AUCTION||action==Action.OPEN_FIXED_PRICE||action==Action.CANCEL_FIXED_PRICE) && !owned)
                    ||action==Action.BUY_FIXED_PRICE&&(owned||reserve<1||!"FIXED_PRICE".equals(status))
                    ||action==Action.CANCEL_FIXED_PRICE&&(reserve<1||!status.startsWith("FIXED_PRICE"))
                    ||(action==Action.BUY_FIXED_PRICE||action==Action.CANCEL_FIXED_PRICE||status.startsWith("FIXED_PRICE"))
                        &&(bid!=0||nextBid!=0||debit!=0||leading)
                    ||action==Action.OPEN_FIXED_PRICE&&(reserve!=0||bid!=0||nextBid!=0||debit!=0||endsCycle!=0||leading)
                    ||(action==Action.BUY_SHOP)!=(shop!=null)
                    ||shop!=null&&(preview.rarity()!=NativeRarity.UNKNOWN||quantity>64||shop.maximum()>quantity||owned||leading||damage!=0||maxDamage!=0
                    ||reserve!=0||bid!=0||nextBid!=0||debit!=0||endsCycle!=0))
                throw new IllegalArgumentException("Invalid market action");
        }
    }
    public record View(boolean available, int total, List<Row> rows, UUID token, String message) {
        public View {
            rows = List.copyOf(rows); text(message, MAX_MESSAGE);
            if (total < 0 || total > MAX_TOTAL || rows.size() > MAX_ROWS || rows.size() > total
                    || (!available && (total != 0 || token != null))
                    || (token != null && rows.stream().noneMatch(r -> r.action() != Action.NONE)))
                throw new IllegalArgumentException("Invalid marketplace view");
        }
        /** Retain the bounded read-only preview but never reuse an invalidated server lease. */
        public View expired(String message){
            return new View(available,total,rows,null,PhoneInbox.clean(message,MAX_MESSAGE));
        }
    }
    /** Presentation-only filters: the returned positions always address the original quoted view. */
    public static final int MAX_SEARCH = 64;
    public enum Category {
        ALL("All"), AUCTIONS("Auctions"), FIXED_PRICE("Fixed price"), SHOPS("Local shops"), OWNED("Your items");
        private final String label;
        Category(String label){this.label=label;}
        public String label(){return label;}
        public Category next(){return values()[(ordinal()+1)%values().length];}
        boolean includes(Row row){
            return switch(this){
                case ALL -> true;
                case AUCTIONS -> row.action()==Action.OPEN_AUCTION||row.status().equals("AUCTION")
                        ||row.status().equals("AWAITING SETTLEMENT");
                case FIXED_PRICE -> row.action()==Action.OPEN_FIXED_PRICE||row.status().startsWith("FIXED_PRICE");
                case SHOPS -> row.shop()!=null;
                case OWNED -> row.owned();
            };
        }
    }
    public static List<Integer> matchingRows(View view,Category category,String query){
        return matchingRows(view,category,RarityFilter.ANY,query);
    }
    public static List<Integer> matchingRows(View view,Category category,RarityFilter rarity,String query){
        Objects.requireNonNull(view);Objects.requireNonNull(category);Objects.requireNonNull(rarity);text(query,MAX_SEARCH);
        if(!view.available())return List.of();
        String term=query.strip().toLowerCase(Locale.ROOT);
        var matches=new ArrayList<Integer>();
        for(int i=0;i<view.rows().size();i++){
            Row row=view.rows().get(i);
            if(!category.includes(row)||!rarity.includes(row))continue;
            boolean matched=com.huntersandgates.society.commerce.MarketListingDetails.structured(term)
                ?com.huntersandgates.society.commerce.MarketListingDetails.matchesClassification(row.details(),term)
                :term.isEmpty()||row.title().toLowerCase(Locale.ROOT).contains(term)
                    ||row.item().toLowerCase(Locale.ROOT).contains(term)
                    ||row.shop()!=null&&row.shop().address().toLowerCase(Locale.ROOT).contains(term)
                    ||row.details().stream().anyMatch(d->d.toLowerCase(Locale.ROOT).contains(term))
                    ||row.preview().enchantments().stream().anyMatch(e->e.id().contains(term));
            if(matched)matches.add(i);
        }
        return List.copyOf(matches);
    }
    private PhoneMarket() {}
    public static View unavailable(String message) {
        return new View(false, 0, List.of(), null, PhoneInbox.clean(message, MAX_MESSAGE));
    }
    static boolean withinLease(long issued, long now) {
        return issued >= 0 && now >= issued && now - issued <= LEASE_TICKS;
    }
    static boolean sameOffer(Row expected, Row actual, Action requested) {
        return expected != null && expected.equals(actual) && requested != Action.NONE
                && (expected.action() == requested || expected.action() == Action.BID_MINIMUM && requested == Action.BID_CUSTOM);
    }
    static boolean validRequest(Action action,long amount,int days) {
        return switch(action) {
            case BID_CUSTOM -> amount>=1&&amount<=MAX_PRICE&&days==0;
            case OPEN_AUCTION,OPEN_FIXED_PRICE -> amount>=1&&amount<=MAX_PRICE&&days>=1&&days<=7;
            case BUY_SHOP -> amount>=1&&amount<=16&&days==0;
            case BID_MINIMUM,CANCEL,CLAIM,BUY_FIXED_PRICE,CANCEL_FIXED_PRICE -> amount==0&&days==0;
            case NONE -> false;
        };
    }
    static boolean validBid(Row row,long amount) {
        return row.action()==Action.BID_MINIMUM&&amount>=row.nextBid()&&amount<=MAX_PRICE;
    }
    public static long bidDebit(Row row,long amount) {
        if(!validBid(row,amount))throw new IllegalArgumentException("Invalid bid amount");
        return row.leading()?amount-row.bid():amount;
    }
    private static void text(String value, int max) {
        if (value == null || value.length() > max) throw new IllegalArgumentException("Invalid market text");
    }
}
