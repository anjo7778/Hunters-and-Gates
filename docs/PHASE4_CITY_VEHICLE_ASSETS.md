# Original city vehicle assets

The development addon supplies six original cuboid vehicle bodies for the pinned
Automobility engine. They use the native frame registry, native wheels/engine,
native collision and passenger machinery, and the native model reload path.
They are not aliases of Automobility's `c_arr` frame.

| Frame ID | Purpose | Body width | Declared body length | Passenger seats, excluding driver |
|---|---|---:|---:|---:|
| `huntersgates:city_bus` | City shuttle and raid transport | 2.375 blocks | 90 pixels / 5.625 blocks | 10 |
| `huntersgates:ambulance` | Medical and emergency dispatch | 2.25 blocks | 67 pixels / 4.1875 blocks | 3 |
| `huntersgates:delivery_van` | Local parcel service | 2.25 blocks | 67 pixels / 4.1875 blocks | 1 |
| `huntersgates:freight_truck` | Road freight | 2.25 blocks | 72 pixels / 4.5 blocks | 1 |
| `huntersgates:city_taxi` | Public hired transport | 2 blocks | 62 pixels / 3.875 blocks | 3 |
| `huntersgates:city_car` | Private car | 2 blocks | 62 pixels / 3.875 blocks | 3 |

## Source and provenance

`CityVehicleModels.java` contains the original body geometry, interior seats,
window surfaces, doors, ambulance stretcher/cabinet, service markings, roof units
and taxi identifier. `tools/generate_city_vehicle_assets.py` reproducibly writes
the original palette texture, six native frame definitions and six model reload
definitions. The texture is a technical color/alpha atlas; no downloaded image
or third-party vehicle body is embedded.

These files follow the repository's existing license. They are not separately
declared CC0 or relicensed. Existing native Automobility wheels and engine are
referenced as dependency resources; their models are not copied into these
addon assets. The inspected upstream Automobility source carries its own MIT
license, which remains separate from this repository's license.

## Native contracts used

* Frame definitions live under
  `data/huntersgates/automobility/automobile_frame/`. The intermediate
  `automobility` path is required by the inspected native registry loader.
* Reload definitions live under
  `assets/huntersgates/automobile_models/frame/`, selecting native basic models
  and the registered model layers. This survives native resource reload, which
  clears and rebuilds the model map.
* NeoForge's client model-layer registration supplies the body meshes. Driver
  and passenger vectors in the frame JSON use the native pixel convention.
* The native renderer's body coordinates and seat coordinates have different
  front/Y conventions; the geometry and frame vectors account for those actual
  conventions. Passenger riding remains `AutomobileEntity`'s implementation.

Compilation and native registry/collision testing are separate from visual
acceptance. Long-frame corner trials, actual bus passengers, rendered texture
orientation/interiors and the ordinary fresh-world journey must be checked in
the complete pack. The existence of the model files does not establish those
acceptance gates.

## Rendered acquisition and journey gate

`RenderedModernRoadJourneys` extends the ordinary fresh-world client harness.
It searches the actual frozen road graph for a local bus journey and a taxi
journey between countries, then uses the physical terminal and its real
paginated buttons to select the mode, buy the exact ticket and board. It samples
the actual passenger vehicle identity and position at intervals and places a
separate 240-second watchdog boundary at each 256-metre checkpoint. It never
advances a test clock or creates a substitute ticket, route or vehicle.

The gallery buys all six models through the native dealership menu, collects each
at the generated public parking facility, verifies the actual native frame,
passenger seats, nonempty renderer and texture, captures the vehicle, and stores
it through the same garage interface. The common world reload must preserve the
exact vehicle records, native component/inventory SNBT, owner, keys and entity
UUIDs. A post-reload bus recollection checks the real renderer again.

Only the selected origin/destination and dealership/parking footprints are
explicitly explored. Receipts record the exact request counts, unique chunks,
bounded route candidates inspected and **zero route-corridor preload requests**.
Player relocation is restricted to approaching services or positioning a gallery
observer before/after journeys; passenger travel uses native vehicle motion and
the production destination alighting operation.

The helper passed isolated client compilation. Its rendered execution is still
an acceptance gate, so this document does not claim that screenshots or complete
journey receipts already exist.
