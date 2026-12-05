# Retained Core absence-log reader — preparation only

This new fixed reader can recover the existing complete `gametest-without-society/logs/latest.log` from retained copy artifact 15927006543. It does not request the spent original artifact 15925202216 or any Actions log. The original Core run remains failed; the only recovered failure currently identifies a five-condition tournament-return assertion, and its failing condition is unknown.

The successful first reader 2f55bbd retained the original archive but omitted this 9,740,984-byte selected file under its 8 MiB selection cap. Its complete hash is already recorded in the first receipt. This separate reader binds that exact file and uses an explicit selection cap of exactly 9,740,984 bytes. The existing 32 MiB member and gzip-output ceiling, 4 MiB portable aggregate, 512 MiB combined expansion and 90-day custody are unchanged. The spent reader is not edited.

The new helper must be a sole child of 2f55bbd. It verifies the fixed successful push run and job, the retained artifact metadata, nine complete source bodies, the exact first receipt, the exact original ZIP and every member in both ZIP layers. The entire inner manifest must match the first receipt, and all original hashes and the clean checkout are checked again after processing.

Portable order is the new inspection receipt, the complete first receipt, the complete absence file log, then the complete binary original ZIP. Any compressed or aggregate omission is explicit. The original ZIP remains retained even if its portable export does not fit. The archived log already reflects the collector's scrubbing and possible UTF-8 replacement; exact recovery cannot undo prior losses or restore the unavailable native Actions log.

The producer performs no diagnostic interpretation or verifier/native execution. The decoder preserves whole bytes, uses the unchanged strict framing/JSON/base64/gzip helpers, and replays the complete first receipt against the inner manifest. The original log member's Git identity is currently computed evidence, not a directly saved or fetched body.

Author checks cover all four complete forward/reverse derivations and unified patches, all 15 unchanged non-main Python definitions plus NoRedirect, 13 unchanged decoder definitions and the complete 3,781-byte parseHostedLog-to-result prefix. The source package is ready=false. Independent reviews, the actual candidate tree, fresh root metadata, allocation and launch remain separate gates.
