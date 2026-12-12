package com.huntersandgates.test.client;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.policy.PowerSelection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/** Explicit NPC opt-in for the two disposable Sans scenes, never a production default. */
final class NativeNpcJobPolicyFixture implements AutoCloseable {
    private static NativeNpcJobPolicyFixture active;
    private final MinecraftServer server;
    private final UUID actor;
    private final PowerPolicy original, temporary;
    private final long originalRevision;
    private final Consumer<ServerStoppingEvent> stopping;
    private long appliedRevision, restoredRevision;
    private boolean installed, closed, restored;

    private NativeNpcJobPolicyFixture(MinecraftServer server, UUID actor) {
        this.server=server;this.actor=actor;
        original=PowerPolicyServer.policy(server);originalRevision=PowerPolicyServer.revision(server);
        var prior=original.family("sans");
        require(prior!=null,"The rendered Sans NPC fixture requires its existing family policy");
        var families=new LinkedHashMap<>(original.families());
        families.put("sans",new PowerPolicy.FamilyRule(PowerPolicy.Availability.UNIQUE,prior.rarity(),
                prior.playerWeight(),prior.npcWeight(),true,false,prior.npcMastery()));
        temporary=new PowerPolicy(families,original.playerPools(),original.npcPools(),original.npcMastery(),
                original.playerStart(),original.monarchs());
        stopping=event->{if(event.getServer()==server)close();};
    }

    static NativeNpcJobPolicyFixture open(ServerPlayer player, UUID actor) {
        var server=player.getServer();
        require(Boolean.getBoolean("huntersgates.clientSmoke")&&server!=null&&!server.isDedicatedServer()&&!server.isPublished()
                        &&server.isSameThread()&&actor!=null&&active==null,
                "One explicit NPC policy fixture may run only in its isolated integrated client server");
        var scope=new NativeNpcJobPolicyFixture(server,actor);
        active=scope;
        NeoForge.EVENT_BUS.addListener(scope.stopping);
        try {
            var result=PowerPolicyServer.update(server,scope.originalRevision,scope.temporary);
            require(result.status().equals("applied")&&PowerPolicyServer.policy(server).equals(scope.temporary)
                            &&PowerSelection.baseEligible(scope.temporary,PowerCatalog.get(),"sans",true)
                            &&!scope.temporary.family("sans").reservePlayer(),
                    "The public world policy owner must accept the explicit Sans NPC opt-in");
            scope.installed=true;scope.appliedRevision=PowerPolicyServer.revision(server);
            return scope;
        } catch(RuntimeException|Error failure) {
            try{scope.close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}
            throw failure;
        }
    }

    static void failureCleanup() { if(active!=null)active.close(); }

    @Override public void close() {
        if(closed)return;
        require(server.isSameThread()&&active==this,"NPC policy cleanup requires its exact owning server scope");
        var current=PowerPolicyServer.policy(server);
        if(!current.equals(temporary)&&!(!installed&&current.equals(original))){
            detach();
            throw new IllegalStateException("Another writer changed the NPC fixture policy; its policy was left unchanged and the captured policy was not restored");
        }
        if(!current.equals(original)){
            var result=PowerPolicyServer.update(server,PowerPolicyServer.revision(server),original);
            require(result.status().equals("applied")&&PowerPolicyServer.policy(server).equals(original),
                    "The exact original world policy must be restored after the disposable NPC scene");
        }
        restoredRevision=PowerPolicyServer.revision(server);restored=true;detach();
    }

    private void detach(){
        NeoForge.EVENT_BUS.unregister(stopping);closed=true;active=null;
    }

    Map<String,Object> evidence() {
        require(closed&&installed&&restored,"NPC policy evidence requires actual opt-in and exact restoration");
        var prior=original.family("sans");
        return Map.ofEntries(Map.entry("scope","controlled_rendered_npc_fixture"),Map.entry("family","sans"),
                Map.entry("actor_uuid",actor.toString()),Map.entry("public_policy_owner",true),
                Map.entry("original_availability",prior.availability().name()),Map.entry("original_npc_opt_in",prior.npcOptIn()),
                Map.entry("original_player_reservation",prior.reservePlayer()),
                Map.entry("applied_availability",temporary.family("sans").availability().name()),
                Map.entry("applied_npc_opt_in",temporary.family("sans").npcOptIn()),
                Map.entry("applied_player_reservation",temporary.family("sans").reservePlayer()),
                Map.entry("original_revision",originalRevision),Map.entry("applied_revision",appliedRevision),
                Map.entry("restored_revision",restoredRevision),Map.entry("exact_original_policy_restored",true));
    }

    private static void require(boolean value,String message){if(!value)throw new IllegalStateException(message);}
}
