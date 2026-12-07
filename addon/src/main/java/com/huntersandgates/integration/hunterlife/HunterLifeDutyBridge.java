package com.huntersandgates.integration.hunterlife;

import com.huntersandgates.society.commerce.CompanionDutyAccess;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.Objects;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.entity.HunterEntity;

/** Native duties and existing paid contracts take precedence over optional companion movement. */
public final class HunterLifeDutyBridge {
    private static final Set<String> ACTIONS = Set.of("order", "party", "guild", "hb281_offer",
            "hb309_follow", "hb309_guard", "hb309_retreat");
    private HunterLifeDutyBridge() {}

    public static boolean committed(Entity entity) {
        if (!(entity instanceof HunterEntity hunter) || hunter.level().isClientSide() || hunter.getServer() == null
                || !hunter.getServer().isSameThread() || !HunterLifeAvailability.supported()
                || !HunterPresenceManager.isSocietyCombatant(hunter)) return false;
        var profile = HunterPresenceManager.profileFor(HunterSocietySavedData.get(hunter.getServer().overworld()), hunter);
        return profile != null && (profile.status != HunterLifeStatus.ACTIVE || profile.retirementRequested
                || profile.injuryDaysRemaining > 0 || !profile.isOperationallyIdle()
                || profile.hasActivePublicContractReservation(hunter.getServer().overworld().getGameTime())
                || profile.hasIndependentWorldActivity() || CompanionDutyAccess.committed(hunter.getServer(), profile.hunterId));
    }

    /** The original native action remains responsible for distance, affinity, items and authorization. */
    public static boolean denyAction(ServerPlayer player, Object payload) {
        if (!HunterLifeAvailability.supported() || player == null || payload == null) return false;
        try {
            String action = (String) payload.getClass().getMethod("action").invoke(payload);
            if (!ACTIONS.contains(action)) return false;
            String argument = (String) payload.getClass().getMethod("arg").invoke(payload);
            if (action.equals("order") && argument.equals("none")) return false;
            Entity selected = player.level().getEntity((Integer) payload.getClass().getMethod("entityId").invoke(payload));
            // Releasing an existing companion must remain possible while another owner has duty.
            if (action.equals("party") && recruitedBy(selected, player, false)) return false;
            boolean blocked = committed(selected);
            if (!blocked && action.startsWith("hb309_"))
                blocked = player.serverLevel().getEntitiesOfClass(HunterEntity.class, player.getBoundingBox().inflate(32))
                        .stream().anyMatch(hunter -> committed(hunter) && recruitedBy(hunter, player, true));
            if (blocked) player.displayClientMessage(Component.literal("This Hunter has an active duty. Finish that assignment before changing companion orders."), true);
            return blocked;
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Reviewed HunterLife action signature changed", error);
        }
    }

    private static boolean recruitedBy(Entity entity, ServerPlayer player, boolean sameParty) {
        if (entity == null) return false;
        try {
            var supplier = (java.util.function.Supplier<?>) Class.forName("com.hunterbond.ModAttachments").getField("HUNTER_DATA").get(null);
            var type = (net.neoforged.neoforge.attachment.AttachmentType<?>) supplier.get();
            if (!entity.hasData(type)) return false;
            Object data = entity.getData(type);
            Object party = data.getClass().getField("party").get(data);
            if (party == null || !player.getUUID().equals(data.getClass().getField("recruiter").get(data))) return false;
            return !sameParty || Objects.equals(party, Class.forName("com.hunterbond.PartyManager")
                    .getMethod("partyOf", Entity.class).invoke(null, player));
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Reviewed HunterLife companion signature changed", error);
        }
    }
}
