package com.huntersandgates.city.ui;

import com.huntersandgates.city.ui.CityInstitutionService.LicenseView;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.society.civic.CivicState.LicenseStatus;
import java.io.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Desk boundary tests. No world, Waystone discovery, registration or contract is created. */
final class AssociationOnboardingTest {
    private final ImportedDeskVisits<Object,Object,Position> visits =
            new ImportedDeskVisits<>(Set.of("association"));
    private final Object viewer = new Object(), desk = new Object();
    private final Position door = new Position(12,64,0);

    @Test void walkingDirectionsNeverSubstituteForTheCounterClick() {
        visits.activate("association",desk);
        var leg = new OfficeRoadArrival<>("association","plan",visits);
        var hint = leg.atRoad("office","plan",visits,false,
                current -> current == desk ? Optional.of(List.of(door)) : Optional.empty());
        assertFalse(hint.waitForExit());
        assertTrue(hint.message().contains("12, 64, 0"));
        assertNull(visits.current(viewer,10,true));
        assertFalse(visits.observe(viewer,"association",door,10,current -> false));
        assertNull(visits.current(viewer,11,false));
        assertTrue(visits.observe(viewer,"association",door,12,current -> current == desk));
        assertSame(desk,visits.current(viewer,12,true).desk());
        assertSame(desk,visits.current(viewer,13,false).desk());
        assertNull(visits.current(viewer,13,false));
    }

    @Test void closedReplacedOrUnreviewedCounterCannotSupplyADoor() {
        var unopened = new OfficeRoadArrival<>("association","plan",visits);
        visits.activate("association",desk);
        assertTrue(unopened.atRoad("office","plan",visits,false,
                current -> fail("unreviewed")).message().contains("unavailable"));
        var leg = new OfficeRoadArrival<>("association","plan",visits);
        assertTrue(leg.atRoad("office","replaced",visits,false,
                current -> fail("wrong plan")).message().contains("unavailable"));
        assertTrue(leg.atRoad("office","plan",visits,false,
                current -> Optional.empty()).message().contains("unavailable"));
        assertTrue(visits.observe(viewer,"association",door,12,current -> current == desk));
        var closed = leg.atRoad("office","plan",visits,false,current -> {
            visits.close("association",desk);
            visits.activate("association",new Object());
            return Optional.of(List.of(door));
        });
        assertTrue(closed.message().contains("unavailable"));
        assertNull(visits.current(viewer,13,false));
        var restarted = new ImportedDeskVisits<Object,Object,Position>(Set.of("association"));
        restarted.activate("association",new Object());
        assertTrue(leg.atRoad("office","plan",restarted,false,
                current -> fail("different installation")).message().contains("unavailable"));
    }

    @Test void onlyLicensedPlayerRankersGetTheirOwnAssignmentDirections() {
        for (var status : LicenseStatus.values()) {
            for (boolean concealed : List.of(false,true)) {
                var view = new LicenseView(status,true,concealed);
                assertTrue(view.assignmentHint(false,false,new CompoundTag(),0).isEmpty());
                assertTrue(new LicenseView(status,false,concealed).assignmentHint(true,false,new CompoundTag(),0).isEmpty());
                if (status == LicenseStatus.ACTIVE) {
                    assertTrue(view.assignmentHint(true,false,new CompoundTag(),0).orElseThrow().contains("Accept Raid Contract"));
                    assertTrue(view.assignmentHint(true,true,new CompoundTag(),0).orElseThrow().contains("guild career"));
                } else {
                    assertTrue(view.assignmentHint(true,false,new CompoundTag(),0).isEmpty());
                    assertTrue(view.assignmentHint(true,true,new CompoundTag(),0).isEmpty());
                }
                assertFalse(view.permits("register",new LicenseView(status,true,!concealed)));
                assertEquals(status == LicenseStatus.UNREGISTERED,view.permits("register",view));
            }
        }
    }

    private static final String PREFIX = "hs_ranker_field_contract_";
    private static final LicenseView ACTIVE = new LicenseView(LicenseStatus.ACTIVE,true,false);

    private static CompoundTag assignment(String type, int rank) {
        var tag = new CompoundTag();
        tag.putString(PREFIX+"type",type);
        tag.putInt(PREFIX+"target_rank",rank);
        tag.putLong(PREFIX+"accepted_cycle",10);
        tag.putLong(PREFIX+"expires_cycle",type.equals("RAID") ? 13 : 12);
        tag.putLong(PREFIX+"reward",3200);
        tag.putInt(PREFIX+"fame",1);
        tag.putInt(PREFIX+"reputation",1);
        return tag;
    }

    private static CompoundTag reload(CompoundTag input) throws IOException {
        var bytes = new ByteArrayOutputStream();
        NbtIo.write(input,new DataOutputStream(bytes));
        return NbtIo.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
    }

    @Test void acceptedContractSurvivesReadsAndReloadWithoutAnotherAcceptancePrompt() throws IOException {
        var original = assignment("RAID",1);
        var saved = reload(original);
        var expected = ACTIVE.assignmentHint(true,false,original,10).orElseThrow();
        assertTrue(expected.contains("E or higher"));
        assertTrue(expected.contains("/huntergates readiness"));
        assertFalse(expected.contains("Accept Raid Contract"));
        assertEquals(expected,ACTIVE.assignmentHint(true,false,saved,13).orElseThrow());
        assertEquals(expected,ACTIVE.assignmentHint(true,false,saved,13).orElseThrow());
        assertTrue(ACTIVE.assignmentHint(true,false,saved,14).orElseThrow().contains("expired"));
        assertEquals(original,saved);
    }

    @Test void guildAndRevocationOverrideAnySavedIndependentDirections() throws IOException {
        var saved = reload(assignment("EMERGENCY",6));
        var assist = ACTIVE.assignmentHint(true,false,saved,12).orElseThrow();
        assertTrue(assist.contains("Assist another raid"));
        assertTrue(assist.contains("S or higher"));
        assertTrue(ACTIVE.assignmentHint(true,true,saved,12).orElseThrow().contains("guild career"));
        assertTrue(ACTIVE.assignmentHint(false,false,saved,12).isEmpty());
        for (var status : LicenseStatus.values()) if (status != LicenseStatus.ACTIVE)
            assertTrue(new LicenseView(status,true,false).assignmentHint(true,false,saved,12).isEmpty());
        assertTrue(ACTIVE.assignmentHint(true,false,saved,13).orElseThrow().contains("expired"));
        assertEquals(assignment("EMERGENCY",6),saved);
    }

    @Test void partialOrStaleNativeDataCannotSuggestARaid() {
        var original = assignment("RAID",1);
        for (var key : original.getAllKeys()) {
            var copy = original.copy();
            copy.remove(key);
            assertTrue(ACTIVE.assignmentHint(true,false,copy,11).isEmpty(),key);
        }
        assertTrue(ACTIVE.assignmentHint(true,false,original,9).isEmpty());
        assertTrue(ACTIVE.assignmentHint(true,false,assignment("unknown",2),11).isEmpty());
        assertTrue(ACTIVE.assignmentHint(true,false,assignment("RAID",7),11).isEmpty());
        original.putInt(PREFIX+"expires_cycle",13);
        assertTrue(ACTIVE.assignmentHint(true,false,original,11).isEmpty());
        original.putLong(PREFIX+"expires_cycle",10);
        assertTrue(ACTIVE.assignmentHint(true,false,original,11).isEmpty());
    }
}
