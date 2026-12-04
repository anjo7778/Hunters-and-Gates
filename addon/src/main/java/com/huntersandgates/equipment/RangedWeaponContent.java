package com.huntersandgates.equipment;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentSuppression;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Native ranged items. NeoForge's actual arrow-creation hook supplies the shot's weapon stack. */
public final class RangedWeaponContent {
    public static final String APPLIED="huntersgates:ranged_bonus_applied";
    public static final double MAX_BONUS=8,UPGRADE_FACTOR=.5;
    public record Definition(String id,String metal,String grade,String rarity,double arrowBonus,
        int durability,int enchantability,String form){
        public String repair(){return HuntersGates.ID+":"+metal+"_ingot";}
        public String focus(){return id+"_tension_core";}
        public String frame(){return id+"_tension_frame";}
    }
    private static final List<Definition> DEFINITIONS=List.of(
        new Definition("argentite_shortbow","argentite","D","COMMON",0.25D,400,16,"bow"),
        new Definition("mithril_repeater","mithril","C","UNCOMMON",0.5D,750,18,"crossbow"),
        new Definition("adamantite_longbow","adamantite","B","RARE",0.8D,1050,18,"bow"),
        new Definition("orichalcum_arbalest","orichalcum","A","RARE",1.1D,1200,20,"crossbow"),
        new Definition("aetherium_windbow","aetherium","S","EPIC",1.5D,1400,20,"bow"),
        new Definition("abyssium_boltcaster","abyssium","SS","EPIC",1.9D,1620,22,"crossbow"),
        new Definition("astralite_starbow","astralite","SSS","EPIC",2.4D,1800,24,"bow"),
        new Definition("voidsteel_voidcaster","voidsteel","EX","LEGENDARY",3D,2050,24,"crossbow"),
        new Definition("primordium_horizonbow","primordium","X","MYTHICAL",4D,2500,26,"bow")
    );
    private static final Map<String,Definition> BY_ID=DEFINITIONS.stream().collect(
        java.util.stream.Collectors.toUnmodifiableMap(d->HuntersGates.ID+":"+d.id(),d->d));
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,HuntersGates.ID);
    private static final Map<String,DeferredHolder<Item,? extends Item>> WEAPONS=new LinkedHashMap<>();
    private static final Map<String,DeferredHolder<Item,Item>> PARTS=new LinkedHashMap<>();
    static{
        for(var d:DEFINITIONS){
            if(d.form().equals("bow"))WEAPONS.put(d.id(),ITEMS.register(d.id(),()->new RankedBow(d)));
            else if(d.form().equals("crossbow"))WEAPONS.put(d.id(),ITEMS.register(d.id(),()->new RankedCrossbow(d)));
            else throw new IllegalArgumentException("Invalid ranged form");
            for(String part:List.of(d.focus(),d.frame()))
                PARTS.put(part,ITEMS.register(part,()->new Item(new Item.Properties().rarity(Rarity.UNCOMMON))));
        }
    }
    private static Item.Properties properties(Definition d){
        var rarity=switch(d.rarity()){case "COMMON"->Rarity.COMMON;case "UNCOMMON"->Rarity.UNCOMMON;case "RARE"->Rarity.RARE;default->Rarity.EPIC;};
        return new Item.Properties().rarity(rarity).durability(d.durability());
    }
    private static boolean repair(Definition d,ItemStack ingredient){
        return ingredient.is(BuiltInRegistries.ITEM.get(ResourceLocation.parse(d.repair())));
    }
    private static final class RankedBow extends BowItem{
        private final Definition d;
        RankedBow(Definition d){super(properties(d));this.d=d;}
        @Override public boolean isValidRepairItem(ItemStack stack,ItemStack ingredient){return repair(d,ingredient);}
        @Override public int getEnchantmentValue(){return d.enchantability();}
        @Override public AbstractArrow customArrow(AbstractArrow arrow,ItemStack projectileStack,ItemStack weaponStack){
            return enhanceArrow(arrow,weaponStack,d);
        }
        @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
            super.appendHoverText(stack,context,lines,flag);rangedTooltip(stack,lines);
        }
    }
    private static final class RankedCrossbow extends CrossbowItem{
        private final Definition d;
        RankedCrossbow(Definition d){super(properties(d).component(net.minecraft.core.component.DataComponents.CHARGED_PROJECTILES,
            net.minecraft.world.item.component.ChargedProjectiles.EMPTY));this.d=d;}
        @Override public boolean isValidRepairItem(ItemStack stack,ItemStack ingredient){return repair(d,ingredient);}
        @Override public int getEnchantmentValue(){return d.enchantability();}
        @Override public AbstractArrow customArrow(AbstractArrow arrow,ItemStack projectileStack,ItemStack weaponStack){
            return enhanceArrow(arrow,weaponStack,d);
        }
        @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
            super.appendHoverText(stack,context,lines,flag);rangedTooltip(stack,lines);
        }
    }
    public static List<Definition> all(){return DEFINITIONS;}
    public static boolean isRangedId(String id){return BY_ID.containsKey(id);}
    public static boolean isRangedWeapon(ItemStack stack){
        return stack!=null&&!stack.isEmpty()&&(stack.getItem() instanceof RankedBow||stack.getItem() instanceof RankedCrossbow)
            &&isRangedId(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }
    public static boolean ownsRecipeOutput(String path){return WEAPONS.containsKey(path)||PARTS.containsKey(path);}
    /** Additional arrow base damage, not final damage; vanilla keeps velocity, crit and enchantment mechanics. */
    public static double arrowBonus(ItemStack stack){
        if(!isRangedWeapon(stack)||stack.getCount()!=1)return 0;
        var d=BY_ID.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        int level=EquipmentReinforcement.level(stack),stage=EquipmentReinforcement.evolution(stack);
        var sockets=EquipmentRunestones.socket(stack);
        if(level<0||stage<0||!sockets.valid())return 0;
        double bonus=d.arrowBonus()+UPGRADE_FACTOR*(ReinforcementRules.weaponBonus(level)+EvolutionRules.weaponBonus(stage));
        for(var rune:sockets.runes())if(rune.family()==EquipmentRunestones.Family.PRECISION)bonus+=UPGRADE_FACTOR*rune.bonus();
        return Math.clamp(bonus,0,MAX_BONUS);
    }
    private static AbstractArrow enhanceArrow(AbstractArrow arrow,ItemStack weapon,Definition d){
        if(arrow==null||!(arrow.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
            ||!(arrow.getOwner() instanceof LivingEntity owner)||owner.level()!=level
            ||TournamentSuppression.limited(owner)||TournamentService.protectedEntity(owner)
            ||!isRangedWeapon(weapon)||!BuiltInRegistries.ITEM.getKey(weapon.getItem()).toString().equals(HuntersGates.ID+":"+d.id())
            ||arrow.getPersistentData().contains(APPLIED))return arrow;
        double base=arrow.getBaseDamage(),bonus=arrowBonus(weapon);
        if(!Double.isFinite(base)||base<0||!Double.isFinite(bonus)||bonus<=0||!Double.isFinite(base+bonus))return arrow;
        arrow.getPersistentData().putBoolean(APPLIED,true);
        arrow.setBaseDamage(base+bonus);
        return arrow;
    }
    private static void rangedTooltip(ItemStack stack,List<Component> lines){
        lines.add(Component.literal("Arrow base damage bonus: +"+arrowBonus(stack)).withStyle(ChatFormatting.AQUA));
        lines.add(Component.literal("Native ammunition and charge time; Precision sockets only.").withStyle(ChatFormatting.GRAY));
    }
    public static void register(IEventBus bus){ITEMS.register(bus);bus.addListener(RangedWeaponContent::tabs);}
    private static void tabs(BuildCreativeModeTabContentsEvent event){
        if(event.getTabKey().equals(CreativeModeTabs.COMBAT))WEAPONS.values().forEach(h->event.accept(h.get()));
        if(ModList.get().isLoaded("slrforge")&&event.getTabKey().equals(CreativeModeTabs.INGREDIENTS))
            PARTS.values().forEach(h->event.accept(h.get()));
    }
    private RangedWeaponContent(){}
}
