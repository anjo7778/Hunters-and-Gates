package com.huntersandgates.phone;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PhonePreferencesTest{
    @Test void masterAndCategoriesAreIndependentOfDisclosure(){
        var initial=new PhonePreferences.Settings(false,PhonePreferences.DEFAULT_MASK);
        assertFalse(initial.notification(PhonePreferences.GATES));
        assertFalse(initial.sharesMana());
        var selective=new PhonePreferences.Settings(true,PhonePreferences.MESSAGES|PhonePreferences.SHARE_MANA);
        assertTrue(selective.notification(PhonePreferences.MESSAGES));
        assertFalse(selective.notification(PhonePreferences.SERVICES));
        assertFalse(selective.notification(PhonePreferences.GATES));
        assertFalse(selective.notification(PhonePreferences.SHARE_MANA));
        assertTrue(new PhonePreferences.Settings(false,PhonePreferences.SHARE_MANA).sharesMana());
        assertThrows(IllegalArgumentException.class,()->new PhonePreferences.Settings(false,16));
    }
    @Test void leaseBindsOwnerExpiryAndExactSavedPreferences(){
        UUID owner=UUID.randomUUID(),token=UUID.randomUUID();
        var before=new PhonePreferences.Settings(false,PhonePreferences.DEFAULT_MASK);
        assertTrue(PhonePreferences.sameLease(owner,owner,token,token,10,1210,before,before));
        assertFalse(PhonePreferences.sameLease(owner,owner,token,token,10,1211,before,before));
        assertFalse(PhonePreferences.sameLease(owner,UUID.randomUUID(),token,token,10,11,before,before));
        assertFalse(PhonePreferences.sameLease(owner,owner,token,token,10,11,before,new PhonePreferences.Settings(true,7)));
        assertFalse(PhonePreferences.valid(-1));
    }
}
