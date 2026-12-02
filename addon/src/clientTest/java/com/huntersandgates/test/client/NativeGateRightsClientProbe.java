package com.huntersandgates.test.client;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.GateRightsState;
import com.huntersandgates.society.civic.GateRightsState.Authority;
import com.huntersandgates.society.civic.GateRightsState.Grant;
import com.huntersandgates.society.civic.GateRightsState.Mode;
import com.huntersandgates.society.civic.GateRightsState.Restriction;
import com.huntersandgates.society.civic.GateRightsState.Rule;
import com.huntersandgates.society.gate.GateAccessService;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.nexshey.huntersociety.gate.GateOperationsManager;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.solocraft.guild.GuildGateHelper;
import net.solocraft.guild.GuildSavedData;
import net.solocraft.init.SololevelingModEntities;

/** Real host commands and one native gate through the client's actual world save/reopen. */
public final class NativeGateRightsClientProbe {
    private static final Map<String, Object> evidence = new LinkedHashMap<>();
    private static UUID gateId, playerId;
    private static Rule savedRule;
    private static Grant savedGrant;
    private static Entity originalGate;
    private static long wallet;
    private static int commandCount, statusLineCount;
    private static float previousYaw, previousPitch;
    private static double previousChatHeight;
    private NativeGateRightsClientProbe() {}

    public static UUID gateId() { return gateId; }
    public static Map<String, Object> evidence() { return Map.copyOf(evidence); }

    public static void beforeSave(ServerPlayer player) {
        require(CountryServer.canEdit(player) && player.server.isSingleplayer()
                        && player.server.getPlayerList().getPlayer(player.getUUID()) == player,
                "The gate command fixture requires the connected singleplayer world owner");
        require(player.level().dimension().equals(Level.OVERWORLD) && NativeHunterAccess.isAwakened(player),
                "Gate commands must use the already awakened actual Overworld player");
        require(SocietyServices.state(player.server) != null, "Gate permission records are unavailable");
        playerId = player.getUUID(); wallet = PlayerGuildFunds.balance(player);
        Entity gate = SololevelingModEntities.PORTAL_1.get().create(player.serverLevel());
        require(gate instanceof Mob, "The pinned native portal factory must create its real persistent Mob");
        gate.setPos(player.getX() + 3, player.getY(), player.getZ() + 3);
        gate.setNoGravity(true); gate.setInvulnerable(true);
        ((Mob) gate).setNoAi(true); ((Mob) gate).setPersistenceRequired();
        require(player.serverLevel().addFreshEntity(gate), "The native gate fixture was not added to the real world");
        originalGate = gate; gateId = gate.getUUID();
        require(GuildGateHelper.isDeployableGate(gate) && GateAccessService.nearestGate(player) == gate,
                "Commands must resolve the exact nearby native gate fixture");
        requireUnowned(player, gate);
        var countries = CountryServer.data(player.server).state();
        int country = countries.countryAt(gate.getX(), gate.getZ());
        var license = SocietyServices.state(player.server).civic().registration(playerId);
        require(country >= 0 && license != null && license.player()
                        && license.status() == CivicState.LicenseStatus.ACTIVE
                        && SocietyServices.state(player.server).civic().licenseRecognized(license.country(), country, countries)
                        && CivicService.authorizePlayerGate(player, gate).allowed(),
                "The real registered Hunter must already hold an active license recognized in the gate's generated country");
        evidence.put("fixture", "One persistent native portal in the disposable client world; authenticated commands, no dungeon entry or combat claim.");
        evidence.put("player_uuid", playerId.toString()); evidence.put("gate_uuid", gateId.toString());
        evidence.put("gate_dimension", gate.level().dimension().location().toString());
        evidence.put("country_id", country); evidence.put("license_country", license.country());
        evidence.put("active_recognized_license", true); evidence.put("owner_authorized", true);
        evidence.put("command_permission_level", 0); evidence.put("wallet_before", wallet);

        command(player, gate, "policy government");
        Rule government = rights(player).rule(GateAccessService.key(gate));
        require(government != null && government.restriction() == Restriction.GOVERNMENT
                        && !allowed(player, gate, Mode.SOLO) && !allowed(player, gate, Mode.PARTY),
                "The real owner policy command must restrict the native gate before any permit exists");
        evidence.put("government_configured", true);
        command(player, gate, "grant " + player.getGameProfile().getName() + " both 3");
        Grant governmentGrant = grant(player, gate, Authority.GOVERNMENT);
        require(governmentGrant.mode() == Mode.BOTH && governmentGrant.issuerUUID().equals(playerId)
                        && governmentGrant.expiresCycle() - governmentGrant.issuedCycle() == 3
                        && allowed(player, gate, Mode.SOLO) && allowed(player, gate, Mode.PARTY),
                "The authenticated government grant must authorize both modes for the requested duration");
        evidence.put("government_granted", true); evidence.put("government_duration", 3);
        command(player, gate, "revoke " + player.getGameProfile().getName());
        require(!allowed(player, gate, Mode.SOLO) && !allowed(player, gate, Mode.PARTY)
                        && rights(player).grants().stream().noneMatch(value -> value.key().equals(government.key())),
                "The real revoke command must remove the grant and block another entry");
        evidence.put("government_revoked", true);
        command(player, gate, "grant " + player.getGameProfile().getName() + " solo 3");
        require(allowed(player, gate, Mode.SOLO) && !allowed(player, gate, Mode.PARTY),
                "A solo grant must not become party permission");
        command(player, gate, "policy public");
        require(rights(player).rule(government.key()) == null
                        && rights(player).grants().stream().noneMatch(value -> value.key().equals(government.key()))
                        && allowed(player, gate, Mode.SOLO) && allowed(player, gate, Mode.PARTY),
                "The public command must clear the civic rule and its grants while leaving normal entry eligibility intact");
        evidence.put("public_cleared", true);

        command(player, gate, "policy association");
        require(!allowed(player, gate, Mode.SOLO) && !allowed(player, gate, Mode.PARTY),
                "The Association rule must require its own permit");
        command(player, gate, "permit both");
        savedRule = rights(player).rule(GateAccessService.key(gate));
        savedGrant = grant(player, gate, Authority.ASSOCIATION);
        require(savedRule.restriction() == Restriction.ASSOCIATION && savedRule.country() == country
                        && savedGrant.mode() == Mode.BOTH && savedGrant.recipient().equals(playerId)
                        && savedGrant.mandate().equals(savedRule.mandate())
                        && savedGrant.issuerUUID().equals(savedRule.mandate())
                        && savedGrant.expiresCycle() - savedGrant.issuedCycle() == 1
                        && allowed(player, gate, Mode.SOLO) && allowed(player, gate, Mode.PARTY),
                "The actual Association command must issue a one-cycle permit to the eligible Hunter");
        evidence.put("association_self_permit", true); evidence.put("saved_rule", ruleEvidence(savedRule));
        evidence.put("saved_grant", grantEvidence(savedGrant));
        evidence.put("wallet_after_commands", PlayerGuildFunds.balance(player));
        evidence.put("authenticated_commands", true);
        // The command service marks its native SavedData dirty. Keep only immutable expectations;
        // never serialize/restore a substitute carrier or recreate the gate after the real reopen.
    }

    public static boolean afterReconnect(ServerPlayer player) {
        require(savedRule != null && savedGrant != null && player.getUUID().equals(playerId),
                "Gate acceptance must reconnect the same real player with saved expectations");
        Entity gate = player.serverLevel().getEntity(gateId);
        if (gate == null) return false;
        require(gate != originalGate && gate.getType() == SololevelingModEntities.PORTAL_1.get()
                        && GateAccessService.nearestGate(player) == gate,
                "The reopened world must load a new native gate object with the same saved UUID");
        requireUnowned(player, gate);
        Rule restoredRule = rights(player).rule(GateAccessService.key(gate));
        Grant restoredGrant = grant(player, gate, Authority.ASSOCIATION);
        require(savedRule.equals(restoredRule) && savedGrant.equals(restoredGrant),
                "The exact gate restriction, mandate, recipient, mode, authority and expiry must survive the actual world save/rejoin");
        long cycle = Math.max(0, SocietyServices.nativeData(player.server).getSimulationCycle());
        boolean active = cycle >= savedGrant.issuedCycle() && cycle < savedGrant.expiresCycle();
        require(allowed(player, gate, Mode.SOLO) == active && allowed(player, gate, Mode.PARTY) == active,
                "Restored permission must use its original expiry and the current world clock");
        require(PlayerGuildFunds.balance(player) == wallet, "Saving and restoring gate rights changed native currency");
        evidence.put("reconnected_gate_uuid", gate.getUUID().toString());
        evidence.put("reconnected_rule", ruleEvidence(restoredRule));
        evidence.put("reconnected_grant", grantEvidence(restoredGrant));
        evidence.put("reconnected_cycle", cycle); evidence.put("reconnected_permit_active", active);
        evidence.put("wallet_after_rejoin", PlayerGuildFunds.balance(player));
        evidence.put("gate_entity_reloaded", true); evidence.put("save_rejoin_verified", true);
        return true;
    }

    public static void showStatus(ServerPlayer player) {
        Entity gate = requireGate(player);
        previousYaw = player.getYRot(); previousPitch = player.getXRot();
        float yaw = (float) Math.toDegrees(Math.atan2(-(gate.getX() - player.getX()), gate.getZ() - player.getZ()));
        player.connection.teleport(player.getX(), player.getY(), player.getZ(), yaw, 0);
        statusLineCount = GateAccessService.describe(player, gate).size();
        command(player, gate, "status");
    }

    public static void prepareClientStatus() {
        Minecraft client = Minecraft.getInstance();
        previousChatHeight = client.options.chatHeightUnfocused().get();
        client.options.chatHeightUnfocused().set(1d);
        client.gui.getChat().clearMessages(false);
        client.gui.getChat().rescaleChat();
    }

    public static void restoreClientStatus() {
        Minecraft.getInstance().options.chatHeightUnfocused().set(previousChatHeight);
        Minecraft.getInstance().gui.getChat().rescaleChat();
    }

    /** Observe received system chat on the connected client; no synthetic status messages. */
    public static boolean clientStatusVisible() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null || gateId == null || statusLineCount < 1) return false;
        boolean synced = false;
        for (Entity entity : client.level.entitiesForRendering())
            if (entity.getUUID().equals(gateId) && entity.getType() == SololevelingModEntities.PORTAL_1.get()) synced = true;
        if (!synced) return false;
        try {
            Field field = ChatComponent.class.getDeclaredField("allMessages");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            List<GuiMessage> messages = (List<GuiMessage>) field.get(client.gui.getChat());
            if (messages.size() < statusLineCount || messages.stream().limit(32)
                    .noneMatch(message -> message.content().getString().contains(gateId.toString()))) return false;
            evidence.put("status_feedback_received", true);
            evidence.put("status_message_count", statusLineCount);
            evidence.put("client_gate_synced", true);
            return true;
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot inspect the pinned client's actual received status chat", error);
        }
    }

    public static void cleanup(ServerPlayer player) {
        Entity gate = requireGate(player);
        command(player, gate, "revoke " + player.getGameProfile().getName());
        command(player, gate, "policy public");
        require(rights(player).rule(GateAccessService.key(gate)) == null
                        && rights(player).grants().stream().noneMatch(value -> value.key().gateId().equals(gateId)),
                "The fixture cleanup must use real commands to remove only its saved gate permissions");
        gate.discard();
        player.connection.teleport(player.getX(), player.getY(), player.getZ(), previousYaw, previousPitch);
        require(PlayerGuildFunds.balance(player) == wallet, "Gate fixture cleanup changed native currency");
        evidence.put("wallet_after_cleanup", PlayerGuildFunds.balance(player));
        evidence.put("command_count", commandCount); evidence.put("fixture_cleaned", true);
    }

    private static void command(ServerPlayer player, Entity gate, String arguments) {
        require(player.server.getPlayerList().getPlayer(player.getUUID()) == player
                        && GateAccessService.nearestGate(player) == gate,
                "Commands must retain the actual connected player and nearest gate");
        long funds = PlayerGuildFunds.balance(player);
        UUID guild = guildId(player);
        var license = SocietyServices.state(player.server).civic().registration(player.getUUID());
        var inventory = player.getInventory().save(new ListTag()).copy();
        requireUnowned(player, gate);
        var source = player.createCommandSourceStack().withPermission(0);
        require(source.getEntity() == player && !source.hasPermission(1),
                "Command authority must come from the real owner identity, never an operator permission shortcut");
        try {
            int result = player.server.getCommands().getDispatcher().execute("huntergates " + arguments, source);
            require(result == 1, "Authenticated gate command failed: /huntergates " + arguments);
        } catch (CommandSyntaxException error) {
            throw new IllegalStateException("The actual Brigadier command rejected /huntergates " + arguments, error);
        }
        require(PlayerGuildFunds.balance(player) == funds && Objects.equals(guild, guildId(player))
                        && Objects.equals(license, SocietyServices.state(player.server).civic().registration(player.getUUID()))
                        && inventory.equals(player.getInventory().save(new ListTag())),
                "A gate permission command changed currency, guild membership, registration or inventory");
        requireUnowned(player, gate);
        commandCount++;
        evidence.put("no_currency_change", true); evidence.put("no_membership_change", true);
        evidence.put("no_registration_change", true); evidence.put("no_inventory_change", true);
        evidence.put("native_owner_unchanged", true);
    }

    private static void requireUnowned(ServerPlayer player, Entity gate) {
        require(!GateOperationsManager.isOwnedGate(gate)
                        && SocietyServices.nativeData(player.server).getGateMiningOperation(gate.getUUID()) == null,
                "Entry permission must not create native ownership or a mining operation");
    }

    private static UUID guildId(ServerPlayer player) {
        var guild = GuildSavedData.get(player.server.overworld()).getGuildForPlayer(player.getUUID());
        return guild == null ? null : guild.id;
    }

    private static Entity requireGate(ServerPlayer player) {
        Entity gate = player.serverLevel().getEntity(gateId);
        require(gate != null && GateAccessService.nearestGate(player) == gate, "The saved gate fixture is no longer nearby");
        return gate;
    }

    private static GateRightsState rights(ServerPlayer player) {
        var state = SocietyServices.state(player.server);
        require(state != null, "The native civic gate-rights carrier is unreadable");
        return state.civic().gateRights();
    }

    private static Grant grant(ServerPlayer player, Entity gate, Authority authority) {
        return rights(player).grants().stream().filter(value -> value.key().equals(GateAccessService.key(gate))
                && value.recipient().equals(playerId) && value.authority() == authority).findFirst()
                .orElseThrow(() -> new IllegalStateException("The actual command did not store the expected gate grant"));
    }

    private static boolean allowed(ServerPlayer player, Entity gate, Mode mode) {
        return GateAccessService.authorize(player, gate, mode).allowed();
    }

    private static Map<String, Object> ruleEvidence(Rule rule) {
        return Map.of("gate_uuid", rule.key().gateId().toString(), "dimension", rule.key().dimension(),
                "country", rule.country(), "restriction", rule.restriction().name(),
                "mandate", rule.mandate().toString(), "issued_cycle", rule.issuedCycle());
    }

    private static Map<String, Object> grantEvidence(Grant grant) {
        return Map.of("gate_uuid", grant.key().gateId().toString(), "dimension", grant.key().dimension(),
                "recipient", grant.recipient().toString(), "mode", grant.mode().name(),
                "authority", grant.authority().name(), "issuer", grant.issuerUUID().toString(),
                "country", grant.country(), "mandate", grant.mandate().toString(),
                "issued_cycle", grant.issuedCycle(), "expires_cycle", grant.expiresCycle());
    }

    private static void require(boolean value, String reason) {
        if (!value) throw new IllegalStateException(reason);
    }
}
