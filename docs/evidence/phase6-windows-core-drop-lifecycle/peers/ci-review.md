{
  "schema": 1,
  "kind": "independent_frozen_public_original_drop_witness_source_peer",
  "status": "CLEAR_STATIC_SCOPE_NO_MATERIAL_FINDING",
  "parent": "db6aaabee1934fc55d98aac49adb1dd622af7ea8",
  "path": "addon/src/gameTest/java/com/huntersandgates/test/NativeCoreCollectionObservation.java",
  "baseline": {
    "size_bytes": 21464,
    "sha256": "7f25accb7ec34f355b38f16f5785a5f230bff1e6c7e488a620681ee925aa0da8",
    "git_blob": "23bb3e48335c8dac49041152843f898a2d3f0cbb"
  },
  "candidate": {
    "size_bytes": 33630,
    "sha256": "ca3cc2748b5f5b013eece87b5d0945fd77ef410378ab7f5bb8fdf63ca74dcab5",
    "git_blob": "b212dbacd6ddb971b5d91521b9dd4ec0ca058619"
  },
  "patch": {
    "size_bytes": 15378,
    "sha256": "1b822cead51d2056aff00ba956b4b72c296ebdbe3010fded1fbae41e050269cc",
    "git_blob": "a4f04e0723af24f2d779677a6ba4404a76529713"
  },
  "indexed_derivation": {
    "size_bytes": 14629,
    "sha256": "cfc8dc05ab9353c35c1a865d23272d9d52459476232b2abb35d9321abccb56a1",
    "git_blob": "1e6b89cc78094fee501716fcc29acbc1f911fb26"
  },
  "reviewed_inputs": {
    "manifest": {
      "size_bytes": 2212,
      "sha256": "3e4adff00f8f6c2e94c57751517d5149bedfee5fe68913b8ea5c481156e8452d",
      "git_blob": "05610348c87d9b90bbd0b477c0fcab0c826b32a2"
    },
    "source_map": {
      "size_bytes": 209,
      "sha256": "0e71072c02ec154582f0890295d3a98a93c2d531afa01f75a659b22733227f3f",
      "git_blob": "d87e6f69219a2b5e8e397eb399af35203dae68ba"
    },
    "api": {
      "size_bytes": 9862,
      "sha256": "7da40ec578abcc71899f327d2c7b8e00c8690841203f5d11790830434d245436",
      "git_blob": "81e333581dc92e0e7aa8841d230f933e4d12f8f8"
    },
    "design": {
      "size_bytes": 5110,
      "sha256": "2d89b90fdf10ef77788cf7a8447cf53796449c9ebe3e6f05a070181383bcbf51",
      "git_blob": "8b857870463e4ba23ba1a4b2b4a0d7102021407f"
    },
    "author_review": {
      "size_bytes": 6187,
      "sha256": "813e66d358251093f9341868aa6556fd0c30f6a2a0d7ca8b64d92bcc1efffe71",
      "git_blob": "871aa224890aa113a857688c0793e5344d432ceb"
    },
    "author_proof": {
      "size_bytes": 2168,
      "sha256": "22629a6ef899ca211e4caf797d59581789a129f572377be74d09cca896852aad",
      "git_blob": "082b5b0968933cdc3863b374a27a5a77101e7926"
    },
    "serialization_projection": {
      "size_bytes": 1915,
      "sha256": "397e08e625a55f75bd96bdfd0d6e26b83f021d1792d69f93eefdb23dfef148a0",
      "git_blob": "20db85bb2218e48796ff929841327c642674d9cc"
    }
  },
  "whole_source_preservation": {
    "indexed_spans": 7,
    "unified_hunks": 6,
    "forward_reverse_exact": true,
    "protected_original_methods": 24,
    "original_arm_finish_close_exact_after_removing_one_added_bridge_each": true,
    "independent_literal_checks": 65,
    "checker_scope": "Pure V8 string reconstruction and source assertions, not a Java or behavior-model test."
  },
  "api_review": {
    "primary_sources": {
      "api_pickup": {
        "size_bytes": 4016,
        "sha256": "cab9c5c58a63f07e3fed7e69321fb113eebffa817d39f4075c19149ca86eaa1f",
        "git_blob": "70c69ac5a34f132214b5bf6fefd389af4f8f7629"
      },
      "api_leave": {
        "size_bytes": 1142,
        "sha256": "dfc4dca4d27057da82b172f5276acd084f4238caf2c1e6079ac2ab14d73f5bff",
        "git_blob": "68421037a0e46c24fa69bf3a0c83480cdf4986a0"
      },
      "api_item_patch": {
        "size_bytes": 6507,
        "sha256": "6c48c1cacf8fa9b7afcb61f8b541782a6a5d0b48a4d32ae2868f1e2fe637e489",
        "git_blob": "71d2564a7f6dd67dea58bdc981b3ad1658bee539"
      },
      "api_level_patch": {
        "size_bytes": 16786,
        "sha256": "d9dc7428b5467f35b42e9f972b3eb9079312e660755b77b6be1f880ed88e6249",
        "git_blob": "30cdaf00ed7bc897b27e66024ae37422106f68c2"
      },
      "api_hooks": {
        "size_bytes": 59299,
        "sha256": "83f577d8c146b0bb80e359054cc490829b3664ffbaf3b61a2cb141c6d2cc61ff",
        "git_blob": "c0202f84b30303c24e14d41eeebb5f0161c31552"
      }
    },
    "release_binding": "Retained81e333 binds version21.1.259 through its official version changelog/PR3627 to immutable upstream3cae64530de368936d4c07497d3f0a25e2f9ffec. I independently rehashed and read the retained exact primary API and call-order sources. This is not a new installed-class/source-JAR byte comparison.",
    "signature_pattern": "Exact current executed NPC fixture986d lines216–236 uses the same explicit EventPriority,false,eventClass,Consumer registration and retained listener unregistration pattern. New ItemEntity.getTarget is present in retained primary71d256 lines130–137; getRemovalReason is already used in unchanged helper23bb.",
    "pre": "Only reads current event TriState, held item pickup-delay/target and actual callback player after exact item/thread/level match. LOWEST is a listener position, not proof that no later equal-priority listener changes the result. No setCanPickup.",
    "post": "Original public patch places the Post event after Inventory.add returns true and before take/discard. Reads original-copy and live-current counts once each. A difference is not labeled actual transfer or inventory delta; mutable other-listener effects remain possible.",
    "leave": "Only records actual tracking-end callback for the held item, current reason/removed/alive/count, and one bounded callback stack. Does not require alive, so removal events are not filtered out. Tracking-end alone does not establish pickup/destruction/unload cause.",
    "recipient": "All actual pickup players matching the item are observable. Expected player reference/UUID comparisons are output fields, not a filter or an ownership decision."
  },
  "lifecycle_and_scope": {
    "gates": "Existing npcAegisAcquisition Watch plus existing npcCoreDamageObservation opt-in; no new property or fixture branch.",
    "identity": "Exact held ItemEntity object; Watch creating thread; held original Level and leave-event Level. Same-UUID replacement is not followed. Existing phase0 arm occurs once after original-drop discovery, and original finish is called at lot-present/terminal/close.",
    "registration": "Static noncapturing Consumers; active becomes true only after all three registrations succeed. Partial registration remains inactive and independently attempts every unregister. Pending static-listener cleanup is retried before a future arm.",
    "cleanup": "Finish marks inactive under state lock before unregister/serialization. Close retries unfinished removal and clears added Level/state references before the unchanged original cleanup. Event paths recheck active/current Watch under state lock. No newly retained player/item references in listener closures.",
    "exceptions": "Added registration, callback, stack, serialization, and cleanup exceptions are contained. Stack failure leaves scalar capture possible and explicitly unavailable. Original collection/damage/target methods and native operations/results/exceptions are byte-preserved."
  },
  "bounds": {
    "matched_attempts": {
      "pre": 64,
      "post": 16,
      "leave": 4
    },
    "rows": "first/latest successful rows only; sole successful row is not duplicated; over-cap attempts increment explicit omissions",
    "stack": "One first-leave request; inspect at most25 frames to detect more, retain at most24 bounded128-character strings. Stored once at top level.",
    "payload_bytes": 8192,
    "line_chars": 512,
    "errors_and_omissions_explicit": true,
    "projection": "Author full six-row/24-frame ASCII V8 shape is8079B with113B headroom. This is not JVM/Gson or universal Unicode proof. Runtime complete UTF8/line refusal remains authoritative; payload overflow emits HG_NPC_CORE_DROP_UNAVAILABLE and preserves original behavior."
  },
  "non_mutation_review": "New callback block has no inventory/authority lookup and no item/stack/pickup-delay/target/health/movement/ownership mutation. No new gameplay call, altered timer/cadence, condition, acceptance result, or fixture input.",
  "limits": [
    "No source compilation, event-bus runtime, native efficacy, pickup cause or new acceptance is claimed.",
    "A missing/over-cap/error callback remains unknown; a leave reason/stack must be interpreted as observed, without manufacturing the recipient.",
    "Concrete complete-tree/ordered-parent verification is a separate next review; this source peer binds exact listed blobs only."
  ],
  "remaining_blockers": [],
  "created_by": "/root/phase6_ci_audit",
  "independent_checker": {
    "size_bytes": 6418,
    "sha256": "b2a1950cf676ec4d4b61e196abc80490d6b7fbdb9681df110c6fc6def6d3c199",
    "git_blob": "c0e2a22c7c591fcdae899938f665026853e7f519"
  },
  "independent_proof": {
    "size_bytes": 8081,
    "sha256": "32dfe165cbad7eb5179435141d2831e84003545671ae732b40f5fb5a6a34c3b4",
    "git_blob": "bb965805fc603736ab55a5666d42f43019998599"
  }
}
