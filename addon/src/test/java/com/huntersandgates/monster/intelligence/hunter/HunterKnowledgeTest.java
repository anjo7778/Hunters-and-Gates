package com.huntersandgates.monster.intelligence.hunter;

import org.junit.jupiter.api.Test;

final class HunterKnowledgeTest {
    @Test void fieldEvidenceChangesOnlyCompatiblePreferences(){HunterKnowledgeAssertions.fieldEvidenceChangesOnlyCompatiblePreferences();}
    @Test void survivorRequiresExactOutcomeAndReturn(){HunterKnowledgeAssertions.survivorRequiresExactOutcomeAndReturn();}
    @Test void academyKeepsWitnessAndCannotLaunderReports(){HunterKnowledgeAssertions.academyKeepsWitnessAndCannotLaunderReports();}
    @Test void boundedPersistenceAndOperationContinuity(){HunterKnowledgeAssertions.boundedPersistenceAndOperationContinuity();}
}
