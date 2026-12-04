# Original native-modern tournament-return failure

The hosted native-modern matrix on published head `333af9fc5f147b9323441d98324437d46d007d69`, tested merge `18ef0c2ec97684a781ada79dbd55576b0a28218c`, tree `118f56778dcdcac7e4f563658ba87e66811acabf`, passed 1,128 of 1,129 native tests with no skipped cases.

The only failed case was `nativeTournamentReturnMovesOnlyAfterSectionTraversal`, reported at 23:05:04.801 UTC on 2026-12-04. Its source assertion is EntityDepartureGameTests.java line 102, after the original one-tick delay in the native_entity_departure batch (100-tick timeout).

The assertion combines five conditions: the actor reaches its saved return position, the saved return tag is removed, no cleanup remains pending, current health does not exceed its earlier snapshot, and neither independent witness is removed. The original XML/log contains no individual operand values, so this evidence does not identify which condition failed or its cause.

All 16 paid melee cases and the original native fuel case passed in this matrix. This does not supersede the separate Linux preflight fuel failure.

## Originals and verification

All eight original artifact members are preserved here. The original native log was already gzip-compressed by CI and is unchanged; its decoded 28,821,987 bytes match the source SHA-256 in original-server-logs.json. Only the original weapon-funds text log is newly losslessly compressed. The exact published source of the failed fixture is included separately as a lossless gzip.

receipt.json records every original/stored byte count and SHA-256, each artifact member or Git source, the original archive digest, the combined assertion, and exact XML results. Artifact payloads were compared to the retained original ZIP. These results precede the unpublished follow-up corrections.

[Original CI job](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47433144412/job/145391372177)
