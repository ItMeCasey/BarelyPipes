"""Draws every pipe texture: a gunmetal body, the pipe type as the colored trim, the tier as the color of the windows and glyph.

  python scripts/make_textures.py            (from the repo root, with BarelyCore checked out beside it for its glyphs)

In common/.../textures/block, for every pipe type (and tier, where it has them):

  arm_v, arm_h                  an arm's sides, with three windows (pipes with tiers); see PipeTextures for V and H
  arm_v_up/_down, arm_h_left/_right   the same while something flows that way: a faint band of light in each window (animated)
  arm_v_on, arm_h_on            a working pipe without a direction: soft sparkles (storage and ME, animated) or brighter trim (redstone)
  arm_end, core_v, core_h, core_end, plug_v, plug_h   the plain parts
  plug                          the type's glyph in a trim frame: a connector without a direction, and the item icon
  plug_up/_down/_left/_right    the glyph with a chevron on both sides that points that way
  plug_both_v, plug_both_h      chevrons both ways

and pipe_node.png, the junction box and machine plates. Every picture is the same on every run.
"""
import json
import math
import random
import re
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
BLOCK = ROOT / "common/src/main/resources/assets/barelypipes/textures/block"
CORE = ROOT.parent / "BarelyCore"
CELL, COLUMNS = 32, 8  # Core's glyph atlas
WIDTH, LENGTH = 16, 64  # an arm's side: 2 by 6.5 world pixels
FACE = 48  # a connector's side

BODY = (0x2E, 0x31, 0x36)
DARK = (0x1C, 0x1E, 0x22)
NODE_EDGE = (0x44, 0x48, 0x4F)
GRAIN = 1.8  # how far the metal's noise strays, out of 255
TIERS = {1: (0xC6, 0xC6, 0xC6), 2: (0xD6, 0xAE, 0x3C), 3: (0x62, 0xB2, 0xCE)}
WHITE = (0xE4, 0xE4, 0xE4)
FRAMES, FRAME_TIME = 20, 2  # the band of light: one pass in two seconds
SPARKLE_FRAMES, SPARKLE_TIME = 24, 4


class Type:
    def __init__(self, trim, glyph, tiered=False, working=None, trim_width=2, sparkles=0):
        self.trim, self.glyph, self.tiered, self.working = trim, glyph, tiered, working
        self.trim_width, self.sparkles = trim_width, sparkles


TYPES = {
    "item": Type((0x9A, 0xA2, 0xAA), "items", tiered=True, working="flow"),
    "fluid": Type((0x34, 0x55, 0x8C), "fluid", tiered=True, working="flow"),
    "energy": Type((0xB5, 0x71, 0x3A), "energy", tiered=True, working="flow"),
    "gas": Type((0xA8, 0x92, 0x4A), "gas", tiered=True, working="flow"),
    "redstone": Type((0x9C, 0x45, 0x40), "redstone", working="glow"),
    "me": Type((0x7E, 0x63, 0xA8), "me", working="sparkle", sparkles=5),
    "dense_me": Type((0x5C, 0x45, 0x90), "dense_me", working="sparkle", trim_width=4, sparkles=8),
    "storage": Type((0x4A, 0x85, 0x60), "storage", working="sparkle", sparkles=5),
}


def mix(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def glyph(name):
    """A Core glyph's alpha mask, 32 by 32."""
    table = (CORE / "docs/GLYPHS.md").read_text(encoding="utf-8")
    cell = int(re.search(r"`Glyph\." + name.upper() + r"` \| (\d+)", table).group(1))
    atlas = Image.open(CORE / "common/src/main/resources/assets/barelycore/textures/gui/glyphs.png").convert("RGBA")
    x, y = cell % COLUMNS * CELL, cell // COLUMNS * CELL
    return atlas.crop((x, y, x + CELL, y + CELL)).getchannel("A")


def save(name, image, animation=None):
    image.save(BLOCK / f"{name}.png", optimize=True)
    meta = BLOCK / f"{name}.png.mcmeta"
    if animation:
        meta.write_text(json.dumps({"animation": animation}, indent=2) + "\n", encoding="utf-8", newline="\n")


def grain(image, seed="body"):
    """Very faint brushed-metal noise: every pixel a little off, with a few larger soft patches. The same on every frame."""
    dice = random.Random(f"{seed}{image.size}")
    width, height = image.size
    patches = Image.new("L", (max(2, width // 6), max(2, height // 6)))
    patches.putdata([dice.randrange(256) for _ in range(patches.width * patches.height)])
    patches = patches.resize(image.size, Image.BICUBIC)
    pixels = image.load()
    for y in range(height):
        for x in range(width):
            shade = dice.choice((-GRAIN, 0, 0, 0, GRAIN)) + (patches.getpixel((x, y)) - 128) / 128 * GRAIN
            pixels[x, y] = tuple(max(0, min(255, round(c + shade))) for c in pixels[x, y])
    return image


def strip(frames, time):
    """Stacks frames top to bottom, as the game reads an animated texture."""
    width, height = frames[0].size
    sheet = Image.new("RGB", (width, height * len(frames)))
    for i, frame in enumerate(frames):
        sheet.paste(frame, (0, i * height))
    return sheet, {"frametime": time, "width": width, "height": height}


def arm(kind, ink, trim=None):
    """An arm's side, its length running down."""
    image = Image.new("RGB", (WIDTH, LENGTH), BODY)
    draw = ImageDraw.Draw(image)
    edge = trim or kind.trim
    draw.rectangle((0, 0, kind.trim_width - 1, LENGTH), fill=edge)
    draw.rectangle((WIDTH - kind.trim_width, 0, WIDTH, LENGTH), fill=edge)
    grain(image)
    if ink:
        for x0, y0, x1, y1 in windows():
            draw.rectangle((x0, y0, x1, y1), fill=mix(ink, BODY, 0.45))
    return image


def windows():
    """The three windows, evenly spaced so a run of pipe repeats without a seam."""
    for n in range(3):
        middle = LENGTH * (2 * n + 1) / 6
        yield 6, round(middle - 5), 9, round(middle + 4)


def flowing(kind, ink):
    """The frames of a band of light that moves down through each window."""
    base = mix(ink, BODY, 0.45)
    frames = []
    for f in range(FRAMES):
        image = arm(kind, ink)
        draw = ImageDraw.Draw(image)
        band = f / FRAMES * 22 - 6
        for x0, y0, x1, y1 in windows():
            for y in range(y0, y1 + 1):
                light = max(0.0, 1 - abs(y - y0 - band) / 4.5) * 0.55
                draw.line((x0, y, x1, y), fill=mix(base, mix(ink, (255, 255, 255), 0.2), light))
        frames.append(image)
    return frames


def sparkling(kind, seed):
    """Single pixels that fade in and out where they are, each to its own brightness."""
    dice = random.Random(seed)
    spots = [(dice.randrange(kind.trim_width + 1, WIDTH - kind.trim_width - 2), round((n + dice.random()) * (LENGTH - 2) / kind.sparkles),
              dice.random(), dice.choice((0.15, 0.22, 0.3, 0.42, 0.55))) for n in range(kind.sparkles)]
    color = mix(kind.trim, (255, 255, 255), 0.25)
    frames = []
    for f in range(SPARKLE_FRAMES):
        image = arm(kind, None)
        for x, y, phase, peak in spots:
            light = max(0.0, math.sin(2 * math.pi * (f / SPARKLE_FRAMES + phase))) ** 2 * peak
            ImageDraw.Draw(image).rectangle((x, y, x + 1, y + 1), fill=mix(BODY, color, light))
        frames.append(image)
    return frames


def across(image):
    """The H version of a V picture: the texture's top becomes its left."""
    return image.transpose(Image.ROTATE_90).transpose(Image.FLIP_TOP_BOTTOM)


def box(kind, size, frame):
    """A core or end face: the body with trim on the two long sides, or all round."""
    image = Image.new("RGB", (size, size), BODY)
    draw = ImageDraw.Draw(image)
    width = max(1, round(kind.trim_width * size / 24))
    draw.rectangle((0, 0, width - 1, size), fill=kind.trim)
    draw.rectangle((size - width, 0, size, size), fill=kind.trim)
    if frame:
        draw.rectangle((0, 0, size, width - 1), fill=kind.trim)
        draw.rectangle((0, size - width, size, size), fill=kind.trim)
    return grain(image)


def connector(kind, ink, chevrons):
    """A connector's side: the glyph, upright, and the chevrons beside it (or above and below it)."""
    image = Image.new("RGB", (FACE, FACE), BODY)
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 0, FACE - 1, FACE - 1), outline=kind.trim, width=4 if kind.trim_width < 4 else 6)
    grain(image)
    size = 24 if chevrons else 32
    at = (FACE - size) // 2
    mask = Image.new("L", (FACE, FACE), 0)
    mask.paste(glyph(kind.glyph).resize((size, size), Image.LANCZOS), (at, at))
    for (cx, cy), way in chevrons:
        dx, dy = {"up": (0, -1), "down": (0, 1), "left": (-1, 0), "right": (1, 0)}[way]
        tip = (cx + 2 * dx, cy + 2 * dy)
        back = (cx - 2 * dx, cy - 2 * dy)
        points = [(back[0] + 5 * dy, back[1] + 5 * dx), tip, (back[0] - 5 * dy, back[1] - 5 * dx)]
        ImageDraw.Draw(mask).line(points, fill=255, width=2)
    image.paste(DARK, (0, 0, FACE, FACE), mask.filter(ImageFilter.MaxFilter(3)))
    image.paste(mix(ink, BODY, 0.08), (0, 0, FACE, FACE), mask)
    return image


BEFORE_V, AFTER_V, BEFORE_H, AFTER_H = (24, 8), (24, 39), (8, 24), (39, 24)
CHEVRONS = {
    "plug": [],
    "plug_up": [(BEFORE_V, "up"), (AFTER_V, "up")],
    "plug_down": [(BEFORE_V, "down"), (AFTER_V, "down")],
    "plug_left": [(BEFORE_H, "left"), (AFTER_H, "left")],
    "plug_right": [(BEFORE_H, "right"), (AFTER_H, "right")],
    "plug_both_v": [(BEFORE_V, "up"), (AFTER_V, "down")],
    "plug_both_h": [(BEFORE_H, "left"), (AFTER_H, "right")],
}


def draw_type(name, kind):
    for tier in (1, 2, 3) if kind.tiered else (0,):
        suffix = f"_t{tier}" if tier else ""
        ink = TIERS.get(tier)

        def put(part, image, animation=None):
            save(f"pipe_{name}_{part}{suffix}", image, animation)

        plain = arm(kind, ink)
        put("arm_v", plain)
        put("arm_h", across(plain))
        if kind.working == "flow":
            down = flowing(kind, ink)
            put("arm_v_down", *strip(down, FRAME_TIME))
            put("arm_v_up", *strip(down[::-1], FRAME_TIME))
            right = [across(frame) for frame in down]
            put("arm_h_right", *strip(right, FRAME_TIME))
            put("arm_h_left", *strip(right[::-1], FRAME_TIME))
        elif kind.working == "sparkle":
            put("arm_v_on", *strip(sparkling(kind, name + "v"), SPARKLE_TIME))
            put("arm_h_on", *strip([across(frame) for frame in sparkling(kind, name + "h")], SPARKLE_TIME))
        else:
            lit = arm(kind, None, trim=mix(kind.trim, (0xF0, 0x50, 0x46), 0.45))
            put("arm_v_on", lit)
            put("arm_h_on", across(lit))
        put("arm_end", box(kind, 16, True))
        put("core_v", box(kind, 32, False))
        put("core_h", across(box(kind, 32, False)))
        put("core_end", box(kind, 32, True))
        put("plug_v", box(kind, 32, False))
        put("plug_h", across(box(kind, 32, False)))
        for part, chevrons in CHEVRONS.items():
            put(part, connector(kind, ink or WHITE, chevrons))


def main():
    for old in [*BLOCK.glob("pipe_*.png"), *BLOCK.glob("pipe_*.png.mcmeta")]:
        old.unlink()
    for name, kind in TYPES.items():
        draw_type(name, kind)
    node = Image.new("RGB", (32, 32), BODY)
    ImageDraw.Draw(node).rectangle((0, 0, 31, 31), outline=NODE_EDGE, width=2)
    save("pipe_node", grain(node))
    print(f"wrote {len(list(BLOCK.glob('pipe_*.png')))} textures")


if __name__ == "__main__":
    main()
