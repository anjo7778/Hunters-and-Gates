package com.huntersandgates.equipment;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Paid permanent, grade-aware sockets. Legacy single-string stacks remain valid. */
public final class EquipmentRunestones {
    public static final String SOCKET_KEY="huntersgates:equipment_runestone";
    public static final String SOCKETS_KEY="huntersgates:equipment_runestones";
    public static final int BASE_XP=8,MAX_SOCKETS=4;
    public enum Family {
        PRECISION("weapon","minecraft:arrow","Attack damage",AttributeModifier.Operation.ADD_VALUE),
        PROTECTION("armor","huntersgates:mithril_ingot","Armor toughness",AttributeModifier.Operation.ADD_VALUE),
        SWIFTNESS("armor","minecraft:feather","Base movement speed",AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
        FURY("weapon","minecraft:blaze_rod","Attack speed",AttributeModifier.Operation.ADD_VALUE),
        IMPACT("weapon","minecraft:piston","Attack knockback",AttributeModifier.Operation.ADD_VALUE),
        BULWARK("armor","minecraft:iron_block","Armor",AttributeModifier.Operation.ADD_VALUE),
        VITALITY("armor","minecraft:golden_apple","Maximum health",AttributeModifier.Operation.ADD_VALUE),
        TENACITY("armor","minecraft:obsidian","Knockback resistance",AttributeModifier.Operation.ADD_VALUE),
        FEATHERFALL("boots","minecraft:phantom_membrane","Safe fall distance",AttributeModifier.Operation.ADD_VALUE),
        LEAP("boots","minecraft:rabbit_foot","Jump strength",AttributeModifier.Operation.ADD_VALUE);
        final String kind,catalyst,label;
        final AttributeModifier.Operation operation;
        Family(String kind,String catalyst,String label,AttributeModifier.Operation operation){
            this.kind=kind;this.catalyst=catalyst;this.label=label;this.operation=operation;
        }
        Holder<Attribute> attribute(){return switch(this){
            case PRECISION -> Attributes.ATTACK_DAMAGE;
            case PROTECTION -> Attributes.ARMOR_TOUGHNESS;
            case SWIFTNESS -> Attributes.MOVEMENT_SPEED;
            case FURY -> Attributes.ATTACK_SPEED;
            case IMPACT -> Attributes.ATTACK_KNOCKBACK;
            case BULWARK -> Attributes.ARMOR;
            case VITALITY -> Attributes.MAX_HEALTH;
            case TENACITY -> Attributes.KNOCKBACK_RESISTANCE;
            case FEATHERFALL -> Attributes.SAFE_FALL_DISTANCE;
            case LEAP -> Attributes.JUMP_STRENGTH;
        };}
    }
    public enum Rune {
        PRECISION(Family.PRECISION,"precision",EquipmentPriceRules.Grade.C,"RARE",1,8,"sololeveling:mana_crystal_c"),
        PRECISION_B(Family.PRECISION,"precision_b",EquipmentPriceRules.Grade.B,"RARE",1.5,10,"sololeveling:mana_crystal_b"),
        PRECISION_A(Family.PRECISION,"precision_a",EquipmentPriceRules.Grade.A,"EPIC",2,14,"sololeveling:mana_crystal_a"),
        PRECISION_S(Family.PRECISION,"precision_s",EquipmentPriceRules.Grade.S,"LEGENDARY",2.5,18,"sololeveling:mana_crystal_s"),
        PRECISION_X(Family.PRECISION,"precision_x",EquipmentPriceRules.Grade.X,"MYTHICAL",3,24,"huntersgates:mana_crystal_x"),
        PROTECTION(Family.PROTECTION,"protection",EquipmentPriceRules.Grade.C,"RARE",0.5,8,"sololeveling:mana_crystal_c"),
        PROTECTION_B(Family.PROTECTION,"protection_b",EquipmentPriceRules.Grade.B,"RARE",0.75,10,"sololeveling:mana_crystal_b"),
        PROTECTION_A(Family.PROTECTION,"protection_a",EquipmentPriceRules.Grade.A,"EPIC",1,14,"sololeveling:mana_crystal_a"),
        PROTECTION_S(Family.PROTECTION,"protection_s",EquipmentPriceRules.Grade.S,"LEGENDARY",1.25,18,"sololeveling:mana_crystal_s"),
        PROTECTION_X(Family.PROTECTION,"protection_x",EquipmentPriceRules.Grade.X,"MYTHICAL",1.5,24,"huntersgates:mana_crystal_x"),
        SWIFTNESS(Family.SWIFTNESS,"swiftness",EquipmentPriceRules.Grade.C,"RARE",0.025,8,"sololeveling:mana_crystal_c"),
        SWIFTNESS_B(Family.SWIFTNESS,"swiftness_b",EquipmentPriceRules.Grade.B,"RARE",0.0375,10,"sololeveling:mana_crystal_b"),
        SWIFTNESS_A(Family.SWIFTNESS,"swiftness_a",EquipmentPriceRules.Grade.A,"EPIC",0.05,14,"sololeveling:mana_crystal_a"),
        SWIFTNESS_S(Family.SWIFTNESS,"swiftness_s",EquipmentPriceRules.Grade.S,"LEGENDARY",0.0625,18,"sololeveling:mana_crystal_s"),
        SWIFTNESS_X(Family.SWIFTNESS,"swiftness_x",EquipmentPriceRules.Grade.X,"MYTHICAL",0.075,24,"huntersgates:mana_crystal_x"),
        FURY(Family.FURY,"fury",EquipmentPriceRules.Grade.C,"RARE",0.08,8,"sololeveling:mana_crystal_c"),
        FURY_B(Family.FURY,"fury_b",EquipmentPriceRules.Grade.B,"RARE",0.12,10,"sololeveling:mana_crystal_b"),
        FURY_A(Family.FURY,"fury_a",EquipmentPriceRules.Grade.A,"EPIC",0.16,14,"sololeveling:mana_crystal_a"),
        FURY_S(Family.FURY,"fury_s",EquipmentPriceRules.Grade.S,"LEGENDARY",0.2,18,"sololeveling:mana_crystal_s"),
        FURY_X(Family.FURY,"fury_x",EquipmentPriceRules.Grade.X,"MYTHICAL",0.24,24,"huntersgates:mana_crystal_x"),
        IMPACT(Family.IMPACT,"impact",EquipmentPriceRules.Grade.C,"RARE",0.15,8,"sololeveling:mana_crystal_c"),
        IMPACT_B(Family.IMPACT,"impact_b",EquipmentPriceRules.Grade.B,"RARE",0.225,10,"sololeveling:mana_crystal_b"),
        IMPACT_A(Family.IMPACT,"impact_a",EquipmentPriceRules.Grade.A,"EPIC",0.3,14,"sololeveling:mana_crystal_a"),
        IMPACT_S(Family.IMPACT,"impact_s",EquipmentPriceRules.Grade.S,"LEGENDARY",0.375,18,"sololeveling:mana_crystal_s"),
        IMPACT_X(Family.IMPACT,"impact_x",EquipmentPriceRules.Grade.X,"MYTHICAL",0.45,24,"huntersgates:mana_crystal_x"),
        BULWARK(Family.BULWARK,"bulwark",EquipmentPriceRules.Grade.C,"RARE",0.5,8,"sololeveling:mana_crystal_c"),
        BULWARK_B(Family.BULWARK,"bulwark_b",EquipmentPriceRules.Grade.B,"RARE",0.75,10,"sololeveling:mana_crystal_b"),
        BULWARK_A(Family.BULWARK,"bulwark_a",EquipmentPriceRules.Grade.A,"EPIC",1,14,"sololeveling:mana_crystal_a"),
        BULWARK_S(Family.BULWARK,"bulwark_s",EquipmentPriceRules.Grade.S,"LEGENDARY",1.25,18,"sololeveling:mana_crystal_s"),
        BULWARK_X(Family.BULWARK,"bulwark_x",EquipmentPriceRules.Grade.X,"MYTHICAL",1.5,24,"huntersgates:mana_crystal_x"),
        VITALITY(Family.VITALITY,"vitality",EquipmentPriceRules.Grade.C,"RARE",1,8,"sololeveling:mana_crystal_c"),
        VITALITY_B(Family.VITALITY,"vitality_b",EquipmentPriceRules.Grade.B,"RARE",1.5,10,"sololeveling:mana_crystal_b"),
        VITALITY_A(Family.VITALITY,"vitality_a",EquipmentPriceRules.Grade.A,"EPIC",2,14,"sololeveling:mana_crystal_a"),
        VITALITY_S(Family.VITALITY,"vitality_s",EquipmentPriceRules.Grade.S,"LEGENDARY",2.5,18,"sololeveling:mana_crystal_s"),
        VITALITY_X(Family.VITALITY,"vitality_x",EquipmentPriceRules.Grade.X,"MYTHICAL",3,24,"huntersgates:mana_crystal_x"),
        TENACITY(Family.TENACITY,"tenacity",EquipmentPriceRules.Grade.C,"RARE",0.025,8,"sololeveling:mana_crystal_c"),
        TENACITY_B(Family.TENACITY,"tenacity_b",EquipmentPriceRules.Grade.B,"RARE",0.0375,10,"sololeveling:mana_crystal_b"),
        TENACITY_A(Family.TENACITY,"tenacity_a",EquipmentPriceRules.Grade.A,"EPIC",0.05,14,"sololeveling:mana_crystal_a"),
        TENACITY_S(Family.TENACITY,"tenacity_s",EquipmentPriceRules.Grade.S,"LEGENDARY",0.0625,18,"sololeveling:mana_crystal_s"),
        TENACITY_X(Family.TENACITY,"tenacity_x",EquipmentPriceRules.Grade.X,"MYTHICAL",0.075,24,"huntersgates:mana_crystal_x"),
        FEATHERFALL(Family.FEATHERFALL,"featherfall",EquipmentPriceRules.Grade.C,"RARE",0.6,8,"sololeveling:mana_crystal_c"),
        FEATHERFALL_B(Family.FEATHERFALL,"featherfall_b",EquipmentPriceRules.Grade.B,"RARE",0.9,10,"sololeveling:mana_crystal_b"),
        FEATHERFALL_A(Family.FEATHERFALL,"featherfall_a",EquipmentPriceRules.Grade.A,"EPIC",1.2,14,"sololeveling:mana_crystal_a"),
        FEATHERFALL_S(Family.FEATHERFALL,"featherfall_s",EquipmentPriceRules.Grade.S,"LEGENDARY",1.5,18,"sololeveling:mana_crystal_s"),
        FEATHERFALL_X(Family.FEATHERFALL,"featherfall_x",EquipmentPriceRules.Grade.X,"MYTHICAL",1.8,24,"huntersgates:mana_crystal_x"),
        LEAP(Family.LEAP,"leap",EquipmentPriceRules.Grade.C,"RARE",0.02,8,"sololeveling:mana_crystal_c"),
        LEAP_B(Family.LEAP,"leap_b",EquipmentPriceRules.Grade.B,"RARE",0.03,10,"sololeveling:mana_crystal_b"),
        LEAP_A(Family.LEAP,"leap_a",EquipmentPriceRules.Grade.A,"EPIC",0.04,14,"sololeveling:mana_crystal_a"),
        LEAP_S(Family.LEAP,"leap_s",EquipmentPriceRules.Grade.S,"LEGENDARY",0.05,18,"sololeveling:mana_crystal_s"),
        LEAP_X(Family.LEAP,"leap_x",EquipmentPriceRules.Grade.X,"MYTHICAL",0.06,24,"huntersgates:mana_crystal_x"),
        PRECISION_OMEGA(Family.PRECISION,"precision_omega",EquipmentPriceRules.Grade.OMEGA,"MYTHICAL",4.5,30,""),
        FURY_OMEGA(Family.FURY,"fury_omega",EquipmentPriceRules.Grade.OMEGA,"MYTHICAL",0.32,30,""),
        PROTECTION_OMEGA(Family.PROTECTION,"protection_omega",EquipmentPriceRules.Grade.OMEGA,"MYTHICAL",2,30,""),
        VITALITY_GOD(Family.VITALITY,"vitality_god",EquipmentPriceRules.Grade.GOD,"DIVINE",4,36,""),
        SWIFTNESS_GOD(Family.SWIFTNESS,"swiftness_god",EquipmentPriceRules.Grade.GOD,"DIVINE",0.1,36,"");
        private final Family family;
        private final String id,rarity,crystal;
        private final EquipmentPriceRules.Grade grade;
        private final double bonus;
        private final int xp;
        Rune(Family family,String id,EquipmentPriceRules.Grade grade,String rarity,double bonus,int xp,String crystal){
            this.family=family;this.id=id;this.grade=grade;this.rarity=rarity;this.bonus=bonus;this.xp=xp;this.crystal=crystal;
        }
        public String id(){return id;}
        public Family family(){return family;}
        public EquipmentPriceRules.Grade grade(){return grade;}
        public String rarity(){return rarity;}
        public double bonus(){return bonus;}
        public int xp(){return xp;}
        public String catalyst(){return family.catalyst;}
        public String crystal(){return crystal;}
        public boolean ordinary(){return !grade.discoveryOnly();}
        public Holder<Attribute> attribute(){return family.attribute();}
        public AttributeModifier.Operation operation(){return family.operation;}
        public boolean supports(GearProfiles.Profile profile){
            if(profile==null||!profile.reinforceable())return false;
            if(RangedWeaponContent.isRangedId(profile.id())&&family!=Family.PRECISION)return false;
            boolean kind=family.kind.equals("weapon")?profile.weapon():
                profile.armor()&&(!family.kind.equals("boots")||profile.id().endsWith("_boots"));
            if(!kind)return false;
            // C-grade baseline remains usable on earlier reviewed gear, as before.
            try{return grade==EquipmentPriceRules.Grade.C||EquipmentPriceRules.Grade.valueOf(profile.grade()).ordinal()>=grade.ordinal();}
            catch(IllegalArgumentException invalid){return false;}
        }
        public boolean legacyItem(){return this==PRECISION||this==PROTECTION||this==SWIFTNESS;}
        public Item item(){return switch(this){
            case PRECISION -> EquipmentContent.PRECISION_RUNESTONE.get();
            case PROTECTION -> EquipmentContent.PROTECTION_RUNESTONE.get();
            case SWIFTNESS -> EquipmentContent.SWIFTNESS_RUNESTONE.get();
            default -> RankedRunestoneContent.item(this);
        };}
        public boolean isItem(ItemStack stack){return stack!=null&&stack.is(item());}
        public String description(){
            String amount=operation()==AttributeModifier.Operation.ADD_MULTIPLIED_BASE?
                String.format(Locale.ROOT,"+%.2f%%",bonus*100):"+"+bonus;
            return name().replace('_',' ')+": "+amount+" "+family.label+" ("+family.kind+")";
        }
    }
    private static final Map<String,Rune> INDEX=Arrays.stream(Rune.values())
        .collect(java.util.stream.Collectors.toUnmodifiableMap(Rune::id,r->r));
    public static Optional<Rune> reagent(ItemStack stack){
        if(stack==null||stack.isEmpty())return Optional.empty();
        var key=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        if(!key.getNamespace().equals("huntersgates")||!key.getPath().endsWith("_runestone"))return Optional.empty();
        var rune=INDEX.get(key.getPath().substring(0,key.getPath().length()-"_runestone".length()));
        return rune!=null&&rune.isItem(stack)?Optional.of(rune):Optional.empty();
    }
    public record Socket(boolean valid,List<Rune> runes){
        public Socket{runes=List.copyOf(runes);}
        /** Legacy single-socket callers still see the first rune. */
        public Rune rune(){return runes.isEmpty()?null:runes.getFirst();}
    }
    private static Socket invalid(){return new Socket(false,List.of());}
    public static int capacity(GearProfiles.Profile profile){
        if(profile==null||!profile.reinforceable())return 0;
        return switch(profile.rarity()){
            case "COMMON","UNCOMMON" -> 1;
            case "RARE","EPIC" -> 2;
            case "LEGENDARY","MYTHICAL" -> 3;
            case "UNIQUE","DIVINE" -> 4;
            default -> 0;
        };
    }
    public static Socket socket(ItemStack stack){
        if(stack==null)return invalid();
        var data=stack.get(DataComponents.CUSTOM_DATA);
        if(data==null||!data.contains(SOCKET_KEY)&&!data.contains(SOCKETS_KEY))return new Socket(true,List.of());
        var profile=GearProfiles.find(stack).orElse(null);
        if(profile==null||stack.getCount()!=1||!stack.isDamageableItem())return invalid();
        var tag=data.copyTag();var names=new ArrayList<String>();
        if(tag.contains(SOCKET_KEY)&&tag.contains(SOCKETS_KEY))return invalid();
        if(tag.contains(SOCKET_KEY)){
            if(!tag.contains(SOCKET_KEY,Tag.TAG_STRING))return invalid();
            names.add(tag.getString(SOCKET_KEY));
        }else{
            if(!tag.contains(SOCKETS_KEY,Tag.TAG_LIST))return invalid();
            var list=(ListTag)tag.get(SOCKETS_KEY);
            if(list.size()<2||list.size()>MAX_SOCKETS||list.getElementType()!=Tag.TAG_STRING)return invalid();
            for(int i=0;i<list.size();i++)names.add(list.getString(i));
        }
        if(names.size()>capacity(profile))return invalid();
        var result=new ArrayList<Rune>();
        var families=EnumSet.noneOf(Family.class);
        for(String name:names){
            var rune=INDEX.get(name);
            if(rune==null||!rune.supports(profile)||!families.add(rune.family()))return invalid();
            result.add(rune);
        }
        return new Socket(true,result);
    }
    public static boolean eligible(ItemStack stack){
        return stack!=null&&stack.getCount()==1&&stack.isDamageableItem()
            &&GearProfiles.find(stack).filter(GearProfiles.Profile::reinforceable).isPresent();
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void anvil(AnvilUpdateEvent event){
        var rune=reagent(event.getRight()).orElse(null);
        if(rune==null||!eligible(event.getLeft())||event.isCanceled()||!event.getOutput().isEmpty())return;
        var left=event.getLeft();
        var profile=GearProfiles.find(left).orElseThrow();
        var socket=socket(left);
        String name=event.getName();
        boolean rename=name!=null&&!name.equals(left.getHoverName().getString())
            &&(!name.isBlank()||left.has(DataComponents.CUSTOM_NAME));
        long prior=event.getCost();
        if(!socket.valid()||socket.runes().size()>=capacity(profile)||!rune.supports(profile)
            ||socket.runes().stream().anyMatch(old->old.family()==rune.family())||rename
            ||EquipmentReinforcement.level(left)<0||EquipmentReinforcement.evolution(left)<0
            ||prior<0||prior>ReinforcementRules.MAX_ANVIL_COST-rune.xp()){
            event.setCanceled(true);return;
        }
        var next=new ArrayList<>(socket.runes());next.add(rune);
        var output=left.copy();
        CustomData.update(DataComponents.CUSTOM_DATA,output,tag->{
            tag.remove(SOCKET_KEY);tag.remove(SOCKETS_KEY);
            if(next.size()==1)tag.putString(SOCKET_KEY,rune.id());
            else{
                var list=new ListTag();for(var installed:next)list.add(StringTag.valueOf(installed.id()));
                tag.put(SOCKETS_KEY,list);
            }
        });
        event.setOutput(output);event.setCost((int)prior+rune.xp());event.setMaterialCost(1);
    }
    public static ResourceLocation modifierId(GearProfiles.Profile profile){
        return ResourceLocation.fromNamespaceAndPath("huntersgates","runestone/"+ResourceLocation.parse(profile.id()).getPath());
    }
    public static ResourceLocation modifierId(GearProfiles.Profile profile,Rune rune,int index){
        return index==0?modifierId(profile):ResourceLocation.fromNamespaceAndPath("huntersgates",
            "runestone/"+ResourceLocation.parse(profile.id()).getPath()+"/"+rune.family().name().toLowerCase(Locale.ROOT));
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void attributes(ItemAttributeModifierEvent event){
        var stack=event.getItemStack();
        if(!eligible(stack)||RangedWeaponContent.isRangedWeapon(stack)||EquipmentReinforcement.level(stack)<0||EquipmentReinforcement.evolution(stack)<0)return;
        var socket=socket(stack);
        if(!socket.valid()||socket.runes().isEmpty())return;
        var profile=GearProfiles.find(stack).orElseThrow();
        var slot=profile.weapon()?EquipmentSlotGroup.MAINHAND:
            EquipmentSlotGroup.bySlot(((ArmorItem)stack.getItem()).getEquipmentSlot());
        for(int i=0;i<socket.runes().size();i++){
            var rune=socket.runes().get(i);
            event.replaceModifier(rune.attribute(),new AttributeModifier(modifierId(profile,rune,i),rune.bonus(),rune.operation()),slot);
        }
    }
    @SubscribeEvent public static void tooltip(ItemTooltipEvent event){
        var stack=event.getItemStack();var rune=reagent(stack).orElse(null);
        if(rune!=null){
            event.getToolTip().add(Component.literal("Equipment grade: "+rune.grade()+" | "+rune.rarity()).withStyle(ChatFormatting.AQUA));
            event.getToolTip().add(Component.literal("Anvil: empty compatible socket, "+rune.xp()+"+ XP levels").withStyle(ChatFormatting.GRAY));
            event.getToolTip().add(Component.literal(rune.description()).withStyle(ChatFormatting.AQUA));
            event.getToolTip().add(Component.literal("Permanent; one rune per effect family.").withStyle(ChatFormatting.DARK_GRAY));
            if(!rune.ordinary())event.getToolTip().add(Component.literal("Exceptional discovery only.").withStyle(ChatFormatting.GOLD));
            return;
        }
        if(!eligible(stack))return;
        var socket=socket(stack);
        if(!socket.valid()){event.getToolTip().add(Component.literal("Invalid runestone data").withStyle(ChatFormatting.RED));return;}
        event.getToolTip().add(Component.literal("Rune sockets: "+socket.runes().size()+" / "+capacity(GearProfiles.find(stack).orElseThrow())).withStyle(ChatFormatting.GRAY));
        for(var installed:socket.runes()){
            String text=RangedWeaponContent.isRangedWeapon(stack)
                ?installed.name().replace('_',' ')+": +"+installed.bonus()*RangedWeaponContent.UPGRADE_FACTOR+" arrow base damage"
                :installed.description();
            event.getToolTip().add(Component.literal(text).withStyle(ChatFormatting.AQUA));
        }
    }
    private EquipmentRunestones(){}
}
