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
