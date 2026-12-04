package com.huntersandgates.equipment;

import com.huntersandgates.HuntersGates;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Upper-grade native armor. Finished gear stays at or below X and outside tournaments pending balance. */
public final class RankedArmorContent {
    private static final DeferredRegister<ArmorMaterial> MATERIALS=DeferredRegister.create(Registries.ARMOR_MATERIAL,HuntersGates.ID);
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,HuntersGates.ID);
    public enum Family {
        AETHERIUM_VANGUARD("aetherium_vanguard","S","aetherium","diamond","",new int[]{3,8,6,3},42,22,2.75F,0.05F,Rarity.RARE),
        ABYSSIUM_BASTION("abyssium_bastion","SS","abyssium","iron","adamantite_guardian",new int[]{4,8,6,4},46,16,3.25F,0.125F,Rarity.EPIC),
        ASTRALITE_STRIDER("astralite_strider","SSS","astralite","chainmail","orichalcum_arcanist",new int[]{3,7,5,3},48,32,2.5F,0.025F,Rarity.EPIC),
        VOIDSTEEL_AEGIS("voidsteel_aegis","EX","voidsteel","netherite","",new int[]{4,9,7,4},54,24,4F,0.15F,Rarity.EPIC),
        PRIMORDIUM_WARDEN("primordium_warden","X","primordium","gold","adamantite_guardian",new int[]{4,9,8,4},60,30,5F,0.175F,Rarity.EPIC);
        final String id,grade,metal,layer,overlay;
        final int[] defense;
        final int durability,enchant;
        final float toughness,resistance;
        final Rarity rarity;
        Family(String id,String grade,String metal,String layer,String overlay,int[] defense,int durability,
               int enchant,float toughness,float resistance,Rarity rarity){
            this.id=id;this.grade=grade;this.metal=metal;this.layer=layer;this.overlay=overlay;
            this.defense=defense;this.durability=durability;this.enchant=enchant;
            this.toughness=toughness;this.resistance=resistance;this.rarity=rarity;
        }
        public String id(){return id;}
        public String grade(){return grade;}
        public String repairId(){return "huntersgates:"+metal+"_ingot";}
        public int totalDefense(){return java.util.Arrays.stream(defense).sum();}
        public int durabilityMultiplier(){return durability;}
        public float toughness(){return toughness;}
        public float resistance(){return resistance;}
    }
    public record Piece(Family family,ArmorItem.Type type,DeferredHolder<Item,ArmorItem> item,DeferredHolder<Item,Item> blank){}
    private static final List<Piece> PIECES=registerPieces();
    private static List<Piece> registerPieces(){
        var result=new ArrayList<Piece>();
        for(var family:Family.values()){
            var material=MATERIALS.register(family.id,()->material(family));
            for(var type:List.of(ArmorItem.Type.HELMET,ArmorItem.Type.CHESTPLATE,ArmorItem.Type.LEGGINGS,ArmorItem.Type.BOOTS)){
                String id=family.id+"_"+type.name().toLowerCase(Locale.ROOT);
                var blank=ITEMS.register(id+"_blank",()->new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
                var item=ITEMS.register(id,()->new ArmorItem(material,type,new Item.Properties()
                    .durability(type.getDurability(family.durability)).rarity(family.rarity)));
                result.add(new Piece(family,type,item,blank));
            }
        }
        return List.copyOf(result);
    }
    private static ArmorMaterial material(Family f){
        var defense=new EnumMap<ArmorItem.Type,Integer>(ArmorItem.Type.class);
        defense.put(ArmorItem.Type.HELMET,f.defense[0]);defense.put(ArmorItem.Type.CHESTPLATE,f.defense[1]);
        defense.put(ArmorItem.Type.LEGGINGS,f.defense[2]);defense.put(ArmorItem.Type.BOOTS,f.defense[3]);
        defense.put(ArmorItem.Type.BODY,0);
        var layers=new ArrayList<ArmorMaterial.Layer>();
        layers.add(new ArmorMaterial.Layer(ResourceLocation.withDefaultNamespace(f.layer)));
        if(!f.overlay.isEmpty())layers.add(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,f.overlay)));
        return new ArmorMaterial(defense,f.enchant,SoundEvents.ARMOR_EQUIP_IRON,
            ()->Ingredient.of(BuiltInRegistries.ITEM.get(ResourceLocation.parse(f.repairId()))),List.copyOf(layers),f.toughness,f.resistance);
    }
    public static List<Piece> pieces(){return PIECES;}
    public static boolean isRankedArmor(ItemStack stack){
        return stack!=null&&!stack.isEmpty()&&PIECES.stream().anyMatch(p->stack.is(p.item().get()));
    }
    public static void register(IEventBus bus){MATERIALS.register(bus);ITEMS.register(bus);bus.addListener(RankedArmorContent::tabs);}
    private static void tabs(BuildCreativeModeTabContentsEvent event){
        if(event.getTabKey().equals(CreativeModeTabs.COMBAT))PIECES.forEach(p->event.accept(p.item().get()));
        if(ModList.get().isLoaded("slrforge")&&event.getTabKey().equals(CreativeModeTabs.INGREDIENTS))PIECES.forEach(p->event.accept(p.blank().get()));
    }
    private RankedArmorContent(){}
}
