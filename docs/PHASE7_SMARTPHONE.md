# Phase 7 — smartphone development checkpoint

This is an isolated, unverified Phase 7.1/7.4 source candidate, not a released or activated feature.
The roadmap remains the accepted authority. Do not merge over the other Phase 2–6 lanes.

## First playable slice

- New nonstackable `huntersgates:smartphone`, craftable from vanilla iron, glass pane, redstone and copper.
- First authenticated use binds a blank device to the player's UUID via item custom data. Foreign or malformed ownership refuses use. A phone is not a license, bank account, passport or access credential.
- The server sends a bounded read-only public news snapshot on actual item use; there is no client-to-server phone command, identity selection or payment path. A two-second native item cooldown bounds repeat access.
- Reports derive from the existing civic public projection, newest first, at most 20, preserving verification status. Anonymous subject names and free-text details are withheld; no subject UUID, private System, potential, undisclosed strength, service quote or powers enter the phone packet.
- Phone reader is non-pausing, with previous/next/close. It differentiates an empty feed from unavailable records. Close and reuse after the cooldown to refresh.
- No external dependency added. If Hunter Society is absent, the phone reports unavailable instead of fabricating news. Existing Hunter Tablet and System remain unchanged.

## Parallel implementation sequence

1. Verify item registration, recipe, ownership across save/rejoin and both hands, model and responsive phone screen.
2. Add owner-scoped contacts and bounded, idempotent event-backed inbox; persistent category notification controls with quiet defaults.
3. Add authorized guild/Association notices, actual appointments, public rankings and report-derived gate alerts; do not infer hidden gates.
4. Reuse authoritative auction/commerce and native wallet APIs. Evaluate Lightman's Currency on the exact pack before banking, savings, transfers or exchange. No duplicate gold or arbitrary conversion.
5. Bind transport, property, emergency and vehicle apps to the verified Phase 4 service interfaces. Do not expose placeholder buttons as working services.
6. Add real server-validated identity/access items, bounded scanner estimates, smartwatch and vehicle interfaces. Device possession alone never proves entitlement.
7. Run exact-source build, native GameTests, rendered client, ordinary gameplay checks, pack compatibility and release procedure before activation.

## First-slice acceptance still pending

- Craft/give and use phone in an ordinary world, verify both hands, different player refusal, malformed data refusal, reload/death/transfer behavior.
- Open against real public reports, no reports, and absent/quarantined Society; verify no private identity or hidden data in encoded payload.
- Test malformed packet bounds and responsive layout at GUI scale 2 and Auto, including long reports. Capture actual rendered proof; check gameplay continues while open.
- Verify no regression of native Tablet, SLR System, optional no-Society mode, existing saves and managed pack pins.
- Unit tests cover projection, duplicate events, cap, anonymous redaction and status. They are authored, not a claim of successful execution.

No publication, merge, or Minecraft Test Studio activation is authorized by this checkpoint alone.

## Phase 7.2 checkpoint: service inbox and contacts

The next source candidate retains owner-only recent service history in a versioned, bounded player attachment copied on death. Actual native commission and contract status records are projected as automated service notices (not authored NPC dialogue), with stable transaction IDs and no duplicate state-change alerts. Contacts are derived from actual assigned specialists on the retained records and resolved against the current disclosed civic identity, never hidden NPC profiles. The inbox never transfers money, creates contracts, completes work or claims items. Quiet by default; sneak-use toggles alerts; opt-in checks only the owning player's inventory and native service state every 200 active ticks. The phone has News, Inbox and Contacts views. Unknown or malformed saved history is preserved unavailable. History is bounded to 64 transactions; 24 messages and 24 disclosed contacts are shown per snapshot. Initial observations do not interrupt the player. Free-form NPC messaging, invitations, manual contacts, recruitment and category-specific notification controls remain pending, as do native and rendered tests.

The first compatibility run failed at the asset verifier on an unrecorded phone localization file; the new original localization and model are explicitly allowlisted and hashed with matching provenance notices rather than exempting arbitrary resources. This correction and the communications source require fresh exact-head CI.

## Phase 7.3 checkpoint: civic and recruitment notices

The phone reads the owner's registered license and verified registration, reassessment, migration and retirement reports; it does not issue licenses or expose another person's records or hidden investigations. Player-owned guild regional-office notices mirror actual native recruitment offers and outcomes only while the player is the authenticated native guild owner. These are administrative updates about NPC recruitment, NOT incoming offers to join a guild as a player. No offer is created or accepted by the phone. Contacts also derive from persisted in-person conversation checkpoints, using current disclosed identity and bounded deduplicated display. One small read-only LifeState accessor is shared; no progression or relationship rules are changed. Recruitment outcome popups obey the existing opt-in preference. Incoming invitations, reciprocal communication, emergency dispatch and per-category notification settings remain outstanding. Unit regression cases were added; native gameplay and exact-head build/render validation remain pending.

Compatibility run 46917944814 passed for previous source da8af69; it does not certify this later commit. Keep the PR draft until exact source and runtime gates pass.

## Phase 7.4 checkpoint: public achievements and reported gate crises

The phone now projects the existing CivicService public leaderboard, up to three recorded entries per category for international and actual residence scopes. Rankings use measured clears, rescues, discoveries, and other public achievements, never private strength. Ties share place; scope and evidence are shown. An Alerts tab uses MonsterSocietyServer.crisisReports, which only lists detected incidents and reported phase. It displays regional name, reported world day and advisory; it does not scan or expose unknown gates, exact hidden locations, actual monster strength or private territory. Society day and world day remain distinct. These are on-demand alerts, not live push notifications for new crises; category controls and push alerts remain pending. The packet uses a new development-only identifier and bounded records; the phone adds Ranks and Alerts and scrollable record text. Native client capture and all exact-head gates remain required. The previous source 19ff41c passed pinned-pack compatibility workflow 46919695030; the new addon is not certified by that workflow.

## Phase 7.5 checkpoint: native wallet and collection

Bank shows the actual PlayerGuildFunds balance separately from existing owner-only CommerceState payable escrow. The bounded preview includes count and full pending amount. Collect proceeds invokes the existing CommerceService.claimProceeds, including its wallet limits and payment-removal semantics. No new balance, currency or settlement implementation exists. A held-device use issues a connection-scoped 1200-active-tick quote tied to the actor, full receipt IDs/amounts and wallet balance; the single-use token is consumed before mutation, mismatched or stale quotes cannot collect, and a changed quote requires reopening. The server rechecks living player and held owned phone. The packet accepts only the token, not an amount, recipient or account ID. Replies are correlated with the active screen. Saved funds and existing wallet authority remain unchanged. Savings, merchant checkout, international transfers and optional currency policies are NOT implemented: these need an authoritative verified settlement model and integration with Phase 4/6. Lightman's Currency is still a candidate, not added here. The Java unit cases cover quote ownership, preview limits and lease rules; native collection, replay, real UI, reconnect and crash/reload evidence remain pending.

## Phase 7.6 checkpoint: auction marketplace

The Market app mirrors up to 48 existing native-commerce auction/owned escrow lots, prioritizing the player's own lots and leading bids. It shows the real item registry, count, wear, current funded bid, reserve, minimum next bid, incremental debit and closing society day. It does not sell or purchase fictitious catalog entries. A connection-scoped, single-use 1200-tick quote authorizes only the displayed action on the exact stored lot, seller, bidder and item NBT. The client sends a bounded row index, action and token, never a client-selected owner, item or price. Native CommerceService retains funding, refund, settlement, capacity, inventory, eligibility and ownership checks. Minimum bidding, unbid own auction cancellation, and owned stored-lot claims use that service. The current quote is compared again on the server thread before acting; the bank quote is invalidated after an action. Reopen the phone to request another quote. Full tooltip/component review, custom bid amounts, new sell listings, catalog storefront purchases, pagination/search beyond the 48-row preview, and Phase 6 grade-aware integration remain pending. The screen explicitly refers the player to the native market for complete item properties. Native and rendered tests remain mandatory. The previous push's ongoing addon build was not verified as completed before this checkpoint; frequent pushes cancel older PR runs, so stop feature pushes for a complete exact-head validation pass before merge.

## Phase 7.7 checkpoint: regional map and directional guidance

The Map app reads existing public saved country/city geometry, with up to 288 stable site identities and coordinates. It does not generate or inspect chunks, disclose hidden gates, mark sites as constructed, or claim road connectivity. Its north-up, aspect-preserving schematic distinguishes capitals, selected site and the local player's Overworld position if in view. Distance and compass bearing are live horizontal client calculations for the selected site, never a routed travel time; other dimensions explicitly disable guidance. It also works without Hunter Society if country records remain healthy. Geometry projection, cardinal bearing and invalid/duplicate site cases have authored unit tests, pending execution.

### Phase 4 integration dependency

PR #52 (inspected head 1f9b9114d3ffc38682be0a6b2aadcd5064e204d3) is not merged and reports incomplete acceptance. Do not copy its transport state into the phone lane or implement a parallel ticket economy. After the authoritative Phase 4 source is integrated, bind the smartphone to:
- saved InfrastructureServer facilities and TransportState public READY route records, with a native service-status projection;
- CityNavigationService.start(player, origin, destination) and stop(player) for actual road GPS;
- TransportService.quote(server, origin, destination, budget, modes) and requestPassengerTrip(player, origin, destination, modes, maximumFare) for schedules and tickets;
- owner-scoped TransportService.board and cancelTrip, with original boarding, payment, refund and route admission rules preserved.
The quote/booking action must check current facilities, mode, fare and route status on the server, preserve the active-tick clock, bind player and single-use confirmation, and display actual results; no teleport or fabricated journey. Phase 4 remains the owner of route generation and actual transport. Booking and live timetables are outstanding, not simulated by the current map. No dependencies or pack pins changed.

## Phase 7.8 — combined Phase 4 / smartphone preview

This isolated integration branch retains both source histories: Phase 4 candidate 1f9b911 and smartphone candidate cd68ffa. It does not move either source branch or the active pack. The three overlapping files were reconciled by retaining modern registration and original-art allowlists, adding phone registration and the two exact smartphone asset records. Homes shows only already-registered, physically ready Phase 4 properties that are publicly available or owned/rented by the viewing player. It never creates property records, discloses other private owners/guests or assumes an unbuilt facility is available. Native addresses, region, entrance coordinates, price and rent are projected. The current preview supports a seven-society-day rental quote or purchase; client sends only an action, row index and single-use token. The server rechecks the exact current property/version, owner scope, availability, lease expiry, held phone, and native service. CityLifeService.purchase/rent alone handles gold, deed, lease, access and keycard issuance. Existing native terminals remain available; no parallel property registry or gold account is introduced. Quotes must be refreshed after transactions; arbitrary rental duration, search, resale and guest-management UI are follow-up. This branch is experimental and not certified: both complete source-level and actual rendered/transaction validation must pass before integration or activation. PR #52 remains unmerged and blocked on native transport acceptance.

## Phase 7.9 — native identity and credential checkpoint

The combined phone now has an ID application. It projects the viewer's own registered Hunter license, nationality/residence, existing native wallet link, explicit property deed/lease/guest rights and personal vehicle ownership/rental/named keys. It never interprets merely unlocked public property or a public vehicle as a personal credential. Property cards remain the native paper keycards issued by CityLifeService; the phone only displays current permissions and does not mint replacement property cards. Four first-party physical items are registered: Hunter license, passport, bank card and vehicle key. An expiring one-use server-side phone lease permits issuance only when the exact current native record still matches, and only while the authenticated living player holds their owned phone. Items have versioned holder/target metadata, are nonstackable, and right-click inspection rechecks native data; unissued, foreign, suspended, revoked or expired credentials do not validate. No item is accepted as proof of hidden strength, free travel, free money, property access or vehicle control: existing native checks remain authoritative. Bank card payments, new passport border integration, guest-key grant/revoke from phone, replacement property cards, custom art and gameplay verification remain outstanding. Asset entries track original item definitions referring to vanilla textures; there are no redistributed texture binaries. This is source work on the isolated integration branch, not release/activation.
