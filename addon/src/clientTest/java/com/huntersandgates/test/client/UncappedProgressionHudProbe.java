package com.huntersandgates.test.client;

import com.huntersandgates.progression.NativeStatProjectionConfig;
import com.huntersandgates.progression.SharedProgressionWorldPolicy;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.solocraft.api.HunterMana;
import net.solocraft.init.SololevelingModItems;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.procedures.MaxXPProcedure;
import net.solocraft.procedures.ReturnSPProcedure;

/** Test-only native SLS rendering and UIElement -> native packet -> real allocation.
 * Controlled state is fully restored. This is not an earned-level or mouse-raycast claim. */
public final class UncappedProgressionHudProbe {
    public static final int[] LEVELS={10,50,100,250,1000,10000,100000,1000000};
    private static final String MANAGER="com.nexs.sls.client.hud.SystemHudManager";
    private static final String STATUS="com.nexs.sls.client.hud.StatusWindow";
    private static final Map<String,String> DRAWN=new LinkedHashMap<>();
    private static final Map<String,Map<String,Object>> FITTED=new LinkedHashMap<>();
    private static boolean active;
    private static int draws;
    private static Object rendered;
    private final Minecraft mc;
    private final SlrSystemRoutingProbe routing;
    private final Map<String,Object> rows=new LinkedHashMap<>();
    private final Map<EquipmentSlot,ItemStack> gear=new java.util.EnumMap<>(EquipmentSlot.class);
    private Snapshot snapshot;
    private net.minecraft.nbt.Tag refreshExpiry,refreshFull;
    private boolean priorEnabled,restored;
    private int priorGuiScale;
    private net.minecraft.client.CameraType priorCamera;
    private float originalHealth;
    private double originalHealthBase,originalAttackBase,originalArmorBase;
    private volatile int level;
    private volatile String expectedPoints;
    private volatile double bank;

    private record Snapshot(double level,double previous,double xp,double maxXp,double points,
            double strength,double agility,double perception,double vitality,double intelligence,double durability,
            double mana,double mp,boolean system,double job,double rank) {}
    public UncappedProgressionHudProbe(Minecraft mc,SlrSystemRoutingProbe routing){this.mc=mc;this.routing=routing;}
    private static void require(boolean value,String message){if(!value)throw new IllegalStateException(message);}
    private static SololevelingModVariables.PlayerVariables state(net.minecraft.world.entity.Entity p){
        return p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
    }
    public static boolean active(){return active;}
    public static void fitted(Object window,String text,int pixels,float scale,float maximum){
        if(!active||!window.getClass().getName().equals(STATUS))return;
        var labels=Map.of("STR:","strength","AGI:","agility","PER:","perception","VIT:","vitality","INT:","intelligence","SP:","points");
        labels.forEach((label,field)->{if(text.contains(label)){
            double width=(double)pixels*scale;
            require(pixels>0&&Float.isFinite(scale)&&scale>0&&Float.isFinite(maximum)&&maximum>0
                    &&width<=maximum+1e-6,"Actual native glyphs overflow their allocated cell: "+text);
            FITTED.put(field,Map.of("text",text,"glyph_pixels",pixels,"scale",scale,"width",width,"maximum",maximum));
        }});
    }
    public static void text(String field,String value){if(active)DRAWN.put(field,value);}
    public static void rendered(Object window){if(active&&window!=null&&window.getClass().getName().equals(STATUS)){rendered=window;draws++;}}

    void snapshot(ServerPlayer p){
        require(snapshot==null,"Progression HUD fixture reused");
        var s=state(p);
        snapshot=new Snapshot(s.Level,s.prevLevel,s.Xp,s.MaxXP,s.SkillPoints,s.Strength,s.Speed,s.perception,
                s.Vitality,s.Intelligence,s.Durability,s.Mana,s.MP,s.Player,s.JOB,s.HunterRank);
        priorEnabled=NativeStatProjectionConfig.ENABLED.get();
        originalHealth=p.getHealth();
        originalHealthBase=p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).getBaseValue();
        originalAttackBase=p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).getBaseValue();
        originalArmorBase=p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).getBaseValue();
        for(var slot:java.util.List.of(EquipmentSlot.MAINHAND,EquipmentSlot.OFFHAND,EquipmentSlot.HEAD,
                EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET))gear.put(slot,p.getItemBySlot(slot).copy());
        NativeStatProjectionConfig.ENABLED.set(true);
        for(var slot:gear.keySet())p.setItemSlot(slot,ItemStack.EMPTY);
        // Armor has its own real paid upkeep. Use the native regen lock instead.
        var data=p.getPersistentData();
        refreshExpiry=data.get("cd_mana_refresh");refreshFull=data.get("slr_cd_full_mana_refresh");
        if(refreshExpiry!=null)refreshExpiry=refreshExpiry.copy();
        if(refreshFull!=null)refreshFull=refreshFull.copy();
        s.Player=true;s.syncPlayerVariables(p);
        PacketDistributor.sendToPlayer(p,new SharedProgressionWorldPolicy.Sync(1));
    }
    void prepareClient(){
        require(snapshot!=null&&mc.screen==null,"Progression HUD requires gameplay focus; screen="+(mc.screen==null?"none":mc.screen.getClass().getName()));
        priorGuiScale=mc.options.guiScale().get();mc.options.guiScale().set(2);mc.resizeDisplay();
        priorCamera=mc.options.getCameraType();mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        routing.close();active=true;
    }
    void checkpoint(ServerPlayer p,int value){
        require(snapshot!=null&&!restored,"No live progression HUD fixture");
        level=value;bank=6_000_000_003d;
        var s=state(p);s.Level=value;s.prevLevel=value;s.Xp=.125;s.SkillPoints=bank;
        s.Strength=value;s.Speed=value;s.perception=value;s.Vitality=value;s.Intelligence=value;s.Durability=value;
        s.Mana=HunterMana.maximum(p);s.MP=123;
        net.solocraft.util.CooldownManager.setFullDuration(p,"mana_refresh",1200);
        MaxXPProcedure.execute(p.level(),p);s.syncPlayerVariables(p);
        expectedPoints=ReturnSPProcedure.execute(p);
    }
    boolean synchronizedCheckpoint(){
        if(mc.player==null||!SharedProgressionWorldPolicy.active())return false;
        var s=state(mc.player);
        return s.Player&&s.Level==level&&s.SkillPoints==bank&&s.perception==level&&s.Xp==.125&&s.MaxXP==16L*level+8;
    }
    void beginWindow(){
        require(synchronizedCheckpoint()&&mc.options.guiScale().get()==2,"Native HUD checkpoint and GUI scale 2 must synchronize");
        // Clear only fixture-generated presentation noise before observing the
        // actual native window; all normal HUD owners remain enabled.
        mc.gui.getChat().clearMessages(true);mc.getToasts().clear();
        routing.beginKey();DRAWN.clear();FITTED.clear();rendered=null;draws=0;
    }
    boolean drawn(){
        return synchronizedCheckpoint()&&routing.ready()&&rendered!=null&&draws>=2
                &&DRAWN.keySet().equals(java.util.Set.of("strength","agility","perception","vitality","intelligence","points"))
                &&expectedPoints.equals(DRAWN.get("points"))&&FITTED.keySet().equals(DRAWN.keySet());
    }
    void observe(){
        require(drawn(),"The actual SLS renderer did not draw all current native stat values");
        require(mc.getWindow().getGuiScale()==2,"Actual render window is not GUI scale 2");
        require(DRAWN.get("points").replaceAll("§.","").replaceAll("[^0-9]","").equals("6000000003"),
                "Actual native point text narrowed the wide bank: "+DRAWN.get("points"));
        rows.put(Integer.toString(level),Map.ofEntries(Map.entry("level",level),Map.entry("gui_scale",2),Map.entry("native_window",STATUS),
                Map.entry("draw_calls",draws),Map.entry("rendered_text",Map.copyOf(DRAWN)),Map.entry("fitted_text",Map.copyOf(FITTED)),Map.entry("points_before",bank),
                Map.entry("perception_before",level),Map.entry("input","actual native UIElement activation; no mouse-raycast claim"),
                Map.entry("screenshot","shared_progression_status_"+level+".png")));
    }
    private static Object field(Object instance,String name){
        try{var field=instance.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(instance);}
        catch(ReflectiveOperationException failure){throw new IllegalStateException("Pinned SLS observation field changed: "+name,failure);}
    }
    void allocate(){
        require(drawn(),"Only the actual currently rendered status window can submit allocation");
        require(Integer.valueOf(0).equals(field(rendered,"investmentMultiplierIndex")),"Native new-window multiplier must be x1");
        var button=field(rendered,"perceptionButton");
        try{
            require(Boolean.TRUE.equals(button.getClass().getMethod("isEnabled").invoke(button)),"Native Perception button is disabled above its old ceiling");
            button.getClass().getMethod("activate",LocalPlayer.class).invoke(button,mc.player);
        }catch(ReflectiveOperationException failure){throw new IllegalStateException("Actual native Perception widget activation failed",failure);}
    }
    boolean allocated(){
        if(mc.player==null)return false;var s=state(mc.player);
        return s.perception==level+1&&s.SkillPoints==bank-1;
    }
    @SuppressWarnings("unchecked") void verifyAllocation(ServerPlayer p){
        var s=state(p);
        require(s.perception==level+1&&s.SkillPoints==bank-1&&s.Level==level&&s.Xp==.125
                &&s.Strength==level&&s.Speed==level&&s.Vitality==level&&s.Intelligence==level&&s.Durability==level
                &&s.JOB==snapshot.job()&&s.HunterRank==snapshot.rank()&&s.MP==123,
                "Native GUI packet must spend exactly one point without other progression or resource grants: "
                +"level="+s.Level+", xp="+s.Xp+", points="+s.SkillPoints+", str="+s.Strength+", agi="+s.Speed
                +", per="+s.perception+", vit="+s.Vitality+", int="+s.Intelligence+", dur="+s.Durability
                +", job="+s.JOB+", rank="+s.HunterRank+", mp="+s.MP);
        var row=new LinkedHashMap<>((Map<String,Object>)rows.get(Integer.toString(level)));
        row.put("perception_after",s.perception);row.put("points_after",s.SkillPoints);
        row.put("native_mp_before",123);row.put("native_mp_after",s.MP);row.put("native_max_xp",s.MaxXP);
        row.put("native_mp_unchanged",true);row.put("unrelated_progression_unchanged",true);
        rows.put(Integer.toString(level),Map.copyOf(row));
    }
    void restore(ServerPlayer p){
        require(snapshot!=null&&!restored,"Missing original progression HUD state");
        var s=state(p);var o=snapshot;
        require(s.JOB==o.job()&&s.HunterRank==o.rank(),"Test-only numerical snapshots cannot grant jobs or rank");
        s.Level=o.level();s.prevLevel=o.previous();s.Xp=o.xp();s.MaxXP=o.maxXp();s.SkillPoints=o.points();
        s.Strength=o.strength();s.Speed=o.agility();s.perception=o.perception();s.Vitality=o.vitality();
        s.Intelligence=o.intelligence();s.Durability=o.durability();s.Mana=o.mana();s.MP=o.mp();s.Player=o.system();
        gear.forEach(p::setItemSlot);NativeStatProjectionConfig.ENABLED.set(priorEnabled);
        net.solocraft.util.CooldownManager.clear(p,"mana_refresh");
        long expiry=refreshExpiry instanceof net.minecraft.nbt.LongTag tag?tag.getAsLong():0;
        long remaining=expiry-p.serverLevel().getGameTime();
        if(remaining>0){
            require(remaining<=Integer.MAX_VALUE,"Original native cooldown is not representable");
            if(refreshFull instanceof net.minecraft.nbt.ByteTag tag&&tag.getAsByte()!=0)
                net.solocraft.util.CooldownManager.setFullDuration(p,"mana_refresh",(int)remaining);
            else net.solocraft.util.CooldownManager.set(p,"mana_refresh",(int)remaining);
        }
        if(refreshExpiry!=null)p.getPersistentData().put("cd_mana_refresh",refreshExpiry.copy());
        if(refreshFull!=null)p.getPersistentData().put("slr_cd_full_mana_refresh",refreshFull.copy());
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(originalHealthBase);
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).setBaseValue(originalAttackBase);
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(originalArmorBase);
        p.setHealth(originalHealth); // Undo only this disclosed disposable fixture's numerical snapshots.
        s.syncPlayerVariables(p);PacketDistributor.sendToPlayer(p,new SharedProgressionWorldPolicy.Sync(priorEnabled?1:0));
        restored=true;
    }
    boolean originalStateSynchronized(){
        if(!restored||mc.player==null)return false;var s=state(mc.player);var o=snapshot;
        return s.Level==o.level()&&s.SkillPoints==o.points()&&s.perception==o.perception()&&s.Player==o.system();
    }
    void finish(){
        require(restored&&rows.size()==LEVELS.length,"Incomplete native HUD progression coverage");
        active=false;mc.options.guiScale().set(priorGuiScale);mc.resizeDisplay();
        mc.options.setCameraType(priorCamera);
    }
    Map<String,Object> evidence(){return Map.of("scope","controlled native render, packet and stat allocation; no earned-level claim",
            "restored",restored,"checkpoints",Map.copyOf(rows));}
}
