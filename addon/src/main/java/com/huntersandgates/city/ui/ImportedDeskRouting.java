package com.huntersandgates.city.ui;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.ImportedAssociation;
import com.huntersandgates.citylife.ImportedGuild;
import com.huntersandgates.citylife.ImportedWorkshop;
import com.huntersandgates.citylife.CityEquipmentCounter;
import com.huntersandgates.citylife.CounterReceipts;
import com.huntersandgates.citylife.ImportedInstitution;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView.Snapshot;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Server-owned reservations only. No packet or facility label installs a desk. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class ImportedDeskRouting {
    private ImportedDeskRouting() {}
    private static final Map<ServerLevel, ImportedDeskVisits<ServerPlayer,ImportedInstitution,Position>> LEVELS =
            new java.util.concurrent.ConcurrentHashMap<>();

    private static final Map<ServerLevel,AssociationExams> EXAMS=new java.util.concurrent.ConcurrentHashMap<>();

    static void installEvaluation(ServerLevel world, ImportedAssociation desk, java.util.UUID evaluator,
                                  SoloExam.Authority source) {
        CountryServer.requireThread(world.getServer());
        var visits=LEVELS.get(world);
        if (visits==null || !visits.active(desk.facility(),desk))
            throw new IllegalStateException("No active Association");
        EXAMS.computeIfAbsent(world,unused -> new AssociationExams()).bind(desk,evaluator,source);
    }

    public static int review(ServerPlayer p, String action, java.util.UUID token) {
        CountryServer.requireThread(p.server);
        if (!com.huntersandgates.society.gate.NativeGateClearance.enabled()) return 0;
        var exams=EXAMS.get(p.serverLevel());
        if (exams==null) {
            p.sendSystemMessage(net.minecraft.network.chat.Component.literal("No official combat evaluation is available here."));
            return 0;
        }
        return switch (action) {
            case "review" -> exams.offer(p,visits(p));
            case "accept","decline" -> exams.answer(p,visits(p),token,action.equals("accept"));
            case "cancel" -> {
                exams.cancel(p);
                p.sendSystemMessage(net.minecraft.network.chat.Component.literal("No private assessment remains active."));
                yield 1;
            }
            default -> 0;
        };
    }

    @SubscribeEvent public static void tick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            var exams=EXAMS.get(p.serverLevel());
            if (exams!=null) exams.tick(p);
        }
    }

    public static com.huntersandgates.society.civic.SoloSClearance.Reevaluation assessment(
            ServerPlayer p,com.huntersandgates.society.civic.CivicState civic) {
        CountryServer.requireThread(p.server);
        var exams=EXAMS.get(p.serverLevel());
        return exams==null?null:exams.evidence(p,civic);
    }

    public static void usedAssessment(ServerPlayer p) {
        CountryServer.requireThread(p.server);
        var exams=EXAMS.get(p.server.overworld());
        if(exams!=null) exams.used(p);
    }

    /** The import owner reserves all reviewed office IDs before allowing access.
     * Keep the reservation even when a survey, counter or property fails. */
    public static void reserve(ServerLevel world, Set<String> ids) {
        CountryServer.requireThread(world.getServer());
        if (world!=world.getServer().overworld()
                || LEVELS.putIfAbsent(world,new ImportedDeskVisits<>(ids))!=null)
            throw new IllegalStateException("Invalid or duplicate imported office installation");
    }

    public static void activate(ServerLevel world, ImportedInstitution desk) {
        CountryServer.requireThread(world.getServer());
        var state=LEVELS.get(world);
        if (state==null || !(desk instanceof ImportedAssociation || desk instanceof ImportedGuild || desk instanceof ImportedWorkshop)
                || !ModernWorldServer.enabled(world) || !InfrastructureServer.isReady(world,desk.facility()))
            throw new IllegalStateException("Approved office and completed native infrastructure required");
        state.activate(desk.facility(),desk);
    }

    public static void close(ServerLevel world, ImportedInstitution office) {
        CountryServer.requireThread(world.getServer());
        var state=LEVELS.get(world);
        if (state!=null) state.close(office.facility(),office);
        var exams=EXAMS.get(world);
        if (exams!=null && office instanceof ImportedAssociation desk) exams.close(desk);
    }

    private static ImportedDeskVisits<ServerPlayer,ImportedInstitution,Position> visits(ServerPlayer player) {
        CountryServer.requireThread(player.server);
        return LEVELS.get(player.server.overworld());
    }

    /** Re-resolve before departure and arrival. Does not consume any physical interaction. */
    public static java.util.Optional<java.util.List<Position>> entranceRoute(ServerPlayer player,String office) {
        if(player==null || office==null || player.serverLevel()!=player.server.overworld())
            return java.util.Optional.empty();
        var state=visits(player);
        return state==null ? java.util.Optional.empty()
                : state.directions(office,desk->desk.entranceRoute(player).map(java.util.List::copyOf));
    }

    static void forget(ServerPlayer player) {
        var exams=EXAMS.get(player.server.overworld());
        if (exams!=null) exams.cancel(player);
        var state=visits(player);
        if (state!=null) {
            state.forget(player);
            CityInstitutionService.forgetVisit(player);
        }
    }

    /** Called only for the actual server-side lectern event. */
    static boolean observe(ServerPlayer player, String id, BlockPos clicked) {
        var state=visits(player);
        if (state==null) return true;
        forget(player);
        if (!state.reserved(id)) return true;
        var world=player.serverLevel();
        if (world!=player.server.overworld() || !world.hasChunkAt(clicked)
                || !player.canInteractWithBlock(clicked,0)
                || !(player.pick(player.blockInteractionRange(),1,false) instanceof BlockHitResult hit)
                || hit.getType()!=HitResult.Type.BLOCK || !clicked.equals(hit.getBlockPos())) return false;
        var plan=InfrastructureServer.planFor(world).orElse(null);
        var office=plan==null?null:plan.facility(id).orElse(null);
        var cell=new Position(clicked.getX(),clicked.getY(),clicked.getZ());
        return office!=null && state.observe(player,id,cell,world.getGameTime(),
                desk -> desk.matches(player,cell,plan,office));
    }

    public static boolean reserved(ServerPlayer player,String id) {
        var state=visits(player);
        if (state==null) return false;
        if (state.reserved(id)) return true;
        state.forget(player);
        return false;
    }

    static Snapshot dispatch(ServerPlayer player,String id,SocietyNetwork.Request request) {
        var state=visits(player);
        if(state==null) throw new IllegalStateException("No installed district");
        boolean reading=switch(request.verb()) { case "read","browse","filter" -> true; default -> false; };
        var click=state.take(player,id,player.server.overworld().getGameTime(),reading);
        if (click==null) return CityInstitutionService.handleAssociation(player,null,null,request);
        if (click.desk() instanceof ImportedAssociation association)
            return CityInstitutionService.handleAssociation(player,association,click.position(),request);
        if (click.desk() instanceof ImportedGuild guild)
            return CityInstitutionService.handleGuild(player,guild,click.position(),request);
        return CityInstitutionService.handleAssociation(player,null,null,request);
    }

    public static boolean active(ServerPlayer player, ImportedWorkshop workshop) {
        var state=visits(player);
        return state!=null && state.active(workshop.facility(),workshop);
    }

    // Preserve the command owner's original quote semantics outside reserved offices.
    public static CityEquipmentCounter.View browse(ServerPlayer player,String office) {
        if (!reserved(player,office)) return CityEquipmentCounter.open(player,office);
        var click=visits(player).take(player,office,player.server.overworld().getGameTime(),true);
        if (click!=null && click.desk() instanceof ImportedWorkshop shop)
            return shop.open(player,click.position());
        return new CityEquipmentCounter.View(false,java.util.List.of(),null,"Visit the approved workshop counter.");
    }
    public static java.util.Optional<CounterReceipts.Entry> select(ServerPlayer player,String office,java.util.UUID token,int row) {
        var state=visits(player);
        if (state==null || token==null || row<0 || row>=CityEquipmentCounter.MAX_ROWS) return java.util.Optional.empty();
        var click=state.take(player,office,player.server.overworld().getGameTime(),true);
        if (click==null || !(click.desk() instanceof ImportedWorkshop shop)) return java.util.Optional.empty();
        return shop.select(player,click.position(),token,row);
    }
    public static CounterReceipts.Result confirm(ServerPlayer player,String office,java.util.UUID request) {
        var state=visits(player);
        if (state==null || request==null) return CounterReceipts.Result.REJECTED;
        var click=state.take(player,office,player.server.overworld().getGameTime(),false);
        if (click==null || !(click.desk() instanceof ImportedWorkshop shop)) return CounterReceipts.Result.REJECTED;
        return shop.confirm(player,click.position(),request);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer player) forget(player);
    }
    @SubscribeEvent public static void changeWorld(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer player) forget(player);
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone e) {
        if (e.getOriginal() instanceof ServerPlayer player) forget(player);
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload e) {
        if (e.getLevel() instanceof ServerLevel world) { LEVELS.remove(world); EXAMS.remove(world); }
    }
}
