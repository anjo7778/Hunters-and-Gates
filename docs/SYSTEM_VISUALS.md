# V9 — System artwork and presentation

One original 160×160 neutral RGBA atlas, arranged in 25 independent 32px cells.
Artwork is generated from editable line/ellipse primitives in
visuals/generate_system_icons.cjs. Source and bundled resources are verified
byte-identical and the visual workflow also exports a portable HTML gallery.

Seven distinct icons cover the seven implemented contributed native skills:
Bone Barrage, Hunter Shortcut, Gaster Blaster, Lightning Mantle,
Hunter Arc Lightning, Hunter Spirit Arsenal and Kinetic Release.
Eight category symbols provide fallbacks for the existing power catalog.
The four enabled families have explicit symbols. All 74 existing family
entries resolve to visual art; this does not enable any of the 70 planned
families or imply that they have implemented abilities. Unknown IDs use a
question mark. Exact contributed native names are used only as a narrow
future adapter boundary, not fuzzy matching against unrelated skills.

Gate symbols distinguish normal, Omega, warning, closed and unknown states.
Warning/status priority is independent of rank, and rank/type/state text
remains visible. Weapon, armor and accessory icons do not assign rarity,
stats or effects. The existing addon appearance editor, gate inspector and
equipment gallery now use these original symbols; controls and layouts
otherwise stay intact. No second skill menu, hotbar or System window.

## Native SLS integration boundary

The exact hash-pinned SLS 1.2.2 JAR inspection (run 46577882990) confirmed
`com.nexs.sls.slr.SLRSkillIcons.texture(String): ResourceLocation`, invoked
by both native SkillListWindow and SkillsWindow through their ordinary
textured-quad renderer. The fallback is supplied by SLR resources, not an
SLS-local icon PNG. A new optional client-only mixin targets that exact
descriptor. Only the seven exact enabled contributed names return an
existing original texture; all others continue through the unmodified
donor method. The bridge checks the SLS version at runtime; missing SLS,
other versions and unavailable textures leave native behavior alone.
No donor artwork is copied, no new skill access, costs or controls are
introduced. See SLR_INTEGRATION.md.

## Verification

The source generator checks byte equality and Java enum cell order.
JVM tests cover seven distinct skills, catalog fallback and gate warning
priority. The test-only native GUI fixture blits all 25 cells and requires
visible white artwork in each cell of a real Minecraft framebuffer. The
test is not a new production skill menu. The first icon framebuffer run at b57d024b51d1bbc804d5cea61888096067cf2d49
passed compilation and GameTests but failed the visible-cell assertion.
Retrieved client captures showed vanilla Screen background blur affecting
custom content drawn before superclass widgets. The custom screens now
own their backdrop explicitly and bypass that second blur. The strict
25-cell test remains unchanged, with a diagnostic frame on failure.
The pinned SLS dependency inspection runs before the disposable client;
no donor code is executed or copied by that inspection. Latest build and
client evidence are still required; the new native SLS adapter is a candidate.

The first exact-JAR inspection reached the verified pinned dependency but its
initial filename filter matched no fallback. The read-only diagnostic now
reports bounded actual asset/class paths and candidates. An absent resolver
is not claimed as successful integration, and it no longer blocks unrelated
render checks. Exact dependency integrity errors remain fatal.

## Standalone skill texture exports

The seven implemented skill cells also have individual original 32×32 RGBA
texture files under `huntersgates:textures/appearance/skills/`. Their source
is the same editable line-art catalog, and the generator checks each image
against its exact atlas cell. `SystemIcons.nativeSkillTexture` returns an
optional resource location only for exact enabled contributed native names
with standalone artwork. All other names leave the donor resolver unchanged.
The native adapter uses this resource/lookup boundary.

The native GUI test fixture also blits the seven standalone images through
whole-texture resource IDs and requires visible pixels in each. This verifies
the actual transformed SLS resolver and exact-name resource lookup.

The blur-corrected run reached the icon screen but failed the generic
world-scene color-diversity threshold. Flat-color icon screens now retain
strict dimension/hash checks and require both bright foreground and dark
background in every icon cell, plus a recorded exact count (25 and 7).
All other captures retain the original 33-color minimum. The test records
seven actual SLS resolver returns, a real donor skill and unchanged unknown
fallback, then renders the returned standalone textures. Full interactive
SLS window/HUD opening and human visual acceptance remain separate tests.

### Packaging boundary

The first native adapter candidate passed Java compilation and GameTests but
its production archive was rejected because the release allowlist did not yet
recognize the new client-only Mixin config. The packager now accepts only the
exact reviewed filename, structure and optional client Mixin class together
with its sole matching NeoForge declaration. Additional mixins, plugins,
server hooks, duplicate keys, unexpected root files, and incomplete declarations
remain rejected. Legacy published JARs without the adapter remain valid.
