package com.huntersandgates.society.network;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Bounded public item tooltip metadata, not an ItemStack or a Hunter power calculation. */
public record ItemMetadata(Rarity rarity,List<String> enchantments,List<String> storedEnchantments,
                           List<Modifier> modifiers,boolean limited) {
    public static final int MAX_ENCHANTMENTS=8,MAX_MODIFIERS=12,MAX_LINE=128,MAX_ID=192;
    public static final ItemMetadata UNAVAILABLE=new ItemMetadata(Rarity.UNAVAILABLE,List.of(),List.of(),List.of(),false);
    public enum Rarity { UNAVAILABLE, COMMON, UNCOMMON, RARE, EPIC }
    public enum Operation { ADD_VALUE, ADD_MULTIPLIED_BASE, ADD_MULTIPLIED_TOTAL }
    public record Modifier(String attribute,String slot,Operation operation,double amount) {
        public Modifier {
            Objects.requireNonNull(operation);
            if(attribute==null||attribute.length()>MAX_ID||!attribute.matches("[a-z0-9_.-]+:[a-z0-9/._-]+")
                    ||slot==null||!slot.matches("[A-Z_]{1,24}")||!Double.isFinite(amount))
                throw new IllegalArgumentException("Invalid public attribute modifier");
        }
        public String description(){
            String verb=switch(operation){case ADD_VALUE->"add value";case ADD_MULTIPLIED_BASE->"multiply base contribution";case ADD_MULTIPLIED_TOTAL->"multiply total contribution";};
            return attribute+" · "+slot.toLowerCase(Locale.ROOT)+" · "+verb+" "+Double.toString(amount);
        }
    }
    public ItemMetadata {
        Objects.requireNonNull(rarity);
        enchantments=List.copyOf(enchantments);storedEnchantments=List.copyOf(storedEnchantments);modifiers=List.copyOf(modifiers);
        if(enchantments.size()>MAX_ENCHANTMENTS||storedEnchantments.size()>MAX_ENCHANTMENTS||modifiers.size()>MAX_MODIFIERS
                ||rarity==Rarity.UNAVAILABLE&&(!enchantments.isEmpty()||!storedEnchantments.isEmpty()||!modifiers.isEmpty()||limited))
            throw new IllegalArgumentException("Invalid public item metadata");
        for(String line:enchantments)validateLine(line);
        for(String line:storedEnchantments)validateLine(line);
    }
    private static void validateLine(String line){
        if(line.isBlank()||line.length()>MAX_LINE||line.codePoints().anyMatch(c->Character.isISOControl(c)||c==0xa7))
            throw new IllegalArgumentException("Invalid public enchantment line");
    }
    public boolean available(){return rarity!=Rarity.UNAVAILABLE;}
    public List<String> details(){
        if(!available())return List.of("Extended item metadata is not disclosed in this preview.");
        var lines=new ArrayList<String>();
        lines.add("Minecraft rarity: "+rarity.name().toLowerCase(Locale.ROOT)+" (not Hunter equipment rank)");
        if(enchantments.isEmpty()&&storedEnchantments.isEmpty())lines.add("No visible enchantment lines included.");
        for(String line:enchantments)lines.add("Enchantment: "+line);
        for(String line:storedEnchantments)lines.add("Stored enchantment: "+line);
        if(modifiers.isEmpty())lines.add("No visible item attribute modifiers included.");
        for(Modifier modifier:modifiers)lines.add("Item modifier: "+modifier.description());
        if(limited)lines.add("Some metadata exceeded the preview limits or was unsupported; inspect the actual item for full details.");
        return List.copyOf(lines);
    }
}
