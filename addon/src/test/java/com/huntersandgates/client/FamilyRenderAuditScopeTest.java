package com.huntersandgates.client;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FamilyRenderAuditScopeTest {
    static { System.setProperty("huntersgates.clientSmoke","true"); }
    @BeforeEach void clear(){
        FamilyRenderAudit.reset("denied_root");FamilyRenderAudit.reset("ordinary_root");FamilyRenderAudit.reset("outside");
    }
    @Test void laterQualifiedRenderingCannotBecomeEarlierUnqualifiedCoverage(){
        try(var scope=FamilyRenderAudit.isolate(Set.of("denied_root"))){
            FamilyRenderAudit.drawn("denied_root","sans","qualified_field");
            assertTrue(FamilyRenderAudit.saw("denied_root"));
        }
        assertFalse(FamilyRenderAudit.saw("denied_root"));
        FamilyRenderAudit.drawn("denied_root","sans","unauthorized_field");
        assertTrue(FamilyRenderAudit.saw("denied_root"));
    }
    @Test void isolationCannotEraseAnExistingUnauthorizedObservation(){
        FamilyRenderAudit.drawn("denied_root","sans","unauthorized_field");
        try(var scope=FamilyRenderAudit.isolate(Set.of("denied_root"))){
            FamilyRenderAudit.reset("denied_root");
            FamilyRenderAudit.drawn("denied_root","sans","qualified_field");
        }
        assertEquals(Set.of("sans:unauthorized_field"),FamilyRenderAudit.snapshot().get("denied_root"));
    }
    @Test void originalCoverageAndUnrelatedScenesSurviveScopeCleanup(){
        FamilyRenderAudit.drawn("ordinary_root","sans","original");
        var scope=FamilyRenderAudit.isolate(Set.of("ordinary_root"));
        FamilyRenderAudit.reset("ordinary_root");
        FamilyRenderAudit.drawn("ordinary_root","sans","qualified_extra");
        FamilyRenderAudit.drawn("outside","other","actual");
        scope.close();scope.close();
        assertEquals(Set.of("sans:original"),FamilyRenderAudit.snapshot().get("ordinary_root"));
        assertEquals(Set.of("other:actual"),FamilyRenderAudit.snapshot().get("outside"));
    }
}
