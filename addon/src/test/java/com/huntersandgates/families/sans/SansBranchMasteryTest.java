package com.huntersandgates.families.sans;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.progression.PowerMasteryCatalog;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SansBranchMasteryTest {
    @Test void postMasterCertificatesPreserveNativeFamilyProgression(){SansBranchMasteryChecks.main(new String[0]);}
    @Test void everyCertificateReferencesRegisteredSansAbilitiesAndUniqueIds(){
        var ids=new HashSet<>(PowerMasteryCatalog.challenges("sans").stream().map(c->c.id()).toList());
        for(var cert:SansBranchMastery.certificates()){
            assertTrue(ids.add(cert.challenge().id()));
            for(var id:cert.challenge().abilities()){
                var a=PowerCatalog.get().abilities().get(id);
                assertNotNull(a,id);assertEquals("sans",a.family(),id);
            }
        }
    }
}
