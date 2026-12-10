package com.huntersandgates.test.client;

import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Disposable noncombat observer only. The native world, survival abilities,
 * player entity flags and vehicle damage remain untouched. This source set is
 * excluded from the addon; ending the fixture immediately disables the guard. */
public final class ModernObserverProtection {
    public enum Phase { MUNICIPAL_INITIAL, MUNICIPAL_BEFORE_GROCERY, MUNICIPAL_BEFORE_MEDICAL, TRANSPORT }
    private final BooleanSupplier fixtureActive;
    private volatile ServerPlayer customer;
    private volatile Map<String,Object> evidence=Map.of();
    private final Map<String,Long> attackers=new LinkedHashMap<>();
    private long cancelled;
    private volatile List<Map<String,Object>> completed=List.of();
    private boolean savedEntityInvulnerable,savedAbilityInvulnerable;
    private String savedGameMode;

    public ModernObserverProtection(BooleanSupplier fixtureActive){
        if(!Boolean.getBoolean("huntersgates.modernSmoke"))throw new IllegalStateException("Disposable modern observer required");
        this.fixtureActive=fixtureActive;
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,this::incoming);
    }
    public void begin(ServerPlayer player){begin(player,Phase.TRANSPORT);}
    public void begin(ServerPlayer player,Phase phase){
        require(player.server.isSameThread()&&fixtureActive.getAsBoolean()&&customer==null
                &&completed.size()<Phase.values().length&&phase!=null
                &&completed.stream().noneMatch(row->phase.name().equals(row.get("phase"))),"Invalid observer protection boundary");
        customer=player;cancelled=0;attackers.clear();
        var facts=new LinkedHashMap<String,Object>();facts.put("policy","noncombat_customer_mob_damage_guard_v1");facts.put("phase",phase.name());
        facts.put("scope","Only Mob-sourced incoming damage to this exact disposable customer during passive noncombat observation; disabled during paid municipal services. Fall, drowning, vehicle and world damage remain authoritative.");
        facts.put("entity_or_ability_state_modified",false);facts.put("player",player.getUUID().toString());
        facts.put("entry_server_tick",player.serverLevel().getGameTime());facts.put("entry_game_mode",player.gameMode.getGameModeForPlayer().getName());
        facts.put("entry_entity_invulnerable",player.isInvulnerable());facts.put("entry_ability_invulnerable",player.getAbilities().invulnerable);
        facts.put("active",true);facts.put("cancelled_mob_damage_events",0L);evidence=Map.copyOf(facts);
    }
    public void incoming(LivingIncomingDamageEvent event){
        ServerPlayer player=customer;
        if(player==null||!fixtureActive.getAsBoolean()||event.getEntity()!=player||!(event.getSource().getEntity() instanceof Mob mob))return;
        event.setCanceled(true);cancelled++;
        String kind=BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString();
        if(attackers.containsKey(kind)||attackers.size()<16)attackers.merge(kind,1L,Long::sum);
        var facts=new LinkedHashMap<>(evidence);facts.put("cancelled_mob_damage_events",cancelled);facts.put("attackers",Map.copyOf(attackers));
        facts.put("last_cancelled_server_tick",player.serverLevel().getGameTime());evidence=Map.copyOf(facts);
    }
    public void end(ServerPlayer player){
        require(player.server.isSameThread()&&customer==player,"Observer cleanup belongs to another player");
        // No flags or abilities were changed by this guard. Capture the exact
        // native state that the subsequent ordinary save/reopen must retain.
        savedEntityInvulnerable=player.isInvulnerable();savedAbilityInvulnerable=player.getAbilities().invulnerable;
        savedGameMode=player.gameMode.getGameModeForPlayer().getName();customer=null;
        var facts=new LinkedHashMap<>(evidence);facts.put("active",false);facts.put("removed_before_checkpoint",true);
        facts.put("exit_server_tick",player.serverLevel().getGameTime());facts.put("saved_entity_invulnerable",savedEntityInvulnerable);
        facts.put("saved_ability_invulnerable",savedAbilityInvulnerable);facts.put("saved_game_mode",savedGameMode);evidence=Map.copyOf(facts);
        var history=new ArrayList<>(completed);history.add(evidence);completed=List.copyOf(history);
    }
    public void verifyReopened(ServerPlayer player){
        require(player.server.isSameThread()&&customer==null&&savedGameMode!=null,"Observer guard survived the checkpoint boundary");
        require(player.isInvulnerable()==savedEntityInvulnerable&&player.getAbilities().invulnerable==savedAbilityInvulnerable
                &&player.gameMode.getGameModeForPlayer().getName().equals(savedGameMode),"Saved native customer state changed across reopen");
        var facts=new LinkedHashMap<>(evidence);facts.put("reopened_original_state_verified",true);evidence=Map.copyOf(facts);
    }
    public void abandon(){customer=null;}
    public boolean activeFor(ServerPlayer player){return customer==player&&fixtureActive.getAsBoolean();}
    public Map<String,Object> snapshot(){
        if(evidence.isEmpty())return evidence;
        var facts=new LinkedHashMap<>(evidence);facts.put("active",customer!=null&&fixtureActive.getAsBoolean());facts.put("completed_phases",List.copyOf(completed));return Map.copyOf(facts);
    }
    private static void require(boolean valid,String message){if(!valid)throw new IllegalStateException(message);}
}
