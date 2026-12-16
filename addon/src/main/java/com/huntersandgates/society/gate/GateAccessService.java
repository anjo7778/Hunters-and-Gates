package com.huntersandgates.society.gate;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.civic.GateRightsState;
import com.huntersandgates.society.civic.GateRightsState.*;
import com.nexshey.huntersociety.gate.GateOperationsManager;
import com.nexshey.huntersociety.gate.GateRaidPartyManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildGateHelper;
import net.solocraft.guild.GuildSavedData;

/** Entry permissions around the native gate owner. Never owns a raid, payment, reservation or reward. */
public final class GateAccessService {
    public record Result(boolean ok, String message) {}
    private record Owner(boolean owned, GuildData guild, Ownership fingerprint) {}
    private static final double CONTROL_DISTANCE_SQUARED = 16 * 16;
    private GateAccessService() {}

    public static GateKey key(Entity gate) {
        return new GateKey(gate.getUUID(), gate.level().dimension().location().toString());
    }

    /** A menu may inspect either mode; a fresh action must supply its actual mode. */
    public static CivicState.Permit authorize(ServerPlayer player, Entity gate, Mode mode) {
        if (player == null || gate == null || player.getServer() == null) return deny("This Gate is unavailable.");
        var server = player.getServer();
        CountryServer.requireThread(server);
        // Return travel belongs to the native session even after expiry, revocation or a country policy change.
        if (returning(player, gate)) return CivicState.Permit.allow();
        if (!player.level().dimension().equals(Level.OVERWORLD))
            return deny("Return to the Overworld before requesting a new Gate entry.");
        if (gate.isRemoved() || !GuildGateHelper.isDeployableGate(gate)) return deny("This Gate is unavailable.");
        if (!player.isAlive() || player.isRemoved() || player.isSpectator()) return deny("Only an active Hunter may begin a new raid.");
        var legal = CivicService.authorizePlayerGate(player, gate);
        if (!legal.allowed()) return legal;
        var services = SocietyServices.state(server);
        if (services == null) return deny("Gate permission records could not be read. New entry is paused.");
        var rights = services.civic().gateRights();
        long cycle = cycle(server);
        Owner owner = owner(gate);
        if (owner.owned()) {
            var memberGuild = GuildSavedData.get(server.overworld()).getGuildForPlayer(player.getUUID());
            if (owner.fingerprint() == null) return deny("This Gate's current owner could not be verified.");
            if (!GateOperationsManager.isOwnedBy(gate, memberGuild)
                    && !rights.hasGuildGrant(key(gate), player.getUUID(), mode, owner.fingerprint(), cycle)) {
                return deny("This Gate requires its current guild owner's entry permission. Guild membership is optional.");
            }
        }
        Rule rule = rights.rule(key(gate));
        if (rule != null) {
            var countries = countries(server);
            if (countries == null || countries.countryAt(gate.getX(), gate.getZ()) != rule.country())
                return deny("This Gate's issuing jurisdiction needs to be reviewed before new entry.");
            if (rule.restriction() == Restriction.ASSOCIATION) {
                var license = activeRecognizedLicense(services.civic(), countries, player.getUUID(), rule.country());
                if (!license.allowed()) return license;
            }
            if (!rights.hasAuthorityGrant(key(gate), player.getUUID(), mode, rule, cycle))
                return deny(rule.restriction() == Restriction.ASSOCIATION
                        ? "Request an Association entry permit with /huntergates permit solo, party or both."
                        : "This government-restricted Gate requires a current entry permit from the world owner.");
        }
        return CivicState.Permit.allow();
    }

    /** Every human member needs their own permission; native readiness/online/distance checks run first. */
    public static CivicState.Permit authorizeParty(ServerPlayer leader, Entity gate) {
        if (leader == null || gate == null || leader.getServer() == null) return deny("This Gate is unavailable.");
        var server = leader.getServer();
        CountryServer.requireThread(server);
        var guild = GuildSavedData.get(server.overworld()).getGuildForPlayer(leader.getUUID());
        boolean hasHelpers = guild != null && !GateRaidPartyManager.lobbyGuildHelpers(gate, guild,
                SocietyServices.nativeData(server)).isEmpty();
        return authorizeParty(leader, gate, hasHelpers);
    }

    /** Uses the actual helpers passed into the native transaction when called at beginRaid. */
    public static CivicState.Permit authorizeParty(ServerPlayer leader, Entity gate, boolean hasHelpers) {
        if (leader == null || gate == null || leader.getServer() == null) return deny("This Gate is unavailable.");
        Mode mode = GateRaidPartyManager.lobbyPlayerCount(gate) <= 1 && !hasHelpers ? Mode.SOLO : Mode.PARTY;
        var own = authorize(leader, gate, mode);
        if (!own.allowed()) return own;
        for (UUID member : GateRaidPartyManager.lobbyMemberIds(gate)) {
            if (member.equals(leader.getUUID())) continue;
            var player = leader.getServer().getPlayerList().getPlayer(member);
            if (player == null) return deny("A party member is offline. Recheck the party roster before starting.");
            var permission = authorize(player, gate, mode);
            if (!permission.allowed()) return deny(player.getGameProfile().getName() + ": " + permission.reason());
        }
        return own;
    }

    /** Used only by the entry method's ownership comparison, never by native management APIs. */
    public static boolean hasEntryGrant(ServerPlayer player, Entity gate) {
        if (player == null || gate == null || player.getServer() == null) return false;
        var services = SocietyServices.state(player.getServer());
        if (services == null) return false;
        Owner owner = owner(gate);
        return owner.owned() && owner.fingerprint() != null
                && services.civic().gateRights().hasGuildGrant(key(gate), player.getUUID(), null,
                    owner.fingerprint(), cycle(player.getServer()))
                && authorize(player, gate, null).allowed();
    }

    public static Result requestAssociationPermit(ServerPlayer player, Entity gate, Mode mode) {
        var usable = controllable(player, gate);
        if (!usable.ok()) return usable;
        if (mode == null) return fail("Choose solo, party or both.");
        if (!NativeHunterAccess.isAwakened(player)) return fail("Complete Hunter awakening before requesting an entry permit.");
        var server = player.getServer();
        var services = SocietyServices.state(server);
        if (services == null) return unavailable();
        Rule rule = services.civic().gateRights().rule(key(gate));
        if (rule == null || rule.restriction() != Restriction.ASSOCIATION)
            return fail("This Gate does not issue Association entry permits. Use /huntergates status for its current access rules.");
        var countries = countries(server);
        if (countries == null || countries.countryAt(gate.getX(), gate.getZ()) != rule.country())
            return fail("The Gate's issuing jurisdiction could not be verified.");
        var legal = CivicService.authorizePlayerGate(player, gate);
        if (!legal.allowed()) return fail(legal.reason());
        var license = activeRecognizedLicense(services.civic(), countries, player.getUUID(), rule.country());
        if (!license.allowed()) return fail(license.reason());
        // A country permit never supplies the separate consent of a native guild owner.
        Owner owner = owner(gate);
        if (owner.owned()) return fail("This Gate is now guild-owned. Its owner must authorize access before its policy is reviewed.");
        long now = cycle(server);
        if (now == Long.MAX_VALUE) return fail("The world clock cannot issue another permit.");
        var grant = new Grant(key(gate), player.getUUID(), mode, Authority.ASSOCIATION,
                rule.mandate(), null, rule.country(), rule.mandate(), now, now + 1);
        try {
            boolean changed = services.civic().gateRights().grant(grant, now);
            if (!changed && !services.civic().gateRights().grants().contains(grant))
                return fail("The permit registry is full or the world clock predates the stored permit. No permission was issued.");
            if (changed) SocietyServices.changed(server);
            return ok("Association permission issued for " + label(mode) + " until world day " + (now + 1)
                    + ". Standard readiness and any solo fee still apply.");
        } catch (IllegalArgumentException | IllegalStateException invalid) { return fail(invalid.getMessage()); }
    }

    public static Result grant(ServerPlayer issuer, Entity gate, UUID recipient, Mode mode, int cycles) {
        var usable = controllable(issuer, gate);
        if (!usable.ok()) return usable;
        if (recipient == null || mode == null || cycles < 1 || cycles > 30) return fail("Choose a recipient, entry mode and duration of 1–30 world days.");
        var server = issuer.getServer();
        var services = SocietyServices.state(server);
        if (services == null) return unavailable();
        long now = cycle(server);
        if (now > Long.MAX_VALUE - cycles) return fail("The world clock cannot issue this permit.");
        Owner owner = owner(gate);
        Grant grant;
        if (owner.owned()) {
            if (owner.fingerprint() == null || owner.guild() == null || !owner.guild().canOperate(issuer.getUUID()))
                return fail("Only the current owning guild's master may grant entry permission.");
            grant = new Grant(key(gate), recipient, mode, Authority.GUILD, issuer.getUUID(), owner.fingerprint(),
                    -1, null, now, now + cycles);
        } else {
            Rule rule = services.civic().gateRights().rule(key(gate));
            if (rule == null) return fail("This unclaimed public Gate needs no additional entry permission.");
            if (!CountryServer.canEdit(issuer)) return fail("Only this world's owner may issue government or manual Association permits.");
            var countries = countries(server);
            if (countries == null || countries.countryAt(gate.getX(), gate.getZ()) != rule.country())
                return fail("The Gate's issuing jurisdiction could not be verified.");
            grant = new Grant(key(gate), recipient, mode,
                    rule.restriction() == Restriction.ASSOCIATION ? Authority.ASSOCIATION : Authority.GOVERNMENT,
                    issuer.getUUID(), null, rule.country(), rule.mandate(), now, now + cycles);
        }
        try {
            boolean changed = services.civic().gateRights().grant(grant, now);
            if (!changed && !services.civic().gateRights().grants().contains(grant))
                return fail("The permit registry is full or the world clock predates the stored permit. No permission was issued.");
            if (changed) SocietyServices.changed(server);
            return ok("Permission issued for " + label(mode) + " until world day " + (now + cycles)
                    + ". Standard readiness and any solo fee still apply.");
        } catch (IllegalArgumentException | IllegalStateException invalid) { return fail(invalid.getMessage()); }
    }

    public static Result revoke(ServerPlayer issuer, Entity gate, UUID recipient) {
        var usable = controllable(issuer, gate);
        if (!usable.ok()) return usable;
        if (recipient == null) return fail("Choose the permit holder.");
        var server = issuer.getServer();
        var services = SocietyServices.state(server);
        if (services == null) return unavailable();
        Owner owner = owner(gate);
        Authority authority;
        if (owner.owned()) {
            if (owner.guild() == null || !owner.guild().canOperate(issuer.getUUID()))
                return fail("Only the current owning guild's master may revoke its entry permissions.");
            authority = Authority.GUILD;
        } else {
            if (!CountryServer.canEdit(issuer)) return fail("Only this world's owner may revoke authority-issued entry permits.");
            Rule rule = services.civic().gateRights().rule(key(gate));
            if (rule == null) return fail("This public Gate has no authority-issued permit to revoke.");
            authority = rule.restriction() == Restriction.ASSOCIATION ? Authority.ASSOCIATION : Authority.GOVERNMENT;
        }
        if (!services.civic().gateRights().revoke(key(gate), recipient, authority)) return fail("No matching entry permit is stored for this person.");
        SocietyServices.changed(server);
        return ok("Entry permission revoked. An already committed raid can still return safely.");
    }

    /** This is an access policy, not a new gate owner; native guild claims are blocked while it is restricted. */
    public static Result configure(ServerPlayer actor, Entity gate, Restriction restriction) {
        var usable = controllable(actor, gate);
        if (!usable.ok()) return usable;
        if (!CountryServer.canEdit(actor)) return fail("Only this world's owner may change Gate access policies.");
        var server = actor.getServer();
        var services = SocietyServices.state(server);
        if (services == null) return unavailable();
        if (restriction != null && owner(gate).owned()) return fail("Release the guild's ownership before adding an authority restriction.");
        var countries = countries(server);
        int country = countries == null ? -1 : countries.countryAt(gate.getX(), gate.getZ());
        if (restriction != null && country < 0) return fail("Authority restrictions require a Gate inside a generated country's jurisdiction.");
        try {
            if (restriction == null) services.civic().gateRights().makePublic(key(gate));
            else services.civic().gateRights().configure(key(gate), country, restriction, cycle(server));
            SocietyServices.changed(server);
            return ok("Gate access policy: " + (restriction == null ? "public" : restriction.name().toLowerCase(java.util.Locale.ROOT))
                    + ". Existing committed return travel remains available.");
        } catch (IllegalArgumentException | IllegalStateException invalid) { return fail(invalid.getMessage()); }
    }

    /** Autonomous selectors have no candidate permission context; they may select public sites only. */
    public static boolean autonomousAccess(MinecraftServer server, Entity gate) {
        if (server == null || gate == null) return false;
        CountryServer.requireThread(server);
        var services = SocietyServices.state(server);
        return services != null && services.civic().gateRights().rule(key(gate)) == null;
    }

    public static CivicState.Permit authorizeClaim(MinecraftServer server, Entity gate) {
        return autonomousAccess(server, gate) ? CivicState.Permit.allow()
                : deny("This Gate's authority restriction must be released before guild ownership can be claimed.");
    }

    /** Called at actual native release/transfer mutations, including unloaded-gate transfers. */
    public static void ownershipChanged(MinecraftServer server, UUID gateId) {
        if (server == null || gateId == null) return;
        CountryServer.requireThread(server);
        var services = SocietyServices.state(server);
        if (services != null && services.civic().gateRights().invalidateGuild(
                new GateKey(gateId, Level.OVERWORLD.location().toString()))) SocietyServices.changed(server);
    }

    public static Entity nearestGate(ServerPlayer player) {
        return nearestGate(player, candidate -> true);
    }

    /** Instruments may narrow selection without changing the native interaction target. */
    public static Entity nearestGate(ServerPlayer player, java.util.function.Predicate<Entity> eligible) {
        if (player == null || !player.level().dimension().equals(Level.OVERWORLD)) return null;
        CountryServer.requireThread(player.getServer());
        return player.serverLevel().getEntitiesOfClass(Entity.class, player.getBoundingBox().inflate(16),
                gate -> !gate.isRemoved() && GuildGateHelper.isDeployableGate(gate)
                        && player.distanceToSqr(gate) <= CONTROL_DISTANCE_SQUARED
                        && eligible.test(gate))
                .stream().min(Comparator.comparingDouble((Entity gate) -> player.distanceToSqr(gate))
                        .thenComparing(Entity::getUUID)).orElse(null);
    }

    public static List<String> describe(ServerPlayer player, Entity gate) {
        var usable = controllable(player, gate);
        if (!usable.ok()) return List.of(usable.message());
        var lines = new ArrayList<String>();
        var server = player.getServer();
        var services = SocietyServices.state(server);
        if (services == null) return List.of(unavailable().message());
        Owner owner = owner(gate);
        Rule rule = services.civic().gateRights().rule(key(gate));
        lines.add("Gate " + gate.getUUID() + " · world day " + cycle(server));
        lines.add("Owner: " + (owner.owned() ? owner.guild() == null ? "unverified" : owner.guild().name : "unclaimed")
                + " · access policy: " + (rule == null ? "public" : rule.restriction().name().toLowerCase(java.util.Locale.ROOT)));
        if(NativeGateClearance.enabled()) {
            lines.add(GateClearance.requirements(NativeGateClearance.publicAssessment(gate)));
            lines.add("Site permissions are checked for each Hunter. They do not approve the raid.");
            lines.add("Use /huntergates readiness for a private check. Use /huntergates solo apply to request and attempt solo entry.");
        }
        var solo = authorize(player, gate, Mode.SOLO);
        var party = authorize(player, gate, Mode.PARTY);
        if (NativeGateClearance.enabled()) {
            lines.add("Solo site access · " + (solo.allowed() ? "Allowed here. Separate solo clearance required." : solo.reason()));
            lines.add("Party site access · " + (party.allowed() ? "Allowed here. Check every member and the current roster." : party.reason()));
        } else {
            lines.add("Solo entry permission: " + (solo.allowed() ? "accepted; standard readiness still applies" : solo.reason()));
            lines.add("Party entry permission: " + (party.allowed() ? "accepted; each player needs permission and readiness" : party.reason()));
        }
        long now = cycle(server);
        for (Grant grant : services.civic().gateRights().grants()) {
            if (grant.key().equals(key(gate)) && grant.recipient().equals(player.getUUID()) && grant.expiresCycle() > now)
                lines.add("Stored " + grant.authority().name().toLowerCase(java.util.Locale.ROOT) + " permit: "
                        + label(grant.mode()) + ", expires world day " + grant.expiresCycle() + "; current authority is rechecked on entry.");
        }
        var profile = SocietyServices.nativeData(server).getPlayerProfile(player.getUUID());
        if (profile != null && !NativeGateClearance.enabled()) lines.add("Recorded solo clears: " + profile.soloGateClears
                + ". Your current rank, power and the paid solo option determine readiness.");
        lines.add("An entry permit does not grant guild membership, mining rights or free solo clearance.");
        return List.copyOf(lines);
    }

    private static Result controllable(ServerPlayer player, Entity gate) {
        if (player == null || player.getServer() == null) return fail("A server player must use this control.");
        CountryServer.requireThread(player.getServer());
        if (gate == null || gate.isRemoved() || !GuildGateHelper.isDeployableGate(gate)) return fail("Stand within 16 blocks of an available Gate.");
        if (!player.isAlive() || player.isRemoved() || player.isSpectator()) return fail("Only an active player may manage or request entry permission.");
        if (!player.level().dimension().equals(Level.OVERWORLD) || gate.level() != player.level()
                || player.distanceToSqr(gate) > CONTROL_DISTANCE_SQUARED) return fail("Stand within 16 blocks of the Gate in the Overworld.");
        return ok("Gate available.");
    }

    private static boolean returning(ServerPlayer player, Entity gate) {
        if (!gate.level().dimension().equals(Level.OVERWORLD)) return true;
        var tag = player.getPersistentData();
        return tag.hasUUID("hs_active_gate") && gate.getUUID().equals(tag.getUUID("hs_active_gate"))
                && tag.getBoolean("hs_active_gate_entered");
    }

    static int publicSite(Entity gate) {
        var services=SocietyServices.state(gate.getServer());
        var world=countries(gate.getServer());
        if (services==null || world==null || owner(gate).owned()
                || services.civic().gateRights().rule(key(gate))!=null) return -1;
        return world.countryAt(gate.getX(),gate.getZ());
    }

    static String authority(Entity gate) {
        var services=SocietyServices.state(gate.getServer());
        if(services==null)return null;
        var owner=owner(gate);
        if(owner.owned() && owner.fingerprint()==null)return null;
        return GateClearance.site(owner.fingerprint(),services.civic().gateRights().rule(key(gate)));
    }

    /** Also used for helpers: a leader's rights never authorize another applicant. */
    static CivicState.Permit memberRights(Entity gate,UUID hunter,UUID guild,Mode mode) {
        var server=gate.getServer();
        var services=SocietyServices.state(server);
        var countries=countries(server);
        if(services==null || countries==null)return deny("Gate rights are unavailable.");
        var civic=services.civic();
        var site=key(gate);
        var rights=civic.gateRights();
        var rule=rights.rule(site);
        var owner=owner(gate);
        long now=cycle(server);
        if(owner.owned() && (owner.fingerprint()==null ||
                !owner.fingerprint().guildId().equals(guild)
                && !rights.hasGuildGrant(site,hunter,mode,owner.fingerprint(),now)))
            return deny("A Hunter needs the current owner's permission.");
        int destination=countries.countryAt(gate.getX(),gate.getZ());
        if(destination>=0) {
            var license=activeRecognizedLicense(civic,countries,hunter,destination);
            if(!license.allowed())return license;
            var lawful=civic.authorize(hunter,destination,countries,false,now);
            if(!lawful.allowed())return lawful;
        }
        if(rule!=null && (destination!=rule.country() || !rights.hasAuthorityGrant(site,hunter,mode,rule,now)))
            return deny("A Hunter needs a valid permit for this restricted Gate.");
        return CivicState.Permit.allow();
    }

    private static Owner owner(Entity gate) {
        boolean owned = GateOperationsManager.isOwnedGate(gate);
        if (!owned) return new Owner(false, null, null);
        var server = gate.getServer();
        if (server == null) return new Owner(true, null, null);
        var data = SocietyServices.nativeData(server);
        var operation = data.getGateMiningOperation(gate.getUUID());
        UUID guildId;
        long claimed;
        if (operation != null) {
            guildId = operation.guildId;
            claimed = operation.claimedAtTick;
        } else {
            try { guildId = UUID.fromString(gate.getPersistentData().getString("hs_gate_owner_id")); }
            catch (IllegalArgumentException malformed) { return new Owner(true, null, null); }
            claimed = gate.getPersistentData().getLong("hs_gate_claimed_at");
        }
        var guild = guildId == null ? null : GuildSavedData.get(server.overworld()).getGuild(guildId);
        if (guild == null || guild.ownerUUID == null || claimed < 0 || !GateOperationsManager.isOwnedBy(gate, guild))
            return new Owner(true, guild, null);
        // isOwnedBy may migrate a legacy native operation. Use its canonical timestamp after that migration.
        operation = data.getGateMiningOperation(gate.getUUID());
        if (operation != null) claimed = operation.claimedAtTick;
        if (claimed < 0) return new Owner(true, guild, null);
        return new Owner(true, guild, new Ownership(guild.id, guild.ownerUUID, claimed));
    }

    private static CivicState.Permit activeRecognizedLicense(CivicState civic, CountryState countries, UUID player, int country) {
        var license = civic.registration(player);
        if (license == null || license.status() != CivicState.LicenseStatus.ACTIVE)
            return deny("An active Hunter Association license is required for this Gate's entry permit.");
        return civic.licenseRecognized(license.country(), country, countries) ? CivicState.Permit.allow()
                : deny("This Gate's Association does not recognize the issuing license.");
    }
    private static CountryState countries(MinecraftServer server) {
        var data = CountryServer.data(server);
        return data.healthy() ? data.state() : null;
    }
    private static long cycle(MinecraftServer server) { return Math.max(0, SocietyServices.nativeData(server).getSimulationCycle()); }
    private static String label(Mode mode) { return mode == Mode.BOTH ? "solo and party entry" : mode.name().toLowerCase(java.util.Locale.ROOT) + " entry"; }
    private static CivicState.Permit deny(String message) { return CivicState.Permit.deny(message); }
    private static Result fail(String message) { return new Result(false, Objects.requireNonNullElse(message, "Gate permission could not be changed.")); }
    private static Result ok(String message) { return new Result(true, message); }
    private static Result unavailable() { return fail("Gate permission records could not be read. The original saved data is preserved."); }
}
