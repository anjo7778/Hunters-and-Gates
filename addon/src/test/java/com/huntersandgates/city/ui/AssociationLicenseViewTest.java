package com.huntersandgates.city.ui;

import com.huntersandgates.city.ui.CityInstitutionService.LicenseView;
import com.huntersandgates.society.civic.CivicState.LicenseStatus;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class AssociationLicenseViewTest {
    private final LicenseView unregistered = new LicenseView(LicenseStatus.UNREGISTERED,true,false);
    private final LicenseView active = new LicenseView(LicenseStatus.ACTIVE,true,false);

    @Test void onlyTheDisplayedRegistrationActionIsAvailable() {
        assertTrue(unregistered.permits("register",unregistered));
        assertFalse(unregistered.permits("disclosure",unregistered));
        assertFalse(unregistered.permits("license_card",unregistered));
        assertFalse(active.permits("register",active));
        assertTrue(active.permits("license_card",active));
        assertFalse(active.permits("disclosure",unregistered));
    }

    @Test void changesToDisclosureOrStatusRequireRefresh() {
        var concealed = new LicenseView(LicenseStatus.ACTIVE,true,true);
        var suspended = new LicenseView(LicenseStatus.SUSPENDED,true,false);
        assertFalse(concealed.permits("disclosure",active));
        assertTrue(concealed.permits("disclosure",concealed));
        assertFalse(suspended.permits("license_card",active));
        assertFalse(suspended.permits("register",suspended));
        assertTrue(suspended.permits("disclosure",suspended));
    }

    @Test void otherIdentitiesCannotUsePersonalLicenseActions() {
        var staff = new LicenseView(LicenseStatus.ACTIVE,false,false);
        assertFalse(staff.permits("license_card",staff));
        assertFalse(staff.permits("disclosure",staff));
        assertFalse(active.permits("disclosure",null));
    }
}
