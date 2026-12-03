package com.huntersandgates.families.sans;

import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Exact native weapon identities. This is a resolver, never an item grant or equip operation. */
public final class OsteoforgeNativeForms {
    public enum Form {
        SPEAR("Bone Spear","agony"),
        STAFF("Bone Staff","netherite_staff"),
        ECLIPSE("Bone Eclipse","moonless");
        private final String name;
        private final ResourceLocation fallback;
        Form(String name,String path){this.name=name;this.fallback=ResourceLocation.fromNamespaceAndPath("wom",path);}
        public String displayName(){return name;}
        public ResourceLocation itemId(){return fallback;}
        public Form next(){return values()[(ordinal()+1)%values().length];}
    }
    private OsteoforgeNativeForms(){}
    /** Release interlock: registry presence is not permission to select this unverified provider. */
    static OsteoforgeSwitchLedger.StaffProvider admittedStaffProvider(){return OsteoforgeSwitchLedger.StaffProvider.WOM;}
    static ResourceLocation itemId(Form form,OsteoforgeSwitchLedger.StaffProvider provider){
        if(form==null||provider==null)throw new IllegalArgumentException("Missing native provider");
        return form==Form.STAFF?ResourceLocation.parse(provider.itemId()):form.itemId();
    }
    static Optional<Item> resolve(Form form,OsteoforgeSwitchLedger.StaffProvider provider){
        if(form==null||provider==null)return Optional.empty();
        return BuiltInRegistries.ITEM.getOptional(itemId(form,provider)).filter(item->item!=Items.AIR);
    }
    public static Optional<Item> resolve(Form form){
        if(form==null)return Optional.empty();
        return BuiltInRegistries.ITEM.getOptional(form.itemId()).filter(item->item!=Items.AIR);
    }
    public static boolean completeNativeFallback(){for(var form:Form.values())if(resolve(form).isEmpty())return false;return true;}
    public static String staffProvider(){return "Weapons of Miracles Staff (native fallback; JinGuBang port not verified)";}
}
