package com.huntersandgates.client.settings;

import java.util.List;
import com.huntersandgates.society.network.ItemMetadata;
import java.util.regex.Pattern;

/** Read-only data from item previews in one authorized market directory response. */
record MarketInspectionData(long day,Entry selected,List<Entry> alternatives){
    private static final Pattern PRICE=Pattern.compile("Reserve (\\d+) (?i:gold|credits) · funded bid (\\d+)");
    private static final Pattern CLOSE=Pattern.compile("Closes on society day (\\d+)( · your auction)?");
    record AuctionTerms(long reserve,long fundedBid,long closes,boolean ownAuction){}
    record Entry(String id,String title,String itemId,int count,int damage,int maxDamage,List<String> lines,boolean claimable,ItemMetadata metadata){
        Entry(String id,String title,String itemId,int count,int damage,int maxDamage,List<String> lines,boolean claimable){
            this(id,title,itemId,count,damage,maxDamage,lines,claimable,ItemMetadata.UNAVAILABLE);
        }
        Entry {
            java.util.Objects.requireNonNull(metadata);
            if(id.isBlank()||itemId.isBlank()||count<1||damage<0||maxDamage<damage)throw new IllegalArgumentException("Invalid market preview");
            lines=List.copyOf(lines);
        }
        int remaining(){return maxDamage-damage;}
        String condition(){return maxDamage==0?"Not damageable":remaining()+" / "+maxDamage;}
        AuctionTerms auction(){
            if(claimable||lines.size()<2)return null;
            var p=PRICE.matcher(lines.get(0));var c=CLOSE.matcher(lines.get(1));
            if(!p.matches()||!c.matches())return null;
            try{
                long reserve=Long.parseLong(p.group(1)),bid=Long.parseLong(p.group(2)),closes=Long.parseLong(c.group(1));
                if(reserve<1||bid!=0&&bid<reserve)return null;
                return new AuctionTerms(reserve,bid,closes,c.group(2)!=null);
            }catch(NumberFormatException invalid){return null;}
        }
    }
    MarketInspectionData {
        alternatives=List.copyOf(alternatives);
    }
    static MarketInspectionData from(long day,List<Entry> rows,String selectedId){
        var unique=rows.stream().filter(r->rows.stream().filter(other->other.id().equals(r.id())).count()==1).toList();
        var selected=unique.stream().filter(r->r.id().equals(selectedId)).findFirst().orElseThrow(()->new IllegalArgumentException("Selected item is not uniquely projected"));
        var alternatives=unique.stream().filter(r->!r.id().equals(selectedId)).sorted(java.util.Comparator.comparing((Entry r)->!r.itemId().equals(selected.itemId()))).toList();
        return new MarketInspectionData(day,selected,alternatives);
    }
    boolean sideBySide(int width,int height){return !alternatives.isEmpty()&&width>=400&&height>=232;}
    String comparisonNote(Entry other){
        if(!alternatives.contains(other))throw new IllegalArgumentException("Not a projected comparison item");
        if(!selected.itemId().equals(other.itemId()))return "Different item types: condition and lot totals are not equipment power comparisons.";
        if(selected.count()!=other.count())return "Same item type, different quantities. Lot totals are not per-item prices.";
        return "Same item type and quantity; undisclosed components and final auction prices may differ.";
    }
}
