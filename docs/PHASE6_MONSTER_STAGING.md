# Monster source staging pilot

The user-provided Ultimate Monsters ZIP was checked byte-for-byte against the previously recorded archive and license SHA-256 hashes. Local staging of all 23 mapped candidates passed; 20 distinct embedded glTF sources were found. Every staged candidate has the named idle, locomotion, attack, hit and death clips, a triangle mesh with skinning attributes and embedded PNG data. The stage tool records geometry totals, joints, animation lengths and exact source/texture hashes, copies the license and extracts embedded PNGs without fetching remote buffers.

Run with Python 3.11+:
```bash
python tools/stage_phase6_monsters.py "/path/to/Ultimate Monsters-20261201T170555Z-1-001.zip" /path/to/new/staging-directory --all
```

Omit --all for the slime, orc and young dragon. Use an external staging directory; these glTF files are not automatically loaded by Minecraft. Raw archives and staged outputs are not committed or packaged. The local source checkpoint is in asset-library/phase6-monster-source-checkpoint.json.

Next renderer work: normalize source transforms, implement or adopt a compatible skinned-mesh renderer and animation playback, verify animation-driven state transitions with server-owned attack timing, establish hitboxes and damage via native combat, then validate gate spawn integration with the main lane. Clip length is not an inferred attack-hit timestamp. No entity registrations, runtime conversion, Minecraft rendering or gameplay tests are claimed here.
