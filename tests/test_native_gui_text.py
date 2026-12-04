"""Synthetic pixel fixtures test the verifier; they are NOT native GUI evidence."""
from pathlib import Path
import struct
import sys
import unittest
import zlib

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from verify_native_gui_text import verify_control_pixels, verify_appearance_pixels, verify_diagnostic_pixels


GLYPHS = (
    ("10001", "10001", "10001", "11111", "10001", "10001", "10001"),
    ("11111", "10000", "10000", "11110", "10000", "10000", "11111"),
    ("10000", "10000", "10000", "10000", "10000", "10000", "11111"),
    ("01110", "10001", "10001", "10001", "10001", "10001", "01110"),
)


def _chunk(kind, payload):
    return struct.pack(">I", len(payload)) + kind + payload + struct.pack(">I", zlib.crc32(kind + payload))


def _png(canvas, scale=1, channels=4, mode=0):
    height, width = len(canvas) * scale, len(canvas[0]) * scale
    previous, encoded = bytes(width * channels), []
    for logical in canvas:
        row = bytes(c for pixel in logical for _ in range(scale) for c in pixel[:channels])
        for _ in range(scale):
            out = bytearray(row)
            for i in range(len(row)) if mode else ():
                left = row[i - channels] if i >= channels else 0
                up = previous[i]
                corner = previous[i - channels] if i >= channels else 0
                if mode == 4:
                    estimate = left + up - corner
                    predictor = min((left, up, corner), key=lambda v: abs(estimate - v))
                else:
                    predictor = left if mode == 1 else up if mode == 2 else (left + up) // 2
                out[i] = (row[i] - predictor) & 255
            encoded.append(bytes([mode]) + out)
            previous = row
    header = struct.pack(">IIBBBBB", width, height, 8, 6 if channels == 4 else 2, 0, 0, 0)
    return b"\x89PNG\r\n\x1a\n" + _chunk(b"IHDR", header) + _chunk(b"IDAT", zlib.compress(b"".join(encoded))) + _chunk(b"IEND", b"")


def _draw(canvas, x, y, color, *, alpha=255):
    for shadow in (True, False):
        dx, dy = (1, 1) if shadow else (0, 0)
        rgb = tuple(c // 4 for c in color) if shadow else color
        for n, glyph in enumerate(GLYPHS):
            for gy, line in enumerate(glyph):
                for gx, bit in enumerate(line):
                    if bit == "1":
                        canvas[y + gy + dy][x + n * 6 + gx + dx] = (*rgb, alpha)


def _blur(canvas, x, y, width=26, height=9):
    # Only synthetic fixture pixels are blurred; never alter a native capture.
    old = [row[:] for row in canvas]
    for py in range(y, y + height):
        for px in range(x, x + width):
            samples = [old[sy][sx] for sy in range(max(0, py - 2), min(len(old), py + 3))
                       for sx in range(max(0, px - 2), min(len(old[0]), px + 3))]
            canvas[py][px] = tuple(sum(p[c] for p in samples) // len(samples) for c in range(4))


def control_fixture(scale=1, visible_rows=2, *, omit=(), blurred=(), alpha=255, channels=4, mode=0):
    """Return an explicitly synthetic PNG and a native-shaped measurement row."""
    width, height = 960 // scale, 540 // scale
    canvas = [[(45, 55, 65, 255)] * width for _ in range(height)]
    body = min(780, width - 20)
    left = (width - body) // 2
    bands = {"title": (width // 2 - 12, 7, (255, 255, 255)),
             "status": (left, height - 52, (213, 220, 228))}
    for n in range(visible_rows):
        y = (66 if height >= 230 else 50) + n * 44
        bands[f"row_{n}_label"] = (left + 31, y + 2, (255, 255, 255))
        bands[f"row_{n}_key"] = (left + 31, y + 14, (158, 219, 172))
    for name, (x, y, color) in bands.items():
        if name not in omit:
            _draw(canvas, x, y, color, alpha=alpha)
        if name in blurred:
            _blur(canvas, x, y)
    # These clear native-widget/world strokes must never rescue custom text.
    _draw(canvas, left + 10, 46, (255, 255, 255))
    _draw(canvas, left + 10, height - 18, (255, 255, 255))
    _draw(canvas, width // 2, height // 2, (255, 255, 255))
    row = {"gui_width": width, "gui_height": height, "gui_scale": scale, "visible_rows": visible_rows}
    return _png(canvas, scale, channels, mode), row


def appearance_fixture(scale=2, *, omit=(), blurred=()):
    width, height = 960 // scale, 540 // scale
    canvas = [[(45, 55, 65, 255)] * width for _ in range(height)]
    center, middle = width // 2, height // 2
    bands = {"title": (max(3, middle - 90), (255, 255, 255)),
             "active skin": (max(14, middle - 77), (157, 207, 228)),
             "chest depth": (middle - 4, (255, 255, 255)),
             "status": (middle + 66, (255, 255, 255))}
    for name, (y, color) in bands.items():
        if name not in omit:
            _draw(canvas, center - 12, y, color)
        if name in blurred:
            _blur(canvas, center - 12, y)
    _draw(canvas, center - 90, middle - 4, (255, 255, 255))
    _draw(canvas, center + 84, middle - 4, (255, 255, 255))
    return _png(canvas, scale), {"gui_width": width, "gui_height": height, "gui_scale": scale}


def diagnostic_fixture(scale=2, *, omit=(), blurred=(), body_shift=0, fragmented_prefix=False, thin_physical=False):
    """Synthetic diagnostic geometry exercises rejection; it is not a native screenshot."""
    width, height = 960 // scale, 540 // scale
    canvas = [[(32, 40, 50, 255)] * width for _ in range(height)]
    panel_width = min(860, width - 16)
    left = (width - panel_width) // 2
    bands = {"title": (left + 8, 28, (231, 241, 250)), "status": (left + 8, 90, (176, 192, 208)),
             "body_0": (left + 10, 108, (232, 199, 128)), "body_1": (left + 10, 119, (176, 192, 208)),
             "body_3": (left + 10, 141, (168, 217, 178))}
    for name, (x, y, color) in bands.items():
        if name.startswith("body_"):
            x += body_shift
            if fragmented_prefix:
                # A synthetic curved prefix has separated opaque fragments;
                # the next complete letter starts twelve logical pixels later.
                for dy in (0, 2, 4): canvas[y + dy][x + 1] = (*color, 255)
                x += 12
        if name not in omit: _draw(canvas, x, y, color)
        if name in blurred: _blur(canvas, x, y)
    _draw(canvas, left + 8, 65, (231, 241, 250))
    _draw(canvas, left + 8, height - 28, (231, 241, 250))
    row = dict(gui_width=width, gui_height=height, gui_scale=scale,
               body_bounds=[left + 10, 108, panel_width - 20, height - 148],
               visible_text_lines=4, text_pitch=11, line_colors=[0xFFE8C780, 0xFFB0C0D0, 0, 0xFFA8D9B2])
    if thin_physical:
        if scale != 2: raise ValueError("Thin physical fixture requires scale 2")
        # One physical-pixel stroke must not disappear through logical-pixel
        # averaging. These synthetic glyphs exercise the sampling algorithm;
        # they are not native screenshot evidence.
        physical = [[c for pixel in line for c in (pixel, (32, 40, 50, 255))]
                    for line in canvas for _ in range(2)]
        return _png(physical), row
    return _png(canvas, scale), row


class NativeGuiTextTests(unittest.TestCase):
    def test_diagnostic_reader_checks_actual_title_status_and_nonblank_lines(self):
        for scale in (1, 2):
            with self.subTest(scale=scale):
                metrics = verify_diagnostic_pixels(*diagnostic_fixture(scale))
                self.assertEqual(5, len(metrics))

    def test_diagnostic_widgets_cannot_rescue_erased_or_blurred_body(self):
        for band in ("title", "status", "body_0", "body_1", "body_3"):
            for variant in ("omit", "blurred"):
                with self.subTest(band=band, variant=variant), self.assertRaises(ValueError):
                    verify_diagnostic_pixels(*diagnostic_fixture(**{variant: {band}}))

    def test_diagnostic_receipt_cannot_hide_body_or_move_its_measurement(self):
        data, original = diagnostic_fixture()
        for key, value in (("line_colors", [0, 0, 0, 0]), ("text_pitch", 200), ("visible_text_lines", 1),
                           ("body_bounds", [18, 65, 444, 122]), ("line_colors", [0xFF202832] * 4)):
            row = dict(original); row[key] = value
            with self.subTest(key=key), self.assertRaises(ValueError): verify_diagnostic_pixels(data, row)

    def test_civic_font_uses_original_physical_strokes_and_fragmented_prefix(self):
        for scale, options in ((1, {"fragmented_prefix": True}), (2, {"thin_physical": True})):
            with self.subTest(scale=scale, options=options):
                metrics = verify_diagnostic_pixels(*diagnostic_fixture(scale, **options))
                self.assertEqual(5, len(metrics))
                self.assertGreaterEqual(metrics["body_0"]["anchor_stroke_pixels"], 3 * scale)
                self.assertEqual(scale, metrics["body_0"]["measurement_scale"])

    def test_civic_body_cannot_move_away_from_its_real_line_origin(self):
        for scale in (1, 2):
            with self.subTest(scale=scale), self.assertRaisesRegex(ValueError, "original line origin"):
                verify_diagnostic_pixels(*diagnostic_fixture(scale, body_shift=20))

    def test_civic_fragmented_prefix_cannot_replace_the_missing_body_text(self):
        with self.assertRaisesRegex(ValueError, "lacks readable foreground glyphs"):
            verify_diagnostic_pixels(*diagnostic_fixture(1, fragmented_prefix=True, omit={"body_0"}))

    def test_clear_rgb_and_rgba_text_at_both_native_scales(self):
        for scale in (1, 2):
            for channels in (3, 4):
                with self.subTest(scale=scale, channels=channels):
                    data, row = control_fixture(scale, 2, channels=channels)
                    measured = verify_control_pixels(data, row)
                    self.assertEqual(len(measured), 6)
                    self.assertGreaterEqual(measured["row_1_key"]["sharp_glyphs"], 2)

    def test_real_png_row_filters_decode_before_measuring_text(self):
        for mode in (1, 2, 3, 4):
            with self.subTest(mode=mode):
                verify_control_pixels(*control_fixture(2, mode=mode))

    def test_reject_blurred_title_even_with_clear_buttons_and_world(self):
        for scale in (1, 2):
            with self.subTest(scale=scale):
                with self.assertRaisesRegex(ValueError, "controls title text is blurred"):
                    verify_control_pixels(*control_fixture(scale, blurred={"title"}))

    def test_each_visible_label_and_key_must_remain_clear(self):
        for band in ("row_0_label", "row_0_key", "row_1_label", "row_1_key"):
            with self.subTest(band=band):
                with self.assertRaisesRegex(ValueError, "controls row .* text is blurred"):
                    verify_control_pixels(*control_fixture(2, blurred={band}))

    def test_status_must_remain_clear(self):
        with self.assertRaisesRegex(ValueError, "controls status text is blurred"):
            verify_control_pixels(*control_fixture(2, blurred={"status"}))

    def test_claimed_later_visible_row_cannot_be_empty(self):
        with self.assertRaisesRegex(ValueError, "controls row 2 label"):
            verify_control_pixels(*control_fixture(2, omit={"row_1_label", "row_1_key"}))

    def test_transparent_foreground_is_not_readable(self):
        with self.assertRaisesRegex(ValueError, "controls title text is blurred"):
            verify_control_pixels(*control_fixture(2, alpha=0))

    def test_receipt_cannot_fake_gui_scale_dimensions_or_visible_rows(self):
        data, row = control_fixture(2)
        for key, value in (("gui_scale", 1), ("gui_width", 960), ("gui_height", 540),
                           ("visible_rows", 0), ("visible_rows", 3)):
            with self.subTest(key=key, value=value):
                with self.assertRaises(ValueError):
                    verify_control_pixels(data, {**row, key: value})

    def test_clear_appearance_custom_text(self):
        for scale in (1, 2):
            with self.subTest(scale=scale):
                self.assertEqual(len(verify_appearance_pixels(*appearance_fixture(scale))), 4)

    def test_appearance_title_and_active_skin_cannot_hide_behind_crisp_widgets(self):
        for band in ("title", "active skin", "status"):
            with self.subTest(band=band):
                with self.assertRaisesRegex(ValueError, "appearance " + band + " text is blurred"):
                    verify_appearance_pixels(*appearance_fixture(blurred={band}))

    def test_appearance_depth_check_excludes_adjacent_minus_plus_buttons(self):
        with self.assertRaisesRegex(ValueError, "appearance chest depth"):
            verify_appearance_pixels(*appearance_fixture(omit={"chest depth"}))

    def test_reject_corrupt_truncated_trailing_or_oversized_png(self):
        data, row = control_fixture(2)
        corrupted = bytearray(data)
        corrupted[-20] ^= 1
        huge = b"\x89PNG\r\n\x1a\n" + _chunk(b"IHDR", struct.pack(">IIBBBBB", 100000, 100000, 8, 6, 0, 0, 0))
        for bad in (bytes(corrupted), data[:-5], data + b"extra", huge):
            with self.subTest(length=len(bad)):
                with self.assertRaises(ValueError):
                    verify_control_pixels(bad, row)


if __name__ == "__main__":
    unittest.main()
