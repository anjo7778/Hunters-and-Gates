package com.huntersandgates.monarch;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.policy.PowerSelection;
import com.huntersandgates.progression.PowerProgression;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.api.HunterMana;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.util.VesselClaimSavedData;

/** New playable contributed Vessels retain the native Job Change, identity and world claim owners. */
public final class MonarchVessels {
    public static final ResourceLocation IRON_BODY_ID = ResourceLocation.fromNamespaceAndPath("huntersgates", "iron_body");
    public static final ResourceLocation PLAGUE_ID = ResourceLocation.fromNamespaceAndPath("huntersgates", "plague");
    public static final ResourceLocation CREATION_ID = ResourceLocation.fromNamespaceAndPath("huntersgates", "creation");
    public static final ResourceLocation VOID_ID = ResourceLocation.fromNamespaceAndPath("huntersgates", "void");
    private record Contribution(String identity, String family, Vessel vessel) {}
    private static final List<Contribution> CONTRIBUTIONS = List.of(
            contribution("iron_body", "super_strength", IRON_BODY_ID, "Iron Body", "Super Strength"),
            contribution("plague", "poison", PLAGUE_ID, "Plague", "Poison"),
            contribution("creation", "creation", CREATION_ID, "Creation", "Creation"),
            contribution("void", "dimensional_manipulation", VOID_ID, "Void", "Dimensional Manipulation"));
    private static final ThreadLocal<Selection> SELECTING = new ThreadLocal<>();
    private static final class Selection {
        final ServerPlayer owner;
        final Contribution contribution;
        final boolean claimedBefore;
        boolean attempted, assigned;
        Selection(ServerPlayer owner, Contribution contribution) {
            this.owner = owner;
            this.contribution = contribution;
            this.claimedBefore = MonarchNativeAccess.hasAnyClaim(owner.server, owner.getUUID());
        }
    }
    private MonarchVessels() {}

    /** Called on both sides before native data packs load; never creates a character entitlement. */
    public static void register() { CONTRIBUTIONS.forEach(entry -> VesselRegistry.register(entry.vessel())); }
    public static Vessel ironBody() { return CONTRIBUTIONS.getFirst().vessel(); }
    public static boolean isIronBody(String identity) {
        return identity != null && IRON_BODY_ID.toString().equalsIgnoreCase(identity.trim());
    }

    private static Contribution contribution(String identity, String family, ResourceLocation id, String name, String mastery) {
        return new Contribution(identity, family, Vessel.of(id, Vessel.Kind.MONARCH, "Monarch of " + name, name,
                "Develop your native hunter class to System level 100 and complete the native Job Change trial."));
    }
    private static Contribution contribution(String storedIdentity) {
        if (storedIdentity == null) return null;
        String canonical = storedIdentity.trim().toLowerCase(Locale.ROOT);
        return CONTRIBUTIONS.stream().filter(entry -> entry.vessel().id().toString().equals(canonical)).findFirst().orElse(null);
    }
    public static boolean contributed(String storedIdentity) { return contribution(storedIdentity) != null; }

    public static boolean ready(ServerPlayer player) {
        return ready(player, CONTRIBUTIONS.getFirst());
    }
    public static boolean ready(ServerPlayer player, String storedIdentity) {
        var entry = contribution(storedIdentity);
        return entry != null && ready(player, entry);
    }
    private static boolean ready(ServerPlayer player, Contribution entry) {
        if (player == null || player.getServer() == null || !player.getServer().isSameThread()
                || !player.isAlive() || player.isRemoved() || player.isSpectator() || player.isCreative()
                || HunterMana.isFree(player) || !PowerPolicyServer.healthy(player.server)
                || !MonarchWorldSettings.active(player.server) || !MonarchTechniques.npcReady(entry.identity())
                || !MonarchNativeAccess.claimOwnerAvailable(player.server)
                || !NativeHunterAccess.isSystemPlayer(player) || NativeHunterAccess.level(player) < 100
                || player.getPersistentData().getBoolean("slr_command_vessel_selection_authorized")
                || VesselRegistry.byId(entry.vessel().id()).orElse(null) != entry.vessel()
                || VesselRegistry.of(player).isPresent() || JobChangeQuestManager.isFinished(player)
                || !JobChangeQuestManager.isSelectionPending(player)
                || JobChangeQuestManager.advancementPoints(player) < JobChangeQuestManager.requiredPoints(player)
                || !PowerSelection.baseEligible(PowerPolicyServer.policy(player.server), PowerCatalog.get(), entry.family(), false)
                || com.huntersandgates.classes.HunterClassAccess.role(player).isEmpty()) return false;
        var state = player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null);
        if (state == null || state.isEmpty() || !Double.isFinite(state.get().JOB) || state.get().JOB != 0
                || state.get().vesselIdentity == null || !state.get().vesselIdentity.isBlank()) return false;
        if (com.huntersandgates.release.Alpha1Profile.monarchsDevelopment()
                && (state.get().vesselType == null || !state.get().vesselType.isBlank()
                    || player.server.getPlayerList().getPlayer(player.getUUID()) != player
                    || player.serverLevel().getEntity(player.getUUID()) != player)) return false;
        if (MonarchNativeAccess.hasAnyClaim(player.server, player.getUUID())
                && !MonarchNativeAccess.holdsClaim(player.server, player.getUUID(), "vessel:" + entry.vessel().id())) return false;
        return MonarchNativeAccess.selectionDenial(player, Vessel.Kind.MONARCH.legacyType(), entry.vessel().id().toString()).isEmpty();
    }

    /** One invocation authorizes one lower-level native assignment; command/open-screen bypasses remain excluded. */
    public static void select(ServerPlayer player, String type, String identity, Runnable original) {
        var entry = contribution(identity);
        if (entry == null) { original.run(); return; }
        if (SELECTING.get() != null || !ready(player, entry)
                || !Vessel.Kind.MONARCH.legacyType().equalsIgnoreCase(type == null ? "" : type)) {
            if (player != null && player.getServer() != null && player.getServer().isSameThread())
                player.sendSystemMessage(Component.literal("This class advancement requires its playable kit, a native hunter class, System level 100 and completed native Job Change eligibility."));
            return;
        }
        var scope = new Selection(player, entry);
        SELECTING.set(scope);
        try { original.run(); }
        finally {
            SELECTING.remove();
            // Native contributed selection claims before calling assign. If a synchronous restriction rejected
            // that assignment, release only the newly made claim, never any previously owned native identity.
            if (!scope.assigned && !scope.claimedBefore && VesselRegistry.of(player).isEmpty()
                    && MonarchNativeAccess.holdsClaim(player.server, player.getUUID(), "vessel:" + entry.vessel().id()))
                VesselClaimSavedData.get(player.serverLevel()).release(player.getUUID());
        }
        if (scope.assigned && VesselRegistry.of(player).filter(v -> v == entry.vessel()).isPresent()
                && JobChangeQuestManager.isSelectionPending(player) && !JobChangeQuestManager.isFinished(player))
            JobChangeQuestManager.finish(player);
    }

    /** Direct/free assignment cannot create this earned Vessel, including calls below the selection packet. */
    public static boolean assign(Entity actor, Vessel vessel, BooleanSupplier original) {
        if (!com.huntersandgates.classes.HunterAdvancements.permitsAssignment(actor, vessel)) return false;
        var entry = vessel == null ? null : contribution(vessel.id().toString());
        if (entry == null) return original.getAsBoolean();
        var scope = SELECTING.get();
        if(scope==null&&actor instanceof ServerPlayer player&&vessel==entry.vessel()
                &&NaturalMonarchChoice.consume(player,vessel))return original.getAsBoolean();
        if (scope == null || scope.attempted || scope.owner != actor || scope.contribution != entry
                || vessel != entry.vessel() || !ready(scope.owner, entry)) return false;
        scope.attempted = true;
        boolean assigned = original.getAsBoolean();
        scope.assigned = assigned && VesselRegistry.of(actor).filter(v -> v == entry.vessel()).isPresent();
        return assigned;
    }
}
