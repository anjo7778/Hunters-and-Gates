# Reviewed family flat-color meshes

ELEM-008 adds client-only `PowerMeshRenderer.render(ResourceLocation, PoseStack,
MultiBufferSource)` and `renderSolid(ResourceLocation, PoseStack,
MultiBufferSource)` overloads. The first uses the existing glowing lightning
pass; the second uses the existing opaque material colors and face shading.
They submit presentation geometry only and grant no cast, hit, resource,
progression or entity admission. Actual new family rendering remains pending a
family's production renderer callback, screenshots/reload and workload proof.

## Ownership and resource admission

Use only `huntersgates:families/<family>/meshes/<safe-name>.json`. The family must
be a canonical ID present in the registered `PowerCatalog` family definitions.
This does not query a player's awakening/ownership or world availability/natural
awakening settings: saved or manually assigned families still render when new
acquisition is disabled. No new asset registry, catalogue or global JSON entry
is needed for an already registered family.

The exact safe-name grammar is `[a-z0-9][a-z0-9_-]{0,63}`. The family directory
grammar is `[a-z][a-z0-9_]{0,63}`, followed by canonical-registration validation.
Only the final `.json` suffix contains a dot. Nested mesh folders, traversal,
backslashes, doubled extensions, uppercase, non-ASCII names, foreign namespaces,
unknown families and legacy shared mesh paths are rejected by this overload.
Use the existing integer API to reference the existing shared Spirit weapons;
do not duplicate their bytes into a family folder merely to use this seam.

For example, a family-owned client renderer can declare a static resource ID
`huntersgates:families/water/meshes/crest.json` and call
`PowerMeshRenderer.renderSolid(id, pose, buffers)` inside its existing bounded
source/node rendering. This example installs no Water mesh or renderer. Callers
retain their real source geometry, pose stack and `FamilyRenderAudit` obligations.

## Exact schema and limits

```json
{"schema":1,"triangles":[{"points":[[0,0,0],[1,0,0],[0,1,0]],"color":16777215}]}
```

The resource is strict UTF-8 JSON, at most **1,048,576 bytes** including whitespace.
The root has exactly one integer `schema: 1` and one `triangles` array, in either
order. Empty geometry is allowed and draws nothing; otherwise at most **4,096
triangles** are accepted. Each triangle has exactly `points` and `color`, in
either order. Each of its exactly three points contains exactly three numeric
xyz coordinates. Coordinates must be finite and within **[-8, 8] local block
units**, checked before conversion to float. A packed color is a decimal JSON
integer in **[0, 16,777,215]**, without alpha, a sign, fraction, exponent or quoted
number. Duplicate/missing/unknown fields, malformed numbers, extra coordinates,
non-finite values, trailing documents, comments and unsupported schema versions
reject the complete resource; no partial mesh is drawn.

This format has no UVs, textures, authored normals, skeletons, animations or
material/rig remapping. It must not be presented as a textured or animated model
importer. Three vertices are submitted through the existing degenerate-quad
face order `0,1,2,2`; solid colors retain the shared renderer's inferred face shade.

## Existing reload/cache owner

The overloads use the same `PowerMeshRenderer` cache and the same unchanged
`PowerClient` resource-reload listener. Each admitted resource is read at most
once per reload, with a bounded `MAX_RESOURCE_BYTES + 1` read. Valid meshes and
missing/invalid resources are cached; a failed resource draws nothing and logs
once. At most **256 family resources**, including cached failures, are admitted
per reload. Further new IDs draw nothing without I/O/parsing until reload;
already cached meshes and the three shared Spirit variants remain available.
`clear()` removes both family and shared entries and resets that bound. These
methods belong on the ordinary client render/reload thread, as before.

The original integer API retains `floorMod(variant, 3)`, the exact
`huntersgates:meshes/spirit_blade_0/1/2.json` resources, its legacy parser and
missing-resource exception behavior, vertex order, glowing/solid render types
and material/shading calculations. Existing asset bytes and the legacy converter
are unchanged. The stricter parser applies only to family-resource overloads.

## Approved conversion contract

The existing `tools/convert_spirit_mesh.py` already emits this schema for the
reviewed simple untextured OBJ/MTL workflow: explicit faces, flat `Kd` material
colors, triangulation and normalization to a 1.5-block longest axis. It downloads
no art. Reuse is limited to suitable, permission-verified geometry; it is not
approval for arbitrary OBJ features, donor code, textures, rigs or animation.

A family-owned converter must preserve reviewed source/author/license and
attribution evidence in its own asset/research records, emit finite normalized
local coordinates and packed RGB, satisfy the exact bounds above, and write only
its assigned family path. Unknown materials, UV-dependent appearances or needed
rigs require a separate reviewed integration rather than silently claiming their
visuals survived flat-color conversion. Keep raw donor archives/JARs and
unverified art out of Git. Do not modify or regenerate the existing shared Spirit
assets to add a family model.

Pure JVM tests cover byte/triangle limits, strict schema and UTF-8, path ownership,
deep adversarial payloads, non-finite/boundary coordinates and color formats. They
also read all three existing converter outputs without changing them. Compilation
and these parser tests do not establish a new family's rendered appearance,
resource-pack reload behavior or client performance; those remain explicit family
acceptance gates. No new art is imported by this API change.
