# Exact-source rendered client replay review

The full rendered client replay and all three independent validators passed at `80a9b81ffcc5a3f9ed1fb6a93d56737533cc2f89`. Direct verifier functions were rerun against the extracted original artifact, without using collection CLI code. All 447 original archive members remain byte-identical after verification.

- Run: https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47144825196
- Job: `144389855744`
- Artifact: `15747586189`; `70136068` bytes
- ZIP SHA-256: `871e999c8ce7bf227b91cd9add0dab1326c82863106959aa8b196c6e7ff3932e`
- Original result SHA-256: `f4d0f0337c5aad7e88cd053b48e936b6775ebbf8fc180d3169d55710c3fa124d`
- Parent: `149a7e4c0e14068a0c9b9c27b3adb122b9822122`
- Tree: `8c642cfab04b18dbf79ca5116ede1332065d57c4`
- Result: 3528 checks, 400 primary screenshots, 447 original archive members
- Local focused tests: 76/76 `test_client_evidence.py` cases passed before publication.

## Change scope

Four diagnostic files changed: the missing native-vault metadata classifier in RenderedClientSmoke, a stricter vault-screen check in verify_client_smoke.py, focused negative controls for both vault captures, and a branch-only reusable workflow caller. The canonical client workflow, screen/menu/owner/original-item guards, full journey, action pins and deadlines are unchanged. Root's reusable three-file patch is `/home/agent/phase6-ci-review/149a7e4c-client/native-vault-capture.patch`.

## Sanctuary and reconnect evidence

Eight original sanctuary images and both original reconnect views were inspected. Real target melee dealt `0.968817949295044` health damage. Native AI sparring ran `55` ticks, moved `2.9730326691406552` blocks, and dealt `3.0` damage. Temporary bodies were cleaned; health was not refunded and no progression rewards were issued.

The same worn native iron sword, damage `37`, serial `3ad545c5-cac6-43cc-b665-32298e9556eb`, retained stack SHA-256 `3fec5a7412b9df799243fa581db423dd2e96dc234fe2f1fe8fb959ac4465338e` through deposit, both real world reopens and withdrawal. Counts change from inventory 0/storage 1 after deposit to inventory 1/storage 0 after withdrawal. Both native vault frames use the authenticated `huntersgates_sanctuary_vault` classifier and the exact native ContainerScreen/ChestMenu identity. The second real disconnect occurred inside the owned sanctuary; its live practice body was retired, the original owner checkpoint restored and no simulation resumed. Safe return is verified by server and connected-client checkpoints.

## Phone, market, combat and movement continuity

All 20 original phone images covering the twelve tabs, native bank/payment flow, owned phone, wide market, map scales and reconnect were inspected. Six additional original market/inspection/claim/native-market images and fourteen combat/movement/HUD images were inspected. The payment form visibly requests 100 gold; the result shows 9550 spendable and 100 savings from 9650/0. Later original bank state is restored to 9650/0. The market still shows the original marked worn sword and its comparison; reconnect claim returns exactly one original with components/condition intact.

## Review boundaries

- Native vault deposit and reopened 6-by-9 menus show the worn original sword in slot 0. Actual ContainerScreen/ChestMenu identity, owner, serial, count and unchanged stack SHA are verified by original receipts.
- All 12 phone applications retain readable labels and selected-tab state. The native bank deposit visibly changes 9650 available/0 savings to 9550 available/100 savings; later restored bank shows 9650/0. Market snapshots and original-item claim survive reconnect.
- Homes, Safety and Travel show explicit unavailable-world states in this client fixture. This archive does not establish complete modern property/emergency/travel service journeys.
- Temporary native skill/welcome banners and ordinary chat obscure portions of sanctuary/gallery/combat and early parkour views. Residence geometry, target bodies and native vault contents remain visible.
- No dedicated post-withdrawal or post-safe-return screenshot exists. Those outcomes are established by strict server/client custody, cleanup and return checkpoints in result.json.
- The single first-person offhand animation still has no visible hand/sword at that exact frame. Native hand/animation/draw state and recovery are recorded separately; static screenshots alone do not establish continuous motion.

- Disposable native System/level eligibility is disclosed; no natural unlock claim.
- Original vault sword is explicitly provisioned, worn, named and serialized; no acquisition or reward claim.
- Movement/combat uses native key mappings and real packets, not physical OS keyboard operation.
- Original result retains human_visual_acceptance=not_claimed.

The `original-review.json` file lists every inspected original image and its SHA-256. `archive-members.json` hashes all original ZIP members. `independent-verification.json` records the exact source and verifier-source hashes. No original receipt was edited and no human visual-acceptance flag was synthesized.
