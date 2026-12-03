package com.huntersandgates.platform;

import com.google.gson.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;

/** Immutable bounded definitions. Family ids and effect compositions are data rather than enums. */
public final class PowerCatalog {
    public static final int MAX_ABILITIES_PER_FAMILY=64;
    /** Reviewed Sans root roster; logical nodes and other family budgets are unchanged. */
    public static final int MAX_SANS_ABILITIES=96;
    public enum Operator { PROJECTILE,BEAM,SUMMON,BARRIER,TRANSFORMATION,TELEPORT,DOMAIN,AURA,BUFF,DEBUFF,AUTOMATIC_DEFENSE,AREA_ATTACK,CHAIN,FORMATION,KINETIC_RELEASE,CONTROL,DASH,HEAL,REPAIR,ANCHOR,PORTAL,DECOY,COPY,COUNTER,REVIVE,PHASE,BONE_FIELD,FIELD,FIELD_ACTION,EXTENSION }
    public record Family(String id,String name,String category,int weight,boolean enabled,boolean automaticAwakening,String authority,
                         PowerPolicy.Rarity rarity,PowerPolicy.Availability defaultAvailability,
                         boolean restricted,boolean playerUse,boolean npcUse,boolean authorityEligible) {
        public Family(String id,String name,String category,int weight,boolean enabled,boolean automaticAwakening,String authority,
                      PowerPolicy.Rarity rarity,PowerPolicy.Availability defaultAvailability,boolean restricted,boolean playerUse,boolean npcUse){
            this(id,name,category,weight,enabled,automaticAwakening,authority,rarity,defaultAvailability,restricted,playerUse,npcUse,true);
        }
        public Family(String id,String name,String category,int weight,boolean enabled,boolean automaticAwakening,String authority) {
            this(id,name,category,weight,enabled,automaticAwakening,authority,PowerPolicy.Rarity.COMMON,PowerPolicy.Availability.SHARED,false,true,true);
        }
        public Family(String id,String name,String category,int weight,boolean enabled,String authority,PowerPolicy.Rarity rarity,PowerPolicy.Availability availability,boolean restricted,boolean playerUse,boolean npcUse) {
            this(id,name,category,weight,enabled,enabled,authority,rarity,availability,restricted,playerUse,npcUse);
        }
        public Family(String id,String name,String category,int weight,boolean enabled,String authority) {
            this(id,name,category,weight,enabled,enabled,authority,PowerPolicy.Rarity.COMMON,
                    PowerPolicy.Availability.SHARED,false,true,true);
        }
    }
    public record Step(Operator type,Map<String,JsonElement> parameters) {
        public double number(String key,double fallback) {var v=parameters.get(key);return v==null?fallback:v.getAsDouble();}
        public int integer(String key,int fallback) {return (int)number(key,fallback);}
        public String text(String key,String fallback) {var v=parameters.get(key);return v==null?fallback:v.getAsString();}
    }
    public record Ability(String id,String family,String name,String summary,String detail,String color,String cost,int cooldown,String tier,List<Step> steps,
                          PowerMastery requiredMastery) {
        public Ability(String id,String family,String name,String summary,String detail,String color,String cost,int cooldown,String tier,List<Step> steps) {
            this(id,family,name,summary,detail,color,cost,cooldown,tier,steps,PowerMastery.BEGINNER);
        }
        public Ability(String id,String family,String name,String summary,String detail,String color,String cost,int cooldown,List<Step> steps,PowerMastery mastery) {
            this(id,family,name,summary,detail,color,cost,cooldown,"awakening",steps,mastery);
        }
        public Ability(String id,String family,String name,String summary,String detail,String color,String cost,int cooldown,List<Step> steps) {
            this(id,family,name,summary,detail,color,cost,cooldown,"awakening",steps,PowerMastery.BEGINNER);
        }
    }
    public record Snapshot(Map<String,Family> families,Map<String,Ability> abilities) {
        public List<Family> enabledFamilies() {return families.values().stream().filter(Family::enabled).toList();}
        public List<Family> awakeningFamilies(){return families.values().stream().filter(f->f.enabled()&&f.automaticAwakening()).toList();}
    }
    private static final Pattern ID=Pattern.compile("[a-z][a-z0-9_]{0,79}");
    private static final Set<String> NUMBERS=Set.of("count","damage","speed","spread","lifetime","range","charge_ticks","duration_ticks","movement_speed","attack_damage","jumps","jump_range","falloff","interval_ticks","target_limit","damage_per_energy","radius","amplifier","capacity","pulse_ticks","health","reflection","heal","knockback","chance","lifesteal","self_cost","execute_bonus","undead_bonus","armor","attack_speed","knockback_resistance","slow_falling","cleanse","resistance","scale","strength","drain","amount","pierce","fire_ticks","frost_ticks","node_count","columns","spacing","firing_gap","height");
    private static String fingerprint;
    private static final Snapshot BUNDLED=load();
    private PowerCatalog() {}
    public static Snapshot get() {return BUNDLED;}
    public static String fingerprint(){return fingerprint;}
    private static Snapshot load() {
        try(var stream=PowerCatalog.class.getResourceAsStream("/data/huntersgates/powers/catalog.json")) {
            if(stream==null)throw new IllegalStateException("Missing power catalog");
            byte[] bytes=stream.readAllBytes();fingerprint=HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));
            return parse(JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject());
        }catch(java.io.IOException|java.security.NoSuchAlgorithmException e){throw new IllegalStateException("Cannot load power catalog",e);}
    }
    public static Snapshot parse(JsonObject root) {
        if(root.get("schema").getAsInt()!=1)throw new IllegalArgumentException("Unknown power schema");
        Map<String,Family> families=new LinkedHashMap<>();Map<String,Ability> abilities=new LinkedHashMap<>();Set<String> names=new HashSet<>();
        JsonArray fs=root.getAsJsonArray("families"),as=root.getAsJsonArray("abilities");
        if(fs.isEmpty()||fs.size()>256||as.size()>2048)throw new IllegalArgumentException("Catalog exceeds bounded capacity");
        for(JsonElement e:fs){
            JsonObject f=e.getAsJsonObject();String id=id(f,"id");int weight=f.get("awakening_weight").getAsInt();
            if(weight<1||weight>100000||f.get("maximum_strength_determined_by_rarity").getAsBoolean())throw new IllegalArgumentException("Rarity is frequency, never a strength ceiling");
            boolean enabled=flag(f,"enabled",false);
            Family def=new Family(id,text(f,"name",100),id(f,"category"),weight,enabled,flag(f,"automatic_awakening",enabled),id(f,"authority"),
                    f.has("rarity")?PowerPolicy.Rarity.valueOf(text(f,"rarity",24).toUpperCase(Locale.ROOT)):PowerPolicy.Rarity.COMMON,
                    f.has("default_availability")?PowerPolicy.Availability.valueOf(text(f,"default_availability",32).toUpperCase(Locale.ROOT)):PowerPolicy.Availability.SHARED,
                    flag(f,"restricted",false),flag(f,"player_use",true),flag(f,"npc_use",true),flag(f,"authority_eligible",false));
            if(families.putIfAbsent(id,def)!=null)throw new IllegalArgumentException("Duplicate family "+id);
        }
        for(JsonElement e:as){
            JsonObject a=e.getAsJsonObject();String id=id(a,"id"),family=id(a,"family");
            if(!families.containsKey(family))throw new IllegalArgumentException("Missing family "+family);
            String name=text(a,"name",100);if(!names.add(name.toLowerCase(Locale.ROOT)))throw new IllegalArgumentException("Duplicate native skill name");
            String cost=text(a,"cost",16);if(!Set.of("NOMINAL","LOW","MEDIUM","HIGH","APEX").contains(cost))throw new IllegalArgumentException("Unknown native mana band");
            if(!Set.of("BLACK","DARK_BLUE","DARK_GREEN","DARK_AQUA","DARK_RED","DARK_PURPLE","GOLD","GRAY","DARK_GRAY","BLUE","GREEN","AQUA","RED","LIGHT_PURPLE","YELLOW","WHITE").contains(text(a,"color",24)))throw new IllegalArgumentException("Unknown native text color");
            int cooldown=a.get("cooldown_ticks").getAsInt();if(cooldown<1||cooldown>72000)throw new IllegalArgumentException("Invalid cooldown");
            List<Step> steps=new ArrayList<>();JsonArray ops=a.getAsJsonArray("operators");
            if(ops.isEmpty()||ops.size()>8)throw new IllegalArgumentException("Invalid composition size");
            for(JsonElement op:ops){
                JsonObject o=op.getAsJsonObject();Operator type=Operator.valueOf(text(o,"type",40).toUpperCase(Locale.ROOT));Map<String,JsonElement> params=new LinkedHashMap<>();
                for(var param:o.entrySet())if(!param.getKey().equals("type")){
                    JsonElement value=param.getValue();if(type!=Operator.EXTENSION&&!value.isJsonPrimitive())throw new IllegalArgumentException("Nested/executable parameters are unsupported");
                    if(NUMBERS.contains(param.getKey())){
                        double n=value.getAsDouble();if(!Double.isFinite(n)||n<0||n>72000)throw new IllegalArgumentException("Invalid bounded parameter");
                        if(Set.of("range","radius").contains(param.getKey())&&n>(type==Operator.EXTENSION&&family.equals("sans")&&param.getKey().equals("range")?512:64))throw new IllegalArgumentException("Range exceeds loaded-area budget");
                        if(Set.of("count","jumps","target_limit").contains(param.getKey())&&(n<1||n>16||n!=Math.rint(n)))throw new IllegalArgumentException("Invalid effect count");
                        if(param.getKey().equals("speed")&&(n<=0||n>4))throw new IllegalArgumentException("Invalid speed");
                        if(Set.of("lifetime","duration_ticks","charge_ticks","interval_ticks","pulse_ticks").contains(param.getKey())&&(n<1||n>1200||n!=Math.rint(n)))throw new IllegalArgumentException("Invalid bounded lifetime");
                        if(Set.of("movement_speed","attack_damage","damage_per_energy").contains(param.getKey())&&n>4)throw new IllegalArgumentException("Attribute multiplier exceeds budget");
                        if(Set.of("falloff","reflection").contains(param.getKey())&&n>1)throw new IllegalArgumentException("Invalid ratio");
                        if(Set.of("damage","capacity","health").contains(param.getKey())&&n>1024)throw new IllegalArgumentException("Damage/health exceeds budget");
                        if(param.getKey().equals("heal")&&n>8)throw new IllegalArgumentException("Healing exceeds pulse budget");
                        if(param.getKey().equals("amplifier")&&(n>4||n!=Math.rint(n)))throw new IllegalArgumentException("Invalid effect amplifier");
                        if(Set.of("chance","lifesteal","execute_bonus","undead_bonus","knockback_resistance").contains(param.getKey())&&n>1)throw new IllegalArgumentException("Invalid combat ratio");
                        if(Set.of("fire_ticks","frost_ticks").contains(param.getKey())&&(n>200||n!=Math.rint(n)))throw new IllegalArgumentException("Invalid elemental duration");
                        if(param.getKey().equals("scale")&&(n<.5||n>3))throw new IllegalArgumentException("Invalid transformation scale");
                        if(param.getKey().equals("pierce")&&(n<1||n>4||n!=Math.rint(n)))throw new IllegalArgumentException("Invalid pierce count");
                        if(param.getKey().equals("node_count")&&(n<1||n>64||n!=Math.rint(n)))throw new IllegalArgumentException("Formation exceeds verified-node budget");
                        if(param.getKey().equals("columns")&&(n<1||n>16||n!=Math.rint(n)))throw new IllegalArgumentException("Invalid formation columns");
                        if(param.getKey().equals("spacing")&&(n<.5||n>2.5))throw new IllegalArgumentException("Invalid formation spacing");
                        if(param.getKey().equals("firing_gap")&&(n<1||n>8||n!=Math.rint(n)))throw new IllegalArgumentException("Invalid sequential firing gap");
                        if(param.getKey().equals("height")&&(n<1||n>8))throw new IllegalArgumentException("Invalid field height");
                        if(Set.of("strength","attack_speed").contains(param.getKey())&&n>2)throw new IllegalArgumentException("Invalid force/speed");
                        if(param.getKey().equals("armor")&&n>12||param.getKey().equals("amount")&&n>160||param.getKey().equals("self_cost")&&n>4||param.getKey().equals("drain")&&n>100)throw new IllegalArgumentException("Effect exceeds budget");
                    }else if(type!=Operator.EXTENSION&&!Set.of("visual","entity","effect","attribute","target","mode","formation","behavior","bone_pattern","model").contains(param.getKey()))throw new IllegalArgumentException("Unknown parameter "+param.getKey());
                    params.put(param.getKey(),value.deepCopy());
                }
                if(type==Operator.FIELD){
                    if(!family.equals("fire")||!params.containsKey("node_count")||params.get("node_count").getAsInt()>16)throw new IllegalArgumentException("Field requires reviewed Fire mechanics and a bounded allocation");
                    com.huntersandgates.formation.FieldLayout.Pattern.valueOf(params.getOrDefault("formation",new JsonPrimitive("pillar")).getAsString().toUpperCase(Locale.ROOT));
                    if(!Set.of("pillar","firebreak","crown","firestorm","primordial").contains(params.getOrDefault("mode",new JsonPrimitive("pillar")).getAsString()))throw new IllegalArgumentException("Unknown Fire field mode");
                    double radius=params.getOrDefault("radius",new JsonPrimitive(1.6)).getAsDouble();if(radius<.5||radius>4)throw new IllegalArgumentException("Field cell radius exceeds its collision budget");
                }
                if(type==Operator.FIELD_ACTION&&(!family.equals("fire")||!Set.of("kindle","warmth_transfer").contains(params.getOrDefault("mode",new JsonPrimitive("")).getAsString())))throw new IllegalArgumentException("Unreviewed field action");
                boolean armament=type==Operator.FORMATION&&params.getOrDefault("behavior",new JsonPrimitive("")).getAsString().equals("armament");
                boolean recall=type==Operator.FORMATION&&params.getOrDefault("behavior",new JsonPrimitive("")).getAsString().equals("arsenal_recall");
                if(armament||recall){
                    if(!family.equals("spirit_arsenal"))throw new IllegalArgumentException("Projected arsenal mechanics require their acquired family");
                    if(recall&&params.size()!=1)throw new IllegalArgumentException("Recall cannot allocate or refund projections");
                    if(armament){
                        if(!params.containsKey("node_count"))throw new IllegalArgumentException("Armament requires a conserved bounded allocation");
                        com.huntersandgates.formation.FormationLayout.Shape.valueOf(params.getOrDefault("formation",new JsonPrimitive("orbit")).getAsString().toUpperCase(Locale.ROOT));
                        String mode=params.getOrDefault("mode",new JsonPrimitive("volley")).getAsString();
                        if(!Set.of("guard","volley","pinning","parry","escort","citadel","dominion").contains(mode))throw new IllegalArgumentException("Unknown armament role");
                        if(mode.equals("dominion")&&params.get("node_count").getAsInt()>16)throw new IllegalArgumentException("Persistent weapons have a separate sixteen-blade budget");
                    }
                }
                if(type!=Operator.EXTENSION&&params.getOrDefault("mode",new JsonPrimitive("")).getAsString().equals("staggered_sweep")){
                    if(!family.equals("sans")||!id.equals(com.huntersandgates.families.sans.BlasterminationRules.ID)
                            ||type!=Operator.BEAM||!params.containsKey("node_count")
                            ||!params.getOrDefault("behavior",new JsonPrimitive("offense")).getAsString().equals("offense")
                            ||!com.huntersandgates.families.sans.BlasterminationRules.validTiming(
                                params.get("node_count").getAsInt(),params.getOrDefault("charge_ticks",new JsonPrimitive(30)).getAsInt(),
                                params.getOrDefault("duration_ticks",new JsonPrimitive(20)).getAsInt(),
                                params.getOrDefault("firing_gap",new JsonPrimitive(2)).getAsInt()))
                        throw new IllegalArgumentException("Staggered sweep requires reviewed Sans offense and overlapping bounded firing windows");
                }
                // Validate the fixed Cataclysm contract even when the node count
                // is absent, or a different operator tries to reuse its pattern.
                boolean cataclysmId=id.equals(com.huntersandgates.families.sans.SkeletalCataclysmRules.ID);
                boolean cataclysmPattern=type!=Operator.EXTENSION&&params.getOrDefault("bone_pattern",new JsonPrimitive("")).getAsString().equalsIgnoreCase("cataclysm");
                if(cataclysmId||cataclysmPattern){
                    if(!cataclysmId||!cataclysmPattern||!family.equals("sans")||type!=Operator.BONE_FIELD||ops.size()!=1
                            ||!params.getOrDefault("behavior",new JsonPrimitive("offense")).getAsString().equals("offense")
                            ||!params.getOrDefault("mode",new JsonPrimitive("none")).getAsString().equals("none")
                            ||!params.containsKey("node_count")||!params.containsKey("charge_ticks")||!params.containsKey("duration_ticks")
                            ||!com.huntersandgates.families.sans.SkeletalCataclysmRules.valid(
                                params.get("node_count").getAsInt(),params.get("charge_ticks").getAsInt(),params.get("duration_ticks").getAsInt()))
                        throw new IllegalArgumentException("Cataclysm requires its exact bounded three-wave geometry");
                }
                if(params.containsKey("node_count")&&type!=Operator.FIELD&&type!=Operator.EXTENSION&&!armament){
                    if(type!=Operator.BEAM&&type!=Operator.BONE_FIELD)throw new IllegalArgumentException("Formation requires a shared controller");
                    if(type==Operator.BONE_FIELD){
                        if(!family.equals("sans"))throw new IllegalArgumentException("Bone fields require the reviewed Sans model and rules");
                        com.huntersandgates.formation.BoneLayout.Pattern.valueOf(params.getOrDefault("bone_pattern",new JsonPrimitive("spikes")).getAsString().toUpperCase(Locale.ROOT));
                        if(!Set.of("none","root").contains(params.getOrDefault("mode",new JsonPrimitive("none")).getAsString()))throw new IllegalArgumentException("Unknown bone control mode");
                    }else{
                        com.huntersandgates.formation.FormationLayout.Shape.valueOf(params.getOrDefault("formation",new JsonPrimitive("wall")).getAsString().toUpperCase(Locale.ROOT));
                        com.huntersandgates.formation.FormationLayout.Mode.valueOf(params.getOrDefault("mode",new JsonPrimitive("parallel")).getAsString().toUpperCase(Locale.ROOT));
                    }
                    String behavior=params.getOrDefault("behavior",new JsonPrimitive("offense")).getAsString();
                    if(!Set.of("offense","shield","counter","absolute_judgment").contains(behavior))throw new IllegalArgumentException("Unknown formation behavior");
                    if(behavior.equals("absolute_judgment")&&(!family.equals("sans")||type!=Operator.BEAM||params.get("node_count").getAsInt()>16))
                        throw new IllegalArgumentException("Coordinated autonomy requires reviewed Sans mechanics and a separate sixteen-node limit");
                }
                if(params.containsKey("behavior")&&!params.containsKey("node_count")&&!recall&&type!=Operator.EXTENSION)throw new IllegalArgumentException("Formation behavior requires a shared controller");
                if(type==Operator.BONE_FIELD&&!params.containsKey("node_count")||params.containsKey("bone_pattern")&&type!=Operator.BONE_FIELD&&type!=Operator.EXTENSION)throw new IllegalArgumentException("Bone field requires a bounded node allocation");
                if(type!=Operator.EXTENSION&&params.containsKey("model")&&(type!=Operator.SUMMON||!Set.of("wolf","stag").contains(params.get("model").getAsString())
                        ||!params.getOrDefault("entity",new JsonPrimitive("")).getAsString().equals("huntersgates:power_summon")))throw new IllegalArgumentException("Creature model requires a reviewed leased summon");
                if(type==Operator.SUMMON&&params.getOrDefault("entity",new JsonPrimitive("")).getAsString().equals("huntersgates:power_summon")&&!params.containsKey("model"))throw new IllegalArgumentException("Custom summon needs a reviewed model");
                var step=new Step(type,Collections.unmodifiableMap(params));
                if(type==Operator.EXTENSION)com.huntersandgates.platform.extensions.FamilyExtensionData.validate(family,step);
                else if(params.containsKey("handler"))throw new IllegalArgumentException("Handler key requires a typed family extension");
                steps.add(step);
            }
            String tier=a.has("tier")?text(a,"tier",20):"awakening";
            if(!Set.of("awakening","mastery","signature","transcendence","authority").contains(tier))throw new IllegalArgumentException("Unknown progression tier");
            if(tier.equals("authority")&&!families.get(family).authorityEligible())throw new IllegalArgumentException("Authority technique requires an eligible family: "+family);
            Ability def=new Ability(id,family,name,text(a,"summary",300),text(a,"detail",600),text(a,"color",24),cost,cooldown,tier,List.copyOf(steps),
                    a.has("npc_mastery")?PowerMastery.valueOf(text(a,"npc_mastery",24).toUpperCase(Locale.ROOT)):PowerMastery.BEGINNER);
            if(abilities.putIfAbsent(id,def)!=null)throw new IllegalArgumentException("Duplicate ability "+id);
        }
        if(families.values().stream().noneMatch(Family::enabled))throw new IllegalArgumentException("No enabled awakening families");
        if(families.values().stream().noneMatch(f->f.enabled()&&f.automaticAwakening()))throw new IllegalArgumentException("No automatic awakening families configured");
        for(Family f:families.values())if(f.enabled()&&abilities.values().stream().noneMatch(a->a.family().equals(f.id())))throw new IllegalArgumentException("Enabled family has no abilities: "+f.id());
        for(Family f:families.values())if(abilities.values().stream().filter(a->a.family().equals(f.id())).count()>(f.id().equals("sans")?MAX_SANS_ABILITIES:MAX_ABILITIES_PER_FAMILY))throw new IllegalArgumentException("Family exceeds bounded technique catalogue: "+f.id());
        return new Snapshot(Collections.unmodifiableMap(families),Collections.unmodifiableMap(abilities));
    }
    private static String id(JsonObject o,String key){String v=text(o,key,80);if(!ID.matcher(v).matches())throw new IllegalArgumentException("Invalid stable id");return v;}
    private static boolean flag(JsonObject object,String key,boolean fallback) {
        if(!object.has(key))return fallback;
        if(!object.get(key).isJsonPrimitive()||!object.getAsJsonPrimitive(key).isBoolean())throw new IllegalArgumentException("Invalid boolean "+key);
        return object.get(key).getAsBoolean();
    }
    private static String text(JsonObject o,String key,int max){
        if(!o.has(key)||!o.get(key).isJsonPrimitive())throw new IllegalArgumentException("Missing field "+key);
        String value=o.get(key).getAsString();if(value.isBlank()||value.length()>max)throw new IllegalArgumentException("Invalid field "+key);return value;
    }
}
