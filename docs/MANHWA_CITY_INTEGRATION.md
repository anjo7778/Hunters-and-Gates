# Manhwa immersion / city completion integration

This draft integration combines the exact source parents:

- Manhwa immersion PR #64: `30ca9a0a0ac34c449a5c2ed1a5e936b279a64365`
- Phase 4 PR #52: `e5c9575f2b0721eecfd25c4be5f287c915ee7b50`
- Common base: `0ee7d04ae382e763f98d4ac86c9cdd319c1bb141`

The integration tree preserves both development lanes without moving either source branch or main. It incorporates 111 disjoint immersion paths and reconciles six shared files: build.gradle, native Gate Rights tests, mod registration, SocietyPortal, asset manifest, and asset verifier. Both original asset families and Phase 4 isolated test profiles remain present.

Completion requires the combined build, native GameTests, rendered client/city suite, actual optional TaCZ candidate (independently verified binary), native workforce and city service integration, release and activation according to RELEASING.md. No passing gameplay result is implied by this merge. The source parents are frozen for this candidate; review later source changes before promotion.
