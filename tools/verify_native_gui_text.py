"""Pixel checks for custom native GUI text, not OCR or a screenshot substitute.

Minecraft's default font has small, separated bitmap glyphs and a dark shadow.
Check those foreground strokes in the custom-text bands, outside native widgets.
This catches a later background blur erasing text while leaving buttons crisp.
Only the pinned screens' colors/positions and the measured GUI scale are used;
no receipt assertion that text is readable can satisfy these checks.
"""
from collections import deque
import struct
import zlib


def _require(condition, message):
    if not condition:
        raise ValueError(message)


def _paeth(left, up, upper_left):
    prediction = left + up - upper_left
    distances = (abs(prediction - left), abs(prediction - up), abs(prediction - upper_left))
    return (left, up, upper_left)[distances.index(min(distances))]


def _decode_png(data):
    """Decode only bounded, noninterlaced 8-bit RGB/RGBA framebuffer PNGs."""
    _require(type(data) is bytes and len(data) <= 40 * 1024 * 1024
             and data[:8] == b"\x89PNG\r\n\x1a\n", "Invalid native GUI PNG signature or size")
    offset, dimensions, compressed = 8, None, bytearray()
    ended = idat_seen = idat_ended = False
    while offset < len(data):
        _require(offset + 12 <= len(data), "Truncated native GUI PNG chunk")
        length = struct.unpack_from(">I", data, offset)[0]
        kind = data[offset + 4:offset + 8]
        end = offset + length + 12
        _require(end <= len(data), "Truncated native GUI PNG data")
        payload = data[offset + 8:end - 4]
        crc = struct.unpack_from(">I", data, end - 4)[0]
        _require(zlib.crc32(payload, zlib.crc32(kind)) & 0xffffffff == crc,
                 "Native GUI PNG CRC does not match its pixels")
        if dimensions is None:
            _require(kind == b"IHDR" and length == 13, "Native GUI PNG must begin with IHDR")
            width, height, bits, color, compression, filtering, interlace = struct.unpack(">IIBBBBB", payload)
            _require(640 <= width <= 4096 and 360 <= height <= 2160 and width * height <= 8_847_360,
                     "Native GUI PNG dimensions are outside capture bounds")
            _require(bits == 8 and color in (2, 6) and (compression, filtering, interlace) == (0, 0, 0),
                     "Unsupported native GUI PNG encoding")
            dimensions = width, height, 3 if color == 2 else 4
        elif kind == b"IHDR":
            raise ValueError("Duplicate native GUI PNG IHDR")
        elif kind == b"IDAT":
            _require(not idat_ended, "Nonconsecutive native GUI PNG image chunks")
            idat_seen = True
            compressed.extend(payload)
        elif kind == b"IEND":
            _require(length == 0 and idat_seen and end == len(data), "Invalid native GUI PNG ending")
            ended = True
            break
        else:
            _require(kind[0] & 32 != 0 or kind == b"PLTE", "Unknown critical native GUI PNG chunk")
            if idat_seen:
                idat_ended = True
        offset = end
    _require(ended and dimensions is not None, "Incomplete native GUI PNG")
    width, height, channels = dimensions
    stride = width * channels
    expected = height * (stride + 1)
    try:
        inflater = zlib.decompressobj()
        filtered = inflater.decompress(compressed, expected + 1)
    except zlib.error as error:
        raise ValueError("Invalid compressed native GUI PNG pixels") from error
    _require(len(filtered) == expected and inflater.eof and not inflater.unused_data
             and not inflater.unconsumed_tail, "Native GUI PNG pixels exceed or differ from bounded dimensions")
    previous, rows = bytearray(stride), []
    for y in range(height):
        start = y * (stride + 1)
        mode = filtered[start]
        _require(mode <= 4, "Unknown native GUI PNG row filter")
        row = bytearray(filtered[start + 1:start + 1 + stride])
        if mode:
            for index in range(stride):
                left = row[index - channels] if index >= channels else 0
                up = previous[index]
                upper_left = previous[index - channels] if index >= channels else 0
                predictor = (left if mode == 1 else up if mode == 2 else
                             (left + up) // 2 if mode == 3 else _paeth(left, up, upper_left))
                row[index] = (row[index] + predictor) & 255
        rows.append(row)
        previous = row
    return width, height, channels, rows


class _Frame:
    def __init__(self, data, receipt):
        self.width, self.height, self.channels, self.rows = _decode_png(data)
        _require(type(receipt) is dict and all(type(receipt.get(k)) is int
                 for k in ("gui_width", "gui_height", "gui_scale")), "Missing native GUI dimensions/scale")
        self.scale = receipt["gui_scale"]
        _require(self.scale in (1, 2), "Unsupported native GUI text capture scale")
        self.gui_width = (self.width + self.scale - 1) // self.scale
        self.gui_height = (self.height + self.scale - 1) // self.scale
        _require((receipt["gui_width"], receipt["gui_height"]) == (self.gui_width, self.gui_height),
                 "Native GUI text dimensions disagree with actual PNG pixels")

    def pixel(self, x, y):
        # Average a whole logical font pixel. A single bright physical pixel
        # cannot masquerade as an intact scale-2 glyph stroke.
        totals, samples = [0, 0, 0, 0], 0
        for py in range(y * self.scale, min(self.height, (y + 1) * self.scale)):
            row = self.rows[py]
            for px in range(x * self.scale, min(self.width, (x + 1) * self.scale)):
                index = px * self.channels
                for channel in range(3):
                    totals[channel] += row[index + channel]
                totals[3] += row[index + 3] if self.channels == 4 else 255
                samples += 1
        return tuple(value // samples for value in totals)


def _text_band(frame, name, left, top, right, color, *, minimum=3, anchored=False):
    """Require separate font-sized foreground components with sharp stroke edges.

    The 16-level RGB tolerance allows small capture rounding. A clear stroke
    must change luminance by at least 64/255 within one logical font pixel;
    native dark text shadows comfortably exceed this, a blur halo does not.
    Wide rectangles/world regions and isolated bright noise are not glyphs.
    """
    _require(1 <= left < right < frame.gui_width and 1 <= top and top + 9 < frame.gui_height,
             "Native GUI text band is outside the framebuffer: " + name)
    pixels = [[frame.pixel(x, y) for x in range(left - 1, right + 1)]
              for y in range(top - 1, top + 10)]
    luma = [[(299 * p[0] + 587 * p[1] + 114 * p[2]) // 1000 for p in row] for row in pixels]
    foreground = {(x, y) for y in range(1, 10) for x in range(1, right - left + 1)
                  if pixels[y][x][3] >= 250
                  and max(abs(pixels[y][x][i] - color[i]) for i in range(3)) <= 16}
    glyphs = []
    while foreground:
        seed = foreground.pop()
        pending, component = deque([seed]), [seed]
        while pending:
            x, y = pending.popleft()
            for dx, dy in ((-1, -1), (0, -1), (1, -1), (-1, 0), (1, 0), (-1, 1), (0, 1), (1, 1)):
                neighbor = x + dx, y + dy
                if neighbor in foreground:
                    foreground.remove(neighbor)
                    pending.append(neighbor)
                    component.append(neighbor)
        xs, ys = [p[0] for p in component], [p[1] for p in component]
        width, height = max(xs) - min(xs) + 1, max(ys) - min(ys) + 1
        if not (1 <= width <= 12 and 3 <= height <= 9 and len(component) >= 4):
            continue
        sharp = sum(any(luma[y][x] - luma[y + dy][x + dx] >= 64
                        for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1))) for x, y in component)
        if sharp >= max(2, len(component) // 4):
            glyphs.append((min(xs), max(xs), sharp))
    clear = len(glyphs) >= minimum
    if anchored:
        clear = clear and min((g[0] for g in glyphs), default=1000) <= 9
    _require(clear, f"{name} text is blurred or lacks readable foreground glyphs "
             f"({len(glyphs)} sharp glyphs; need {minimum})")
    return {"sharp_glyphs": len(glyphs), "sharp_foreground_pixels": sum(g[2] for g in glyphs)}


def _civic_text_band(frame, name, left, top, right, color, *, minimum=3, anchored=False):
    """Measure Inter's antialiased strokes at the original framebuffer resolution.

    CivicTypography uses a TrueType font. Averaging a scale-2 framebuffer down
    to bitmap-font pixels removes its thin strokes. Keep the original pixels,
    scale the glyph bounds, and retain the same color and edge requirements.
    At scale 1 a leading curved glyph can have several disconnected opaque
    fragments, so anchor its actual sharp strokes separately from the complete
    glyph components. A distant label, opaque rectangle or bright noise alone
    cannot satisfy both checks. The bitmap-screen verifier is unchanged.
    """
    _require(1 <= left < right < frame.gui_width and 1 <= top and top + 9 < frame.gui_height,
             "Native civic text band is outside the framebuffer: " + name)
    scale = frame.scale
    x0, y0, width, height = left * scale, top * scale, (right - left) * scale, 9 * scale

    def pixel(x, y):
        row = frame.rows[y0 + y]
        index = (x0 + x) * frame.channels
        rgb = tuple(row[index:index + 3])
        return (*rgb, row[index + 3] if frame.channels == 4 else 255)

    pixels = [[pixel(x, y) for x in range(-1, width + 1)] for y in range(-1, height + 1)]
    luma = [[(299 * p[0] + 587 * p[1] + 114 * p[2]) // 1000 for p in row] for row in pixels]
    foreground = {(x, y) for y in range(1, height + 1) for x in range(1, width + 1)
                  if pixels[y][x][3] >= 250
                  and max(abs(pixels[y][x][i] - color[i]) for i in range(3)) <= 16}
    sharp = {(x, y) for x, y in foreground
             if any(luma[y][x] - luma[y + dy][x + dx] >= 64
                    for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)))}
    anchor = {(x, y) for x, y in sharp if x <= 9 * scale}
    glyphs = []
    while foreground:
        seed = foreground.pop()
        pending, component = deque([seed]), {seed}
        while pending:
            x, y = pending.popleft()
            for dx, dy in ((-1, -1), (0, -1), (1, -1), (-1, 0), (1, 0), (-1, 1), (0, 1), (1, 1)):
                neighbor = x + dx, y + dy
                if neighbor in foreground:
                    foreground.remove(neighbor)
                    pending.append(neighbor)
                    component.add(neighbor)
        xs, ys = [p[0] for p in component], [p[1] for p in component]
        glyph_width, glyph_height = max(xs) - min(xs) + 1, max(ys) - min(ys) + 1
        edges = len(component & sharp)
        if (1 <= glyph_width <= 12 * scale and 3 * scale <= glyph_height <= 9 * scale
                and len(component) >= 4 * scale and edges >= max(2 * scale, len(component) // 4)):
            glyphs.append(edges)
    _require(len(glyphs) >= minimum,
             f"{name} text is blurred or lacks readable foreground glyphs ({len(glyphs)} sharp glyphs; need {minimum})")
    if anchored:
        _require(len(anchor) >= 3 * scale and len({y for _, y in anchor}) >= 2 * scale,
                 name + " lacks sharp foreground strokes at its original line origin")
    return {"sharp_glyphs": len(glyphs), "sharp_foreground_pixels": sum(glyphs),
            "anchor_stroke_pixels": len(anchor), "measurement_scale": scale}


def verify_diagnostic_pixels(data, row):
    """Require title, status and every observed nonblank line in the original GUI PNG."""
    frame = _Frame(data, row)
    width = min(860, max(0, frame.gui_width - 16))
    height = frame.gui_height - 16
    left, top = (frame.gui_width - width) // 2, 8
    body = [left + 10, top + 100, width - 20, height - 132]
    _require(row.get("body_bounds") == body and width >= 220 and height >= 184,
             "Native diagnostic body geometry differs from the production reader")
    count, pitch, colors = row.get("visible_text_lines"), row.get("text_pitch"), row.get("line_colors")
    _require(type(pitch) is int and 11 <= pitch <= 24 and type(count) is int
             and 2 <= count <= body[3] // pitch and type(colors) is list and len(colors) == count,
             "Missing bounded native diagnostic text lines")
    palette = {0xB0C0D0, 0xED9C9C, 0xE8C780, 0xA9C6DE, 0xA7ACB4, 0xA8D9B2}
    _require(all(type(color) is int and (color == 0 or color & 0xFFFFFF in palette) for color in colors)
             and sum(color != 0 for color in colors) >= max(2, count // 3),
             "Diagnostic text must retain its production foreground palette and nonblank body")
    metrics = {
        "title": _civic_text_band(frame, "Native diagnostics title", left + 8, top + 20, left + width - 8, (231, 241, 250), minimum=3),
        "status": _civic_text_band(frame, "Native diagnostics status", left + 8, top + 82, left + width - 8, (176, 192, 208), minimum=3),
    }
    for index, color in enumerate(colors):
        if color == 0:
            continue
        rgb = tuple((color >> shift) & 255 for shift in (16, 8, 0))
        metrics[f"body_{index}"] = _civic_text_band(frame, f"Native diagnostics body line {index + 1}",
                body[0], body[1] + index * pitch, body[0] + body[2], rgb, minimum=1, anchored=True)
    return metrics


def verify_control_pixels(data, row):
    """Verify controls title, every visible label/key line, and custom status text.

    `data` is the actual PNG bytes; `row` is its existing native screenshot row.
    Raises ValueError for unreadable/missing text or malformed capture data.
    The caller remains responsible for the screenshot hash and page inventory.
    """
    frame = _Frame(data, row)
    width, height = frame.gui_width, frame.gui_height
    body_width = min(780, max(1, width - 20))
    left = (width - body_width) // 2
    rows_top = (40 if height >= 230 else 24) + 26
    pager = height - 24 - 28 - 23
    capacity = max(1, (pager - 4 - rows_top) // 44)
    visible = row.get("visible_rows")
    _require(type(visible) is int and 1 <= visible <= capacity, "Invalid native controls visible text rows")
    center, half = width // 2, min(120, body_width // 2)
    metrics = {"title": _text_band(frame, "Native controls title", center - half, 7, center + half, (255, 255, 255))}
    for index in range(visible):
        y = rows_top + index * 44
        for key, offset, color, minimum in (("label", 2, (255, 255, 255), 3),
                                            ("key", 14, (158, 219, 172), 2)):
            metrics[f"row_{index}_{key}"] = _text_band(
                frame, f"Native controls row {index + 1} {key}", left + 31, y + offset,
                left + body_width - 1, color, minimum=minimum, anchored=True)
    metrics["status"] = _text_band(frame, "Native controls status", left, height - 52,
                                  left + body_width - 1, (213, 220, 228), anchored=True)
    return metrics


def verify_appearance_pixels(data, row):
    """Verify custom Appearance title, active-skin line, chest depth, and status."""
    frame = _Frame(data, row)
    center, half = frame.gui_width // 2, min(120, frame.gui_width // 2 - 6)
    middle = frame.gui_height // 2
    metrics = {}
    for name, y, color, span in (
        ("title", max(3, middle - 90), (255, 255, 255), half),
        ("active skin", max(14, middle - 77), (157, 207, 228), half),
        # Keep the depth band between the '-' and '+' native buttons.
        ("chest depth", middle - 4, (255, 255, 255), 72),
        ("status", middle + 66, (255, 255, 255), half),
    ):
        metrics[name] = _text_band(frame, "Native appearance " + name, center - span, y, center + span, color)
    return metrics
