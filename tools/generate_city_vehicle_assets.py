#!/usr/bin/env python3
"""Reproduce the original city fleet data and exact palette UV atlas (no external art)."""
import json
from pathlib import Path
import struct
import zlib

ROOT = Path(__file__).resolve().parents[1] / "addon/src/main/resources"
PALETTE = [
    (234, 240, 240, 255), (27, 36, 48, 255), (36, 87, 146, 255),
    (24, 121, 134, 255), (107, 172, 191, 105), (251, 177, 58, 255),
    (211, 58, 59, 255), (137, 157, 170, 255), (255, 244, 191, 255),
    (49, 76, 91, 255), (243, 189, 43, 255), (62, 141, 108, 255),
    (239, 116, 53, 255), (88, 99, 118, 255), (213, 216, 226, 255),
    (151, 101, 66, 255),
]


def write_json(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2) + "\n", encoding="utf8")


def png_chunk(kind, data):
    return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))


def main():
    texture = ROOT / "assets/huntersgates/textures/entity/automobile/city_palette.png"
    texture.parent.mkdir(parents=True, exist_ok=True)
    rows = b"".join(b"\0" + bytes(PALETTE[y // 128]) * 256 for y in range(2048))
    texture.write_bytes(b"\x89PNG\r\n\x1a\n" + png_chunk(b"IHDR", struct.pack(">IIBBBBB", 256, 2048, 8, 6, 0, 0, 0))
                       + png_chunk(b"IDAT", zlib.compress(rows, 9)) + png_chunk(b"IEND", b""))
    specs = {
        "city_bus": (2.375, 90, 2.95, 0.9, 30, 15, [-9, 10, 38],
                     [[x, 10, 27 - row * 15] for row in range(5) for x in (-9, 9)]),
        "ambulance": (2.25, 67, 2.75, 0.75, 23, 14, [-8, 10, 14],
                      [[8, 10, 14], [8, 10, -12], [8, 10, -27]]),
        "delivery_van": (2.25, 67, 2.5, 0.75, 23, 14, [-8, 10, 14], [[8, 10, 14]]),
        "freight_truck": (2.25, 72, 2.7, 0.9, 25, 14, [-8, 10, 14], [[8, 10, 14]]),
        "city_taxi": (2.0, 62, 2.4, 0.6, 21, 12, [-7, 10, 5],
                      [[7, 10, 5], [-7, 10, -12], [7, 10, -12]]),
        "city_car": (2.0, 62, 2.15, 0.6, 21, 12, [-7, 10, 5],
                     [[7, 10, 5], [-7, 10, -12], [7, 10, -12]]),
    }
    for name, (width, length, height, weight, axle, track, driver, passengers) in specs.items():
        hit_width = width - .25
        offset = length / 32 - hit_width / 2
        frame = {
            "weight": weight, "width": width,
            "hitboxes": [{"origin": [0, height / 2, round(z, 4)], "width": hit_width, "height": height}
                         for z in (-offset, 0, offset)],
            "display": {
                "texture": "huntersgates:textures/entity/automobile/city_palette.png",
                "model": "huntersgates:frame/" + name,
                "length_pixels": length,
                "driver_seat": driver, "passenger_seats": passengers,
                "engine_position": [0, 1, -20],
                "rear_attachment_offset": length / 2 + 1,
                "front_attachment_offset": length / 2 + 1,
                "wheels": [{"forward": forward, "right": side * track, "scale": 1.0,
                            "yaw": 0 if side < 0 else 180,
                            "end": "front" if forward > 0 else "back",
                            "side": "left" if side < 0 else "right"}
                           for forward in (axle, -axle) for side in (-1, 1)],
            },
        }
        write_json(ROOT / f"data/huntersgates/automobility/automobile_frame/{name}.json", frame)
        write_json(ROOT / f"assets/huntersgates/automobile_models/frame/{name}.json", {
            "type": "automobility:basic", "material": "translucent",
            "model_layer": f"huntersgates:automobile/frame/{name}/main",
        })
    print(f"Generated {len(specs)} original native frames, reloadable model definitions and palette atlas.")


if __name__ == "__main__":
    main()
