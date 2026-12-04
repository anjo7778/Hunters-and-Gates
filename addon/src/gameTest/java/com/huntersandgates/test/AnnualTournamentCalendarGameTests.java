package com.huntersandgates.test;

import com.huntersandgates.tournament.AnnualTournamentSchedule;
import com.huntersandgates.tournament.TournamentSavedData;
import com.huntersandgates.tournament.TournamentState;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native save codec and original proposal-owner component acceptance, not a physical tournament. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class AnnualTournamentCalendarGameTests {
    @GameTest(template="empty",batch="evolution_annual_calendar",timeoutTicks=40)
    public static void nativeEvolutionAnnualCupProposalAndSchedulePersistTogether(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var state = new TournamentState();
        var site = new TournamentState.ArenaSite(new UUID(1,1),"Controlled venue",
                new TournamentState.Arena("minecraft:overworld",100,70,100,12));
        helper.assertTrue(state.registerArena(site),"The original tournament owner registers one controlled arena record");
        var legacy = new TournamentSavedData(state).save(new CompoundTag(),registries);
        var original = TournamentSavedData.load(legacy,registries);
        helper.assertTrue(original.healthy() && !original.annualSchedule().enabled()
                && legacy.equals(original.save(new CompoundTag(),registries)), "Legacy files remain exactly unchanged and opt out");
        UUID epoch = new UUID(2,2), foreign = new UUID(3,3);
        var configured=legacy.copy();configured.putInt("schema",2);
        var a=new CompoundTag();a.putString("epoch",epoch.toString());a.putLong("first_year",2);a.putLong("last_offered_year",0);
        configured.put("annual",a);
        var saved=TournamentSavedData.load(configured,registries);
        helper.assertTrue(saved.healthy() && saved.annualSchedule().enabled(),"Controlled owner policy restores without issuing any event");
        helper.assertTrue(saved.proposeAnnual(foreign,365,19,site,0,100,42)==null
                && saved.proposeAnnual(epoch,364,19,site,0,100,42)==null && saved.state().events().isEmpty(),
                "An incorrect epoch or early date cannot open registration");
        var event=saved.proposeAnnual(epoch,365,19,site,0,100,42);
        helper.assertTrue(event!=null && event.id().equals(AnnualTournamentSchedule.eventId(19,2))
                && event.createdCycle()==100 && event.rules().kind()==TournamentState.Kind.INTERNATIONAL
                && event.entrants().isEmpty() && event.prizePool()==0
                && event.status()==TournamentState.Status.ENROLLMENT && saved.state().nextOfferCycle()==state.nextOfferCycle()
                && saved.annualSchedule().lastOfferedYear()==2,"The original owner opens only an unfunded enrollment and preserves its ordinary schedule");
        helper.assertTrue(saved.proposeAnnual(epoch,366,19,site,0,101,43)==null && saved.state().events().size()==1,
                "The same civil year cannot open twice");
        var checkpoint=saved.save(new CompoundTag(),registries);
        var restored=TournamentSavedData.load(checkpoint,registries);
        helper.assertTrue(restored.healthy() && restored.state().event(event.id()).equals(event)
                && restored.annualSchedule().equals(saved.annualSchedule())
                && checkpoint.equals(restored.save(new CompoundTag(),registries)),
                "Actual NBT save restores the original proposal and watermark together");
        helper.assertTrue(restored.proposeAnnual(epoch,366,19,site,0,102,44)==null
                && restored.proposeAnnual(epoch,730,19,site,0,200,45)==null
                && restored.annualSchedule().lastOfferedYear()==2,
                "A replayed year or occupied arena cannot consume another proposal");
        var bad=checkpoint.copy();bad.getCompound("annual").putLong("first_year",2);
        var quarantine=TournamentSavedData.load(bad,registries);
        helper.assertTrue(!quarantine.healthy() && quarantine.save(new CompoundTag(),registries).equals(bad),
                "Invalid annual schedule preserves the original tournament archive read-only");
        helper.succeed();
    }
}
