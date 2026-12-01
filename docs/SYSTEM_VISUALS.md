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

The pinned SLS 1.2.2 has a fixed skill icon resolver. Registering this artwork
does not automatically change its native skill list. The exact class,
method signature and resource-ID conventions must be inspected against the
hash-pinned dependency before any client-only adapter is installed. Preserve
the original resolver for unknown/non-addon names and use optional,
version-checked integration. Do not copy donor artwork or bypass native
System access. See SLR_INTEGRATION.md.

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
client evidence are still required; actual native SLS artwork remains pending.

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
This is the resource/lookup boundary for a future native adapter, not a claim
that SLS has already called it.

The native GUI test fixture also blits the seven standalone images through
whole-texture resource IDs and requires visible pixels in each. This verifies
the texture and exact-name mapping independently from the future donor hook.
