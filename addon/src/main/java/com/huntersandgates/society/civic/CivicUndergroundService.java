package com.huntersandgates.society.civic;

import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicCrimeState.*;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.Comparator;
import java.util.List;
import java.util.SplittableRandom;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;

/** Opt-in, bounded off-screen encounters between existing native residents. No attacks on player wallets. */
public final class CivicUndergroundService {
    private CivicUndergroundService() {}

    public static int advance(MinecraftServer server, HunterSocietySavedData data, CivicState state,
                              CountryState countries, long cycle, int budget) {
        thread(server);
        if (state.crimeIntensity() == 0 || cycle < 0 || budget < 1 || countries == null) return 0;
        if (com.huntersandgates.evolution.EvolutionPolicyServer.factionsEnabled(server))
            return com.huntersandgates.evolution.faction.NativeFactionRuntime.advance(server,data,state,countries,cycle,budget);
        var services = SocietyServices.state(server); if (services == null) return 0;
        var book = state.underground();
        // This scan considers only already known profiles. It creates no NPC, location, or criminal event.
        List<SocietyHunterProfile> residents = data.allHunterProfiles().stream().filter(p -> eligible(p)
                && state.registration(p.hunterId) != null && countries.citizen(p.hunterId) != null)
                .sorted(Comparator.comparing(p -> p.hunterId)).toList();
        if (book.cells().size() < CivicCrimeState.MAX_CELLS) {
            var candidates = residents.stream().filter(p -> !book.member(p.hunterId) && p.morality <= 30 && p.greed >= 65
                    && services.life().person(p.hunterId) != null
                    && services.life().person(p.hunterId).career() == LifeState.Career.HUNTER).toList();
            for (var leader : candidates) {
                var place = countries.citizen(leader.hunterId);
                var members = candidates.stream().filter(p -> sameCity(countries,leader.hunterId,p.hunterId))
                        .limit(4).map(p -> p.hunterId).toList();
                if (members.size() >= 2) {
                    UUID id = CivicState.derived(leader.hunterId,"local_cell",cycle);
                    book.form(id,place.residence(),place.city(),Purpose.values()[Math.floorMod(id.hashCode(),Purpose.values().length)],members,cycle);
                    break;
                }
            }
        }
        List<Cell> cells = book.cells(); if (cells.isEmpty()) return 0;
        int used = 0;
        for (int offset = 0; offset < Math.min(cells.size(),Math.min(2,budget)); offset++) {
            Cell cell = cells.get((int) Math.floorMod(cycle + offset,cells.size()));
            var members = cell.members().stream().map(data::getHunterProfile).filter(CivicUndergroundService::eligible)
                    .filter(p -> inCity(countries,p.hunterId,cell.country(),cell.city())).toList();
            if (members.size() < 2 || !book.attempt(cell.id(),cycle)) continue;
            // Intensity affects real opportunities, never the evidence required to issue a warrant.
            SplittableRandom random = new SplittableRandom(cell.id().getMostSignificantBits() ^ Long.rotateLeft(cycle,17));
            if (random.nextInt(100) >= state.crimeIntensity() * 3) continue;
            SocietyHunterProfile leader = members.getFirst();
            boolean completed = switch (cell.purpose()) {
                case ROGUE -> false;
                case BLACK_MARKET -> trade(server,data,state,cell,leader,residents,countries,cycle);
                case SECRET_RESEARCH -> research(server,data,state,cell,leader,residents,countries,cycle);
            };
            if (completed) { used++; continue; }
            if (cell.purpose() == Purpose.SECRET_RESEARCH && cell.studies() > 0) continue;
            var victims = residents.stream().filter(p -> !cell.members().contains(p.hunterId) && p.marketGold >= 20
                    && sameCity(countries,leader.hunterId,p.hunterId)).toList();
            if (victims.isEmpty()) continue;
            var victim = victims.get(random.nextInt(victims.size()));
            // A third resident participates in this abstract encounter only when selected here. Being in a country alone is not evidence.
            var observers = residents.stream().filter(p -> !cell.members().contains(p.hunterId) && !p.hunterId.equals(victim.hunterId)
                    && sameCity(countries,leader.hunterId,p.hunterId)).toList();
            boolean noticed = random.nextInt(100) < 35;
            UUID observer = noticed && !observers.isEmpty() ? observers.get(random.nextInt(observers.size())).hunterId : null;
            long amount = Math.min(100L * state.crimeIntensity(),Math.max(1,victim.marketGold / 20));
            if (steal(server,data,state,countries,cell.id(),leader.hunterId,victim.hunterId,observer,amount,cycle,noticed)) used++;
        }
        return used;
    }

    /**
     * Reuse the original private trade/research transactions from an admitted
     * evolved decision. This is an internal server operation, never a client
     * assertion that a trade or research project completed.
     */
    public static boolean workExistingCell(MinecraftServer server, HunterSocietySavedData data, CivicState state,
                                           CountryState countries, UUID cellId, UUID actorId, long cycle) {
        thread(server);
        var services = SocietyServices.state(server);
        var countrySave = com.huntersandgates.country.CountryServer.data(server);
        if (!com.huntersandgates.evolution.EvolutionPolicyServer.factionsEnabled(server)
                || services == null || services.civic() != state || data != SocietyServices.nativeData(server)
                || !countrySave.healthy() || countries != countrySave.state()
                || state.crimeIntensity() == 0 || state.workCycle() != cycle) return false;
        Cell cell = state.underground().cell(cellId);
        var actor = data.getHunterProfile(actorId);
        if (cell == null || cell.lastAttemptCycle() != cycle || !cell.members().contains(actorId)
                || !eligible(actor) || !inCity(countries,actorId,cell.country(),cell.city())) return false;
        long participants = cell.members().stream().map(data::getHunterProfile).filter(CivicUndergroundService::eligible)
                .filter(p -> inCity(countries,p.hunterId,cell.country(),cell.city())).count();
        if (participants < 2) return false;
        List<SocietyHunterProfile> residents = data.allHunterProfiles().stream().filter(p -> eligible(p)
                && state.registration(p.hunterId) != null && countries.citizen(p.hunterId) != null)
                .sorted(Comparator.comparing(p -> p.hunterId)).toList();
        return switch (cell.purpose()) {
            case ROGUE -> false;
            case BLACK_MARKET -> trade(server,data,state,cell,actor,residents,countries,cycle);
            case SECRET_RESEARCH -> research(server,data,state,cell,actor,residents,countries,cycle);
        };
    }

    /** A server-owned encounter transaction. The actual native debit and credit precede any crime, memory or news claim. */
    public static boolean steal(MinecraftServer server, HunterSocietySavedData data, CivicState state, CountryState countries,
                                UUID cellId, UUID thiefId, UUID victimId, UUID encounterWitness, long amount, long cycle, boolean noticed) {
        thread(server);
        if (countries == null) return false;
        var book = state.underground(); Cell cell = book.cell(cellId);
        var thief = data.getHunterProfile(thiefId); var victim = data.getHunterProfile(victimId);
        if (state.crimeIntensity() == 0 || cell == null || !cell.members().contains(thiefId) || cell.members().contains(victimId)
                || !eligible(thief) || !eligible(victim) || amount <= 0 || amount > 100L * state.crimeIntensity()
                || victim.marketGold < amount || thief.marketGold < 0 || thief.marketGold > Long.MAX_VALUE - amount
                || !sameCity(countries,thiefId,victimId) || !inCity(countries,thiefId,cell.country(),cell.city())) return false;
        if (encounterWitness != null && (!noticed || cell.members().contains(encounterWitness) || encounterWitness.equals(victimId)
                || !eligible(data.getHunterProfile(encounterWitness)) || !sameCity(countries,thiefId,encounterWitness))) return false;
        UUID id = CivicState.derived(cellId,"wallet_theft",cycle);
        if (!book.canTransfer(id,cellId,Trade.THEFT,cycle)) return false;
        Transfer transfer = new Transfer(id,cellId,Trade.THEFT,victimId,thiefId,null,encounterWitness,amount,cycle);
        victim.marketGold -= amount; thief.marketGold += amount; book.transferred(transfer);
        if (noticed) {
            state.report(id,thiefId,cell.country(),CivicState.Offense.THEFT,victimId,CivicState.Source.WITNESS,cycle);
            if (encounterWitness != null) state.report(id,thiefId,cell.country(),CivicState.Offense.THEFT,encounterWitness,CivicState.Source.WITNESS,cycle);
            var services = SocietyServices.state(server);
            if (services != null) services.life().relationshipEvent(thiefId,victimId,LifeState.Activity.BETRAYAL,cycle,"witnessed_betrayal",cycle);
        }
        data.setDirty(); return true;
    }
    private static boolean trade(MinecraftServer server,HunterSocietySavedData data,CivicState state,Cell cell,
                                 SocietyHunterProfile buyer,List<SocietyHunterProfile> residents,CountryState countries,long cycle) {
        var services = SocietyServices.state(server); if (services == null || buyer.marketGold < 200) return false;
        for (var lot : services.commerce().lots()) {
            if (lot.status != CommerceState.LotStatus.STORED || lot.equipped || lot.owner.kind() != CommerceState.Kind.HUNTER
                    || lot.owner.id().equals(buyer.hunterId)) continue;
            var seller = data.getHunterProfile(lot.owner.id());
            if (!eligible(seller) || seller.morality > 40 || !sameCity(countries,buyer.hunterId,seller.hunterId)
                    || state.registration(seller.hunterId) == null) continue;
            long amount = Math.min(10_000,buyer.marketGold / 4);
            UUID id = CivicState.derived(cell.id(),"private_item",cycle);
            if (!state.underground().canTransfer(id,cell.id(),Trade.PRIVATE_ITEM,cycle)) return false;
            Transfer receipt = new Transfer(id,cell.id(),Trade.PRIVATE_ITEM,buyer.hunterId,seller.hunterId,lot.id,null,amount,cycle);
            if (CommerceService.purchasePrivateLot(server,data,services.commerce(),buyer.hunterId,seller.hunterId,lot.id,amount).ok()) {
                state.underground().transferred(receipt); data.setDirty(); return true;
            }
        }
        return false;
    }
    private static boolean research(MinecraftServer server,HunterSocietySavedData data,CivicState state,Cell cell,
                                    SocietyHunterProfile patron,List<SocietyHunterProfile> residents,CountryState countries,long cycle) {
        var services = SocietyServices.state(server); if (services == null || patron.marketGold < 25) return false;
        // A clandestine group pays an existing researcher to analyze its actual transaction history.
        // Completed studies make future theft less attractive; they do not reveal or create powers.
        if (state.underground().transfers().stream().noneMatch(t -> t.cell().equals(cell.id()))) return false;
        for (var provider : residents) {
            var career = services.life().person(provider.hunterId);
            if (provider.hunterId.equals(patron.hunterId) || career == null || career.career() != LifeState.Career.RESEARCHER
                    || !sameCity(countries,patron.hunterId,provider.hunterId) || provider.marketGold < 0 || provider.marketGold > Long.MAX_VALUE - 25) continue;
            UUID id = CivicState.derived(cell.id(),"private_research",cycle);
            if (!state.underground().canTransfer(id,cell.id(),Trade.RESEARCH,cycle)) return false;
            Transfer receipt = new Transfer(id,cell.id(),Trade.RESEARCH,patron.hunterId,provider.hunterId,null,null,25,cycle);
            patron.marketGold -= 25; provider.marketGold += 25; state.underground().transferred(receipt);
            services.life().recordProfessionalWork(provider.hunterId,cycle); data.setDirty(); return true;
        }
        return false;
    }
    private static boolean eligible(SocietyHunterProfile profile) {
        return profile != null && profile.hunterId != null && !profile.canonical && profile.status == HunterLifeStatus.ACTIVE
                && profile.isOperationallyIdle() && !profile.retirementRequested && profile.injuryDaysRemaining <= 0
                && profile.presenceEntityId == null;
    }
    private static boolean sameCity(CountryState countries,UUID first,UUID second) {
        if (countries == null) return false;
        var a = countries.citizen(first); var b = countries.citizen(second);
        return a != null && b != null && a.residence() == b.residence() && a.city() == b.city();
    }
    private static boolean inCity(CountryState countries,UUID id,int country,int city) {
        var resident = countries.citizen(id); return resident != null && resident.residence() == country && resident.city() == city;
    }
    private static void thread(MinecraftServer server) {
        if (server == null || !server.isSameThread()) throw new IllegalStateException("Private society operation requires the server thread");
    }
}
