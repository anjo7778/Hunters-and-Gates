package com.huntersandgates.families.sans;

import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;

/** Exact native weapon identities. This is a resolver, never an item grant or equip operation. */
public final class OsteoforgeNativeForms {
    public static final String WUKONG_STAFF_VERSION="1.0.0-neoforge-staff-port.1";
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
    /** Only the reviewed isolated staff build is admitted. A source pins this decision once. */
    static OsteoforgeSwitchLedger.StaffProvider admittedStaffProvider(){
        return reviewedWukongProvider()&&resolve(Form.STAFF,OsteoforgeSwitchLedger.StaffProvider.JINGUBANG).isPresent()
                ?OsteoforgeSwitchLedger.StaffProvider.JINGUBANG:OsteoforgeSwitchLedger.StaffProvider.WOM;
    }
    static boolean reviewedWukongProvider(){
        return ModList.get().getModContainerById("wukong")
                .filter(mod->WUKONG_STAFF_VERSION.equals(mod.getModInfo().getVersion().toString())).isPresent();
    }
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
    public static String staffProvider(){
        return admittedStaffProvider()==OsteoforgeSwitchLedger.StaffProvider.JINGUBANG
                ?"Wukong JinGuBang (original native staff)":"Weapons of Miracles Staff (native fallback)";
    }
}
