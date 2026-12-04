# Phase 6 / 3.16 regional equipment integration candidate

Isolated branch based on Phase 6 `c2467e9078037897588a0112d44225d618915b11` (PR #51), importing only four existing regional auction/freight classes and associated tests from Phase 3.16 `a659ae11b8779e841df24e3749a810a1b15e414e` (PR #55). Not a full branch merge. Other branches stay untouched.

Phase 6 native crystal-anchored appraisal retains grade, rarity, condition, enhancements and remaining charges. Apply Phase 3.16's observed 75–130% pressure exactly once, in seller suggested quote, local private-sale reserve, autonomous funded bid ceiling and relisting. Zero invalid/unique values remain unavailable. Unknown region retains neutral pressure. Player-selected reserve, actual native funds, escrow and refund flow remain authoritative.

Preserve one original stock lot with frozen listing country and route admission before funded bid. In-transit cargo cannot equip, activate, resell or trade; reject in-transit equipment slots on load. Prevent further automatic bids while a purchase or delivery is outstanding. A remote inherited original uses the same freight path. Holding time for resale starts at accessible regional arrival. Private local sales require both parties and located stock to agree; relisting cannot relocate known stock. All existing Phase 6 weapon/armor leases, accessory slots and family deadlines are retained.

Freight is the existing abstract native-day route model, not physical vehicle integration. Legacy unlocated lots retain their earlier behavior. Migration of already loaded equipment between countries, other Phase 3.16 fiscal/founding changes and Phase 3.17 industry history still need integration.

Imported the two original pressure/routing unit-test files and two native regional fixtures. Added an exact charge-adjusted price, demand isolation, unique-denial and paid artifact shipment fixture with blocked activation in transit, saved cargo, actual lawful arrival, charge debit and conserved gold. Tests are authored, not executed here. Original Phase 6 verification head is unchanged; no merge or release claimed.
