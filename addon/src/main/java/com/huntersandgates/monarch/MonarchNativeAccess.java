package com.huntersandgates.monarch;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.society.NativeSocietyMonarchAccess;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.ModList;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.entity.HunterEntity;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.util.VesselClaimSavedData;
import net.solocraft.util.VesselManager;

/** Read-only native identity adapter. Never creates a player job, System, resource pool or Authority. */
public final class MonarchNativeAccess {
    private MonarchNativeAccess() {}

    public static Optional<String> identity(Entity actor) { return definition(actor).map(MonarchRoster.Definition::id); }

    public static String npcStatus(HunterEntity hunter) {
        return ModList.get().isLoaded("hunter_society") ? NativeSocietyMonarchAccess.status(hunter)
                : "Hunter Society integration is unavailable; no NPC Monarch candidacy is assigned.";
    }

    public static Optional<MonarchRoster.Definition> definition(Entity actor) {
        if (actor == null || actor.getServer() == null || !actor.getServer().isSameThread()) return Optional.empty();
        if (actor instanceof ServerPlayer) {
            // Native Ashborn deliberately has RULER kind. Explicit stable identity, never kind/rank/family, identifies Shadow.
            return VesselRegistry.of(actor).flatMap(v -> MonarchRoster.byVesselId(v.id().toString()));
        }
        if (actor instanceof HunterEntity hunter && ModList.get().isLoaded("hunter_society"))
            return NativeSocietyMonarchAccess.identity(hunter).flatMap(MonarchRoster::byId);
        return Optional.empty();
    }

    public static Optional<Vessel> vessel(MonarchRoster.Definition definition) {
        return definition == null ? Optional.empty() : VesselRegistry.byId(ResourceLocation.parse(definition.nativeVesselId()));
    }

    /** The exact existing native ledger key, including the native Shadow RULER classification. */
    public static Optional<String> claimKey(MonarchRoster.Definition definition) {
        return vessel(definition).flatMap(v -> {
            if (!v.hasLegacyJobId()) return Optional.of("vessel:" + v.id());
            var nativeDefinition = VesselManager.definitionForJob(v.legacyJobId());
            return nativeDefinition == null ? Optional.empty() : Optional.of(nativeDefinition.key());
        });
    }

    public static boolean holdsClaim(MinecraftServer server, UUID owner, String key) {
        if (server == null || !server.isSameThread() || server.overworld() == null || owner == null || key == null) return false;
        Object nativeOwner = VesselClaimSavedData.get(server.overworld());
        return nativeOwner instanceof NativeVesselClaimView view && view.hg$holdsClaim(key, owner);
    }

    /** A native claim can be moved by tryClaim; new NPC ascension must never replace an unrelated claim. */
    public static boolean hasAnyClaim(MinecraftServer server, UUID owner) {
        if (server == null || !server.isSameThread() || server.overworld() == null || owner == null) return false;
        Object nativeOwner = VesselClaimSavedData.get(server.overworld());
        return nativeOwner instanceof NativeVesselClaimView view && view.hg$hasAnyClaim(owner);
    }

    public static boolean claimOwnerAvailable(MinecraftServer server) {
        if (server == null || !server.isSameThread() || server.overworld() == null) return false;
        Object nativeOwner = VesselClaimSavedData.get(server.overworld());
        return nativeOwner instanceof NativeVesselClaimView;
    }

    /** Open only the earned native selection screen; this never unlocks or completes its quest. */
    public static Optional<String> requestSelection(ServerPlayer player) {
        if (player == null || player.getServer() == null || !player.getServer().isSameThread())
            return Optional.of("Native Job Change selection is unavailable.");
        if (!NativeHunterAccess.isSystemPlayer(player)) return Optional.of("Earn native System and Job Change eligibility first.");
        if (VesselRegistry.of(player).isPresent() || JobChangeQuestManager.isFinished(player))
            return Optional.of("Your existing native Vessel is preserved; Job Change does not replace it.");
        if (!JobChangeQuestManager.isSelectionPending(player)
                || JobChangeQuestManager.advancementPoints(player) < JobChangeQuestManager.requiredPoints(player)
                || player.getPersistentData().getBoolean("slr_command_vessel_selection_authorized"))
            return Optional.of("Complete the native Job Change trial and advancement requirements first.");
        JobChangeQuestManager.requestSelectionScreen(player);
        return Optional.empty();
    }

    /** Additional world policy guard; the original native selection and its hard claim limits still run. */
    public static Optional<String> selectionDenial(ServerPlayer player, String type, String identity) {
        if (player == null || player.getServer() == null || !player.getServer().isSameThread())
            return Optional.of("Monarch selection requires the owning server thread.");
        if (!PowerPolicyServer.healthy(player.server)) return Optional.of("Saved power settings are unavailable; selection is paused.");
        var requested = VesselRegistry.byStoredIdentity(identity);
        if (!com.huntersandgates.classes.HunterAdvancements.permitsAssignment(player, requested.orElse(null)))
            return Optional.of("This class advancement is reserved for a later release. Existing earned jobs are preserved.");
        if (!MonarchWorldSettings.active(player.server)) return Optional.empty();
        var roster = requested.flatMap(v -> MonarchRoster.byVesselId(v.id().toString()));
        if (roster.isEmpty()) {
            var unavailable = MonarchRoster.definitions().stream().filter(d -> d.nativeVesselId().equals(identity)).findFirst();
            if (unavailable.isPresent()) return Optional.of("This Monarch's native Vessel and playable kit are not registered yet.");
            if (requested.filter(v -> v.kind() == Vessel.Kind.MONARCH).isPresent()
                    && VesselRegistry.of(player).filter(v -> v.id().equals(requested.orElseThrow().id())).isEmpty())
                return Optional.of("This Monarch is retired from new selection in the revised roster; existing holders keep their Vessel.");
            return Optional.empty();
        }
        if (!requested.orElseThrow().kind().legacyType().equalsIgnoreCase(type == null ? "" : type))
            return Optional.of("The requested Monarch does not match its native Vessel category.");
        var key = claimKey(roster.get());
        if (key.isEmpty()) return Optional.of("The native Monarch claim owner is unavailable.");
        if (MonarchWorldSettings.mode(player.server).unique()
                && VesselClaimSavedData.get(player.serverLevel()).count(key.get()) > 0
                && !holdsClaim(player.server, player.getUUID(), key.get()))
            return Optional.of("This world's Monarch Authority already has a holder.");
        return Optional.empty();
    }

    /** Explicit implementation boundary, not a configurable entitlement or a catalogue-name test. */
    public static String npcKitBlocker(String monarchId) {
        // These exact adapters now have real controllers/paid runtime paths. Canonical data and an
        // actually registered native Vessel must both be present; a roster label alone never opens one.
        var definition = MonarchRoster.byId(monarchId);
        if (definition.isPresent() && MonarchTechniques.npcReady(monarchId)
                && claimKey(definition.get()).isPresent()) return "";
        return switch (monarchId) {
            case "shadow" -> "The NPC Shadow retinue/mantle definitions or native Ashborn claim owner are unavailable.";
            case "destruction" -> "The destruction combat/dragon lineage definitions or native Antares claim owner are unavailable.";
            case "judgment" -> "The Judgment domain/manifestation definitions or native Soul Warden claim owner are unavailable.";
            case "frost" -> "The Frost domain/manifestation definitions or native Sillad claim owner are unavailable.";
            case "evolution" -> "The Evolution lineage/form definitions or native Rakan claim owner are unavailable.";
            case "plague" -> "The Plague Vessel or its colony/brood/manifestation definitions are unavailable.";
            case "iron_body" -> "The Iron Body Vessel or its rebuke/manifestation definitions are unavailable.";
            case "creation" -> "The Creation Vessel or its paid construct/workshop/manifestation definitions are unavailable.";
            case "void" -> "The Void Vessel or its domain/route/manifestation definitions are unavailable.";
            default -> "Unknown Monarch identity; saved candidacy is preserved.";
        };
    }
}
