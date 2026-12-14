"""Generates the Omnipotence resource packs.

  python3 tools/make_pack.py

Writes:
  resourcepack/              - an icon for every power, rainbow Omnipotent Killer, Scepter, Sigil,
                               Shards, Power Mode slots and a custom "divine" tooltip style
  resourcepack-chroma-glint/ - OPTIONAL: turns the enchant glint on every item rainbow

The power list is read straight from the plugin's Java source, so new powers get icons automatically.
Weapon looks point at the player's own minecraft:item/<weapon> models and tint them, so they work on
top of any texture pack.
"""
import colorsys
import copy
import glob
import hashlib
import json
import math
import os
import re
import shutil

from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PACK = os.path.join(ROOT, "resourcepack")
GLINT = os.path.join(ROOT, "resourcepack-chroma-glint")
NS = "omnipotence"
MCMETA_FORMAT = {"min_format": [75, 0], "max_format": [75, 0]}  # Minecraft 1.21.11
HUES = 12  # rainbow weapon color changes once a second, full cycle every 12 seconds
MATERIALS = ["wooden", "stone", "copper", "iron", "golden", "diamond", "netherite"]
SIMPLE = [f"{m}_sword" for m in MATERIALS] + [f"{m}_axe" for m in MATERIALS] + ["mace"]


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(data, f, separators=(",", ":"))


def save_png(img, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


def rgb(h, s, v=1.0):
    r, g, b = colorsys.hsv_to_rgb(h % 1.0, s, v)
    return [round(r, 3), round(g, 3), round(b, 3)]


def rgb255(h, s, v, a=255):
    r, g, b = colorsys.hsv_to_rgb(h % 1.0, max(0, min(1, s)), max(0, min(1, v)))
    return (int(r * 255), int(g * 255), int(b * 255), a)


def leaf(model):
    return {"type": "minecraft:model", "model": model}


# =====================================================================
#  Power list (parsed from the Java source)
# =====================================================================

def read_powers():
    out = []
    for f in sorted(glob.glob(os.path.join(ROOT, "src/main/java/me/omnipotence/power/*.java"))):
        src = open(f).read()
        # files can use "var C = Power.Category.X" per section; track the latest one before each power
        cats = [(m.start(), m.group(1)) for m in re.finditer(r'var C = Power\.Category\.([A-Z]+)', src)]
        for m in re.finditer(r'Power\.active\("([a-z_]+)",\s*"([^"]+)",\s*Material\.[A-Z0-9_]+,\s*([A-Za-z]+),', src):
            pid, name, cat = m.groups()
            if cat == "C":
                prior = [c for pos, c in cats if pos < m.start()]
                cat = prior[-1] if prior else "DESTRUCTION"
            out.append((pid, name, cat))
        for pid, name in re.findall(r'Power\.form\("([a-z_]+)",\s*"([^"]+)"', src):
            out.append((pid, name, "FORMS"))
        for pid, name in re.findall(r'Power\.ability\("([a-z_]+)",\s*"([^"]+)"', src):
            out.append((pid, name, "ABILITIES"))
    return out


CATEGORY_HUE = {
    "FORMS": 0.12, "DESTRUCTION": 0.0, "ELEMENTS": 0.07, "TELEKINESIS": 0.82, "MOVEMENT": 0.52,
    "SUMMONS": 0.33, "REALITY": 0.42, "MIND": 0.75, "DIVINE": 0.15,
    "ABILITIES": 0.10, "COSMIC": 0.62, "NECROMANCY": 0.98, "NATURE": 0.30, "SHADOW": 0.72,
    "ARCANE": 0.80, "CHAOS": 0.90, "WEAPONS": 0.58,
}

# =====================================================================
#  Glyphs: little pictures drawn on a 32x32 mask
# =====================================================================

S = 32


def poly(d, pts, fill=255):
    d.polygon([(x, y) for x, y in pts], fill=fill)


def g_bolt(d):
    poly(d, [(18, 3), (8, 18), (15, 18), (11, 29), (24, 12), (17, 12), (21, 3)])


def g_flame(d):
    poly(d, [(16, 3), (22, 11), (25, 18), (23, 25), (16, 29), (9, 25), (7, 18), (11, 13), (13, 18), (15, 11)])
    d.ellipse((12, 18, 20, 28), fill=255)


def g_snow(d):
    for a in range(0, 180, 60):
        r = math.radians(a)
        x, y = math.cos(r) * 12, math.sin(r) * 12
        d.line((16 - x, 16 - y, 16 + x, 16 + y), fill=255, width=3)
    for a in range(0, 360, 60):
        r = math.radians(a)
        cx, cy = 16 + math.cos(r) * 8, 16 + math.sin(r) * 8
        d.ellipse((cx - 2, cy - 2, cx + 2, cy + 2), fill=255)


def g_beam(d):
    poly(d, [(5, 24), (8, 27), (30, 9), (30, 2), (23, 2)])
    d.ellipse((1, 21, 12, 31), fill=255)
    d.ellipse((4, 24, 9, 29), fill=0)


def g_burst(d):
    pts = []
    for i in range(16):
        r = 13 if i % 2 == 0 else 6
        a = math.pi * 2 * i / 16
        pts.append((16 + math.cos(a) * r, 16 + math.sin(a) * r))
    poly(d, pts)


def g_skull(d):
    d.ellipse((7, 4, 25, 22), fill=255)
    d.rectangle((10, 18, 22, 27), fill=255)
    d.ellipse((10, 11, 15, 16), fill=0)
    d.ellipse((17, 11, 22, 16), fill=0)
    d.rectangle((13, 23, 14, 27), fill=0)
    d.rectangle((18, 23, 19, 27), fill=0)


def g_spiral(d):
    pts = []
    for i in range(120):
        t = i / 120 * math.pi * 5
        r = 1 + t * 0.85
        pts.append((16 + math.cos(t) * r, 16 + math.sin(t) * r))
    d.line(pts, fill=255, width=3)


def g_wave(d):
    for row in (10, 18, 26):
        pts = [(x, row + math.sin(x / 3.2) * 3) for x in range(2, 31)]
        d.line(pts, fill=255, width=3)


def g_rock(d):
    poly(d, [(6, 22), (9, 9), (17, 4), (26, 9), (28, 20), (20, 28), (10, 28)])
    d.line((11, 12, 17, 18), fill=0, width=1)
    d.line((17, 18, 22, 13), fill=0, width=1)


def g_eye(d):
    d.ellipse((3, 9, 29, 23), fill=255)
    d.ellipse((11, 9, 21, 23), fill=0)
    d.ellipse((13, 11, 19, 21), fill=255)
    d.ellipse((15, 14, 17, 18), fill=0)


def g_wing(d):
    for i in range(5):
        d.line((6, 26, 9 + i * 4, 4 + i * 4), fill=255, width=3)
    poly(d, [(6, 26), (9, 4), (28, 22)])


def g_shield(d):
    poly(d, [(16, 3), (27, 7), (26, 18), (16, 29), (6, 18), (5, 7)])
    poly(d, [(16, 8), (22, 10), (21, 17), (16, 23), (11, 17), (10, 10)], fill=0)
    poly(d, [(16, 11), (19, 12), (18, 17), (16, 19), (14, 17), (13, 12)])


def g_cross(d):
    d.rectangle((13, 3, 19, 29), fill=255)
    d.rectangle((5, 10, 27, 16), fill=255)


def g_heart(d):
    d.ellipse((4, 6, 17, 19), fill=255)
    d.ellipse((15, 6, 28, 19), fill=255)
    poly(d, [(5, 14), (27, 14), (16, 28)])


def g_sword(d):
    poly(d, [(27, 3), (29, 5), (13, 21), (11, 19)])
    d.line((7, 17, 15, 25), fill=255, width=3)
    d.line((5, 27, 11, 21), fill=255, width=3)


def g_hammer(d):
    poly(d, [(14, 4), (28, 4), (28, 13), (14, 13)])
    d.line((19, 13, 8, 29), fill=255, width=4)


def g_clock(d):
    d.ellipse((4, 4, 28, 28), fill=255)
    d.ellipse((7, 7, 25, 25), fill=0)
    d.line((16, 16, 16, 9), fill=255, width=2)
    d.line((16, 16, 21, 19), fill=255, width=2)


def g_orb(d):
    d.ellipse((8, 8, 24, 24), fill=255)
    d.arc((2, 10, 30, 22), 0, 360, fill=255, width=2)


def g_meteor(d):
    d.ellipse((15, 15, 28, 28), fill=255)
    for i in range(4):
        d.line((4 + i * 2, 6 + i * 4, 17, 18), fill=255, width=2)


def g_hand(d):
    d.rounded_rectangle((9, 14, 24, 28), 4, fill=255)
    for i, h in enumerate((7, 4, 5, 8)):
        x = 9 + i * 4
        d.rounded_rectangle((x, h, x + 3, 18), 1, fill=255)
    d.rounded_rectangle((3, 15, 10, 19), 1, fill=255)


def g_crown(d):
    poly(d, [(4, 24), (4, 10), (10, 17), (16, 6), (22, 17), (28, 10), (28, 24)])
    d.rectangle((4, 25, 28, 28), fill=255)


def g_tree(d):
    poly(d, [(16, 2), (27, 16), (5, 16)])
    poly(d, [(16, 8), (29, 23), (3, 23)])
    d.rectangle((14, 23, 18, 30), fill=255)


def g_mountain(d):
    poly(d, [(2, 28), (12, 8), (18, 17), (22, 12), (30, 28)])
    poly(d, [(10, 12), (12, 8), (14, 12)], fill=0)


def g_drop(d):
    poly(d, [(16, 3), (24, 17), (8, 17)])
    d.ellipse((8, 11, 24, 28), fill=255)


def g_tornado(d):
    for i, w in enumerate((26, 21, 16, 11, 7)):
        y = 4 + i * 5
        x = 16 - w // 2 + (i % 2) * 2
        d.rounded_rectangle((x, y, x + w, y + 3), 1, fill=255)


def g_sun(d):
    d.ellipse((10, 10, 22, 22), fill=255)
    for a in range(0, 360, 45):
        r = math.radians(a)
        d.line((16 + math.cos(r) * 9, 16 + math.sin(r) * 9, 16 + math.cos(r) * 14, 16 + math.sin(r) * 14), fill=255, width=2)


def g_moon(d):
    d.ellipse((5, 5, 27, 27), fill=255)
    d.ellipse((11, 2, 31, 22), fill=0)


def g_chain(d):
    for i in range(3):
        x = 4 + i * 8
        d.ellipse((x, 9 + i * 3, x + 11, 19 + i * 3), outline=255, width=3)


def g_ghost(d):
    d.ellipse((7, 3, 25, 21), fill=255)
    poly(d, [(7, 12), (25, 12), (25, 29), (21, 25), (16, 29), (11, 25), (7, 29)])
    d.ellipse((11, 9, 14, 13), fill=0)
    d.ellipse((18, 9, 21, 13), fill=0)


def g_bomb(d):
    d.ellipse((5, 9, 25, 29), fill=255)
    d.line((19, 10, 25, 4), fill=255, width=3)
    for a in range(0, 360, 90):
        r = math.radians(a + 45)
        d.line((26, 3, 26 + math.cos(r) * 3, 3 + math.sin(r) * 3), fill=255, width=1)


def g_target(d):
    d.ellipse((3, 3, 29, 29), outline=255, width=3)
    d.ellipse((10, 10, 22, 22), outline=255, width=3)
    d.line((16, 0, 16, 32), fill=255, width=2)
    d.line((0, 16, 32, 16), fill=255, width=2)


def g_arrow(d):
    poly(d, [(28, 4), (28, 14), (24, 10), (8, 26), (6, 24), (22, 8), (18, 4)])


def g_portal(d):
    d.ellipse((7, 2, 25, 30), outline=255, width=4)
    d.ellipse((12, 8, 20, 24), fill=255)


def g_brain(d):
    d.ellipse((4, 7, 18, 25), fill=255)
    d.ellipse((14, 7, 28, 25), fill=255)
    d.line((16, 8, 16, 24), fill=0, width=1)
    d.arc((7, 10, 14, 17), 0, 180, fill=0)
    d.arc((18, 15, 25, 22), 180, 360, fill=0)


def g_star(d):
    pts = []
    for i in range(10):
        r = 14 if i % 2 == 0 else 6
        a = -math.pi / 2 + math.pi * 2 * i / 10
        pts.append((16 + math.cos(a) * r, 17 + math.sin(a) * r))
    poly(d, pts)


def g_figure(d):
    d.ellipse((12, 3, 20, 11), fill=255)
    poly(d, [(10, 12), (22, 12), (25, 22), (21, 22), (20, 16), (19, 29), (13, 29), (12, 16), (11, 22), (7, 22)])


def g_leaf(d):
    poly(d, [(6, 26), (8, 12), (16, 5), (27, 4), (26, 15), (19, 23)])
    d.line((6, 27, 22, 9), fill=0, width=1)


def g_paw(d):
    d.ellipse((9, 15, 23, 28), fill=255)
    for x, y in ((5, 9), (11, 4), (18, 4), (24, 9)):
        d.ellipse((x, y, x + 6, y + 7), fill=255)


def g_pickaxe(d):
    d.arc((3, 3, 29, 22), 200, 340, fill=255, width=4)
    d.line((16, 6, 9, 29), fill=255, width=3)


def g_rune(d):
    for rot in (0, 180):
        pts = [(16 + 13 * math.cos(math.radians(a + rot - 90)), 16 + 13 * math.sin(math.radians(a + rot - 90))) for a in (0, 120, 240)]
        d.polygon(pts, outline=255)
        d.line(pts + [pts[0]], fill=255, width=2)
    d.ellipse((13, 13, 19, 19), fill=255)


def g_dice(d):
    d.rounded_rectangle((5, 5, 27, 27), 4, fill=255)
    for x, y in ((10, 10), (16, 16), (22, 22), (22, 10), (10, 22)):
        d.ellipse((x - 2, y - 2, x + 2, y + 2), fill=0)


def g_planet(d):
    d.ellipse((9, 9, 23, 23), fill=255)
    d.arc((1, 12, 31, 20), 160, 380, fill=255, width=2)
    d.ellipse((24, 4, 27, 7), fill=255)
    d.ellipse((4, 24, 6, 26), fill=255)


def g_drop_blood(d):
    poly(d, [(16, 2), (25, 18), (7, 18)])
    d.ellipse((7, 12, 25, 30), fill=255)
    d.ellipse((11, 17, 15, 22), fill=0)


GLYPHS = {n[2:]: f for n, f in globals().items() if n.startswith("g_")}

RULES = [
    (r"lightning|storm|smite|thunder|judgement|bolt|chain_lightning|sky_command|weather", "bolt"),
    (r"time|clock|rewind", "clock"),
    (r"flame|fire|inferno|volcano|magma|hellfire|solar|phoenix|bullet", "flame"),
    (r"ice|frost|freeze|blizzard|zero|snow", "snow"),
    (r"beam|laser|ray|sonic|stare|pillar", "beam"),
    (r"nuke|tnt|bomb|atom|chain_reaction|supernova|cataclysm", "bomb"),
    (r"meteor|starfall|comet|spirit", "meteor"),
    (r"wither|skull|undead|soul|death|nightmare", "skull"),
    (r"black_hole|horizon|implosion|gravity|orb|plasma", "orb"),
    (r"tsunami|whirlpool|tidal|acid|poison|water", "wave"),
    (r"tornado|cyclone|sandstorm|wind", "tornado"),
    (r"earth|crater|quake|fissure|sinkhole|rock|debris|barrage|flatten|anvil|crush|ground|shockwave", "rock"),
    (r"mountain|island|wall|bridge|rift", "mountain"),
    (r"forest|desert|bloom|midas|lava_lake", "tree"),
    (r"eye|omniscien|blind|eclipse|seeing", "eye"),
    (r"flight|wing|angel|ascension", "wing"),
    (r"aegis|invincib|shield|dome|repulsion|retribution|sanctuary|cage|tomb|prison", "shield"),
    (r"heal|bless|mercy|restoration|holy|nova", "cross"),
    (r"sword|blade|warp_strike|rush", "sword"),
    (r"hammer|kinetic|titan", "hammer"),
    (r"grab|choke|fling|pull|repulse|levitat|float|puppet|force|mass_fling", "hand"),
    (r"teleport|blink|portal|door|swap|recall|banish|astral|summon_all|chaos", "portal"),
    (r"dash|leap|rocket|speed|sonic_leap", "arrow"),
    (r"mind|confus|scramble|fear|kneel|control|polymorph|disarm|paralyze", "brain"),
    (r"wolf|golem|vex|legion|phantom|creeper|fang|warden|ravager|doppel|blaze|ender|summon", "ghost"),
    (r"avatar|voice|announcement", "crown"),
    (r"shrink|grow|ant", "figure"),
    (r"shadow|night|moon|illusion", "moon"),
    (r"day|sun|light", "sun"),
    (r"drain|life", "heart"),
    (r"homing|missile|seeker|target", "target"),
    (r"dice|wild|shuffle|chaos|confetti|disco|prism|banana|slip|boing|pig|sheep|size_chaos|rubber|topsy", "dice"),
    (r"blood|siphon|exsanguinate", "drop_blood"),
    (r"star|comet|cosmic|planet|nebula|galaxy|moon|asteroid|pulsar|singularity|constellation|big_bang|orbital|wormhole|zero_point", "planet"),
    (r"rune|glyph|sigil|arcane|mana|hex|spell|dispel|familiar|empower", "rune"),
    (r"thorn|vine|root|entangle|spore|flower|bloom|overgrowth|treant|locust|web", "leaf"),
    (r"bear|bee|goat|beast|frog|toad|predator|paw", "paw"),
    (r"smelt|vein|feller|mine|magnet|loot|replant|crop|harvest|reach|xp|wisdom", "pickaxe"),
]
CATEGORY_GLYPH = {"ABILITIES": "pickaxe", "COSMIC": "planet", "NECROMANCY": "skull", "NATURE": "leaf",
                  "SHADOW": "moon", "ARCANE": "rune", "CHAOS": "dice", "WEAPONS": "sword", "FORMS": "star", "DESTRUCTION": "burst", "ELEMENTS": "flame", "TELEKINESIS": "hand",
                  "MOVEMENT": "arrow", "SUMMONS": "ghost", "REALITY": "spiral", "MIND": "brain", "DIVINE": "sun"}


EXACT = {
    "auto_smelt": "flame", "vein_miner": "pickaxe", "tree_feller": "tree", "instant_mine": "pickaxe", "item_magnet": "target",
    "lucky_loot": "star", "xp_boost": "orb", "auto_replant": "leaf", "crop_aura": "sun", "long_reach": "hand",
    "never_hungry": "heart", "keep_inventory": "shield", "no_fall": "wing", "night_vision": "eye", "water_lung": "drop",
    "fire_skin": "flame", "mob_ward": "skull", "auto_repair": "hammer", "unshakable": "mountain", "vitality": "heart",
    "double_jump": "arrow", "wall_climb": "hand", "step_up": "mountain", "swift": "arrow", "water_walk": "wave",
    "pet_bond": "paw", "creative_fly_speed": "wing", "arcane_missiles": "target", "arcane_beam": "beam", "mana_bomb": "bomb",
    "spell_reflect": "shield", "arcane_orbs": "orb", "teleport_other": "portal", "runic_prison": "shield",
    "levitation_field": "hand", "familiars": "ghost", "mana_storm": "star", "arcane_nova": "burst", "arcane_barrage": "arrow",
    "chaos_bolt": "bolt", "explosive_sheep": "bomb", "chaos_rain": "drop", "chaos_nova": "burst", "pig_prison": "shield",
    "confetti_cannon": "star", "disco_inferno": "sun", "shuffle": "portal",
}


def glyph_for(pid, cat):
    if pid in EXACT:
        return EXACT[pid]
    for pattern, g in RULES:
        if re.search(pattern, pid):
            return g
    return CATEGORY_GLYPH.get(cat, "star")


def power_icon(pid, cat):
    seed = int(hashlib.md5(pid.encode()).hexdigest()[:8], 16)
    base_h = CATEGORY_HUE.get(cat, 0.0)
    h1 = (base_h + ((seed % 100) / 100 - 0.5) * 0.22) % 1.0
    h2 = (h1 + 0.08 + (seed >> 8) % 20 / 100) % 1.0
    rainbow = cat in ("DIVINE", "FORMS", "CHAOS", "COSMIC") and seed % 3 == 0

    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    px = img.load()

    # rune-stone background: rounded square, dark tint of the category color, glowing rim
    frame = Image.new("L", (S, S), 0)
    ImageDraw.Draw(frame).rounded_rectangle((0, 0, S - 1, S - 1), 7, fill=255)
    fpx = frame.load()
    for y in range(S):
        for x in range(S):
            if not fpx[x, y]:
                continue
            dx, dy = (x - 15.5) / 16, (y - 15.5) / 16
            glow = max(0.0, 1 - math.hypot(dx, dy))
            px[x, y] = rgb255(base_h, 0.75, 0.12 + 0.28 * glow, 255)
    edge = frame.filter(ImageFilter.MinFilter(3))
    epx = edge.load()
    for y in range(S):
        for x in range(S):
            if fpx[x, y] and not epx[x, y]:
                px[x, y] = rgb255(base_h + (x + y) / 160, 0.6, 0.95)

    # glyph with dark outline and gradient color
    mask = Image.new("L", (S, S), 0)
    GLYPHS[glyph_for(pid, cat)](ImageDraw.Draw(mask))
    m = mask.point(lambda v: 255 if v > 100 else 0)
    outline = m.filter(ImageFilter.MaxFilter(3))
    mpx, opx = m.load(), outline.load()
    for y in range(S):
        for x in range(S):
            if opx[x, y] and not mpx[x, y] and fpx[x, y]:
                px[x, y] = (10, 6, 16, 255)
    for y in range(S):
        for x in range(S):
            if not mpx[x, y]:
                continue
            t = y / (S - 1)
            if rainbow:
                c = rgb255((x + y) / 48 + seed % 7 / 7, 0.75, 1.0)
            else:
                hue = h1 + (h2 - h1) * t
                c = rgb255(hue, 0.35 + 0.55 * t, 1.0 - 0.25 * t)
            px[x, y] = c
    # highlight: brighten top-left edge pixels of the glyph
    for y in range(1, S):
        for x in range(1, S):
            if mpx[x, y] and not mpx[x - 1, y - 1]:
                r, g, b, a = px[x, y]
                px[x, y] = (min(255, r + 70), min(255, g + 70), min(255, b + 70), a)
    # sparkles
    for k in range(3):
        sx, sy = (seed >> (k * 5)) % 24 + 4, (seed >> (k * 5 + 3)) % 24 + 4
        if fpx[sx, sy] and not mpx[sx, sy]:
            px[sx, sy] = (255, 255, 255, 220)
    return img


# =====================================================================
#  Rainbow weapons (cycling tint, real-world clock) + sparkle overlay
# =====================================================================

VANILLA = {
    "bow": {
        "type": "minecraft:condition", "property": "minecraft:using_item",
        "on_false": leaf("minecraft:item/bow"),
        "on_true": {
            "type": "minecraft:range_dispatch", "property": "minecraft:use_duration", "scale": 0.05,
            "entries": [{"threshold": 0.65, "model": leaf("minecraft:item/bow_pulling_1")},
                        {"threshold": 0.9, "model": leaf("minecraft:item/bow_pulling_2")}],
            "fallback": leaf("minecraft:item/bow_pulling_0"),
        },
    },
    "crossbow": {
        "type": "minecraft:select", "property": "minecraft:charge_type",
        "cases": [{"when": "arrow", "model": leaf("minecraft:item/crossbow_arrow")},
                  {"when": "rocket", "model": leaf("minecraft:item/crossbow_firework")}],
        "fallback": {
            "type": "minecraft:condition", "property": "minecraft:using_item",
            "on_false": leaf("minecraft:item/crossbow"),
            "on_true": {
                "type": "minecraft:range_dispatch", "property": "minecraft:crossbow/pull",
                "entries": [{"threshold": 0.58, "model": leaf("minecraft:item/crossbow_pulling_1")},
                            {"threshold": 1.0, "model": leaf("minecraft:item/crossbow_pulling_2")}],
                "fallback": leaf("minecraft:item/crossbow_pulling_0"),
            },
        },
    },
}


def tinted(tree, color):
    t = copy.deepcopy(tree)

    def walk(node):
        if isinstance(node, dict):
            if node.get("type") == "minecraft:model":
                node["tints"] = [{"type": "minecraft:constant", "value": color}]
            for v in node.values():
                walk(v)
        elif isinstance(node, list):
            for v in node:
                walk(v)
    walk(t)
    return t


def rainbow_select(tree, saturation):
    cases = []
    for i in range(HUES):
        cases.append({"when": [str(s) for s in range(60) if s % HUES == i], "model": tinted(tree, rgb(i / HUES, saturation))})
    return {"type": "minecraft:select", "property": "minecraft:local_time", "pattern": "s", "cases": cases,
            "fallback": copy.deepcopy(tree)}


def shimmer_model(item):
    write_json(os.path.join(PACK, "assets", NS, "models", "item", "shimmer", item + ".json"),
               {"parent": f"minecraft:item/{item}", "textures": {"layer0": f"{NS}:item/shimmer"}})
    return leaf(f"{NS}:item/shimmer/{item}")


def rainbow_item(name, tree, saturation, sparkle_item):
    layers = [rainbow_select(tree, saturation)]
    if sparkle_item:
        layers.append(shimmer_model(sparkle_item))
    write_json(os.path.join(PACK, "assets", NS, "items", name + ".json"),
               {"model": {"type": "minecraft:composite", "models": layers}})


def make_shimmer_texture():
    frames = 16
    img = Image.new("RGBA", (16, 16 * frames), (0, 0, 0, 0))
    px = img.load()
    for f in range(frames):
        for k in range(3):
            t = ((f / frames) + k / 3) % 1.0
            x, y = int(2 + t * 11), int(13 - t * 11)
            r, g, b = [int(c * 255) for c in colorsys.hsv_to_rgb((t + f / frames) % 1.0, 0.35, 1.0)]
            bright = 0.5 + 0.5 * math.sin((f + k * 5) / frames * math.pi * 2)
            px[x, y + f * 16] = (255, 255, 255, int(150 + 105 * bright))
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                xx, yy = x + dx, y + dy
                if 0 <= xx < 16 and 0 <= yy < 16:
                    px[xx, yy + f * 16] = (r, g, b, int(90 * bright) + 40)
    path = os.path.join(PACK, "assets", NS, "textures", "item", "shimmer.png")
    save_png(img, path)
    with open(path + ".mcmeta", "w") as fh:
        json.dump({"animation": {"frametime": 2}}, fh)


# =====================================================================
#  Tooltip style "omnipotence:divine"
# =====================================================================

def make_tooltip():
    size, border = 100, 11
    bg = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    b = bg.load()
    for y in range(9, size - 9):
        for x in range(9, size - 9):
            if (x in (9, size - 10)) and (y in (9, size - 10)):
                continue
            b[x, y] = (18, 6, 30, 238)
    fr = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    f = fr.load()
    top, bottom, side = (255, 90, 220, 255), (90, 220, 255, 255), (170, 120, 255, 255)
    lo, hi = 10, size - 11
    for x in range(lo + 1, hi):
        f[x, lo] = top
        f[x, hi] = bottom
    for y in range(lo + 1, hi):
        f[lo, y] = side
        f[hi, y] = side
    scaling = {"gui": {"scaling": {"type": "nine_slice", "width": size, "height": size, "border": border}}}
    d = os.path.join(PACK, "assets", NS, "textures", "gui", "sprites", "tooltip")
    for name, img in (("divine_background", bg), ("divine_frame", fr)):
        save_png(img, os.path.join(d, name + ".png"))
        with open(os.path.join(d, name + ".png.mcmeta"), "w") as fh:
            json.dump(scaling, fh)


# =====================================================================
#  Icons / glint
# =====================================================================

def make_pack_icon(path, glint=False):
    size = 128
    img = Image.new("RGBA", (size, size), (12, 8, 24, 255))
    px = img.load()
    c = size / 2
    for y in range(size):
        for x in range(size):
            dx, dy = x - c + 0.5, y - c + 0.5
            ang = math.atan2(dy, dx)
            dist = math.hypot(dx, dy)
            star = 46 * (0.35 + 0.65 * abs(math.cos(2 * ang)) ** 6)
            if dist < star:
                v = 1.0 - 0.45 * (dist / star)
                px[x, y] = rgb255(ang / (2 * math.pi) + dist / 90, 0.75, v)
            elif glint and (x + y) % 16 < 3:
                px[x, y] = rgb255((x - y) / size, 0.7, 0.5)
    save_png(img, path)


def make_glint_texture(path):
    size = 128
    img = Image.new("RGBA", (size, size), (0, 0, 0, 255))
    px = img.load()
    for y in range(size):
        for x in range(size):
            u = (x + y * 0.35) / size
            band = 0.5 + 0.5 * math.sin(u * math.pi * 2 * 3)
            px[x, y] = rgb255(u, 0.9, 0.15 + 0.85 * band ** 1.6)
    save_png(img, path)


# =====================================================================

def main():
    for d in (PACK, GLINT):
        if os.path.exists(d):
            shutil.rmtree(d)
        os.makedirs(d)

    write_json(os.path.join(PACK, "pack.mcmeta"), {"pack": {
        "description": "§dOmnipotence§r - power icons & the rainbow Killer", **MCMETA_FORMAT}})
    make_pack_icon(os.path.join(PACK, "pack.png"))
    make_shimmer_texture()
    make_tooltip()

    # every power
    powers = read_powers()
    sheet = Image.new("RGBA", (16 * 36, ((len(powers) + 15) // 16) * 36), (30, 30, 36, 255))
    for i, (pid, name, cat) in enumerate(powers):
        icon = power_icon(pid, cat)
        save_png(icon, os.path.join(PACK, "assets", NS, "textures", "item", "power", pid + ".png"))
        write_json(os.path.join(PACK, "assets", NS, "models", "item", "power", pid + ".json"),
                   {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/power/{pid}"}})
        write_json(os.path.join(PACK, "assets", NS, "items", "power", pid + ".json"),
                   {"model": leaf(f"{NS}:item/power/{pid}")})
        sheet.paste(icon, ((i % 16) * 36 + 2, (i // 16) * 36 + 2), icon)
    sheet.save(os.path.join(ROOT, "tools", "icon-sheet.png"))

    # empty Power Mode slot
    empty = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(empty).rounded_rectangle((1, 1, S - 2, S - 2), 7, fill=(20, 16, 28, 170), outline=(90, 80, 110, 255), width=1)
    save_png(empty, os.path.join(PACK, "assets", NS, "textures", "item", "empty_slot.png"))
    write_json(os.path.join(PACK, "assets", NS, "models", "item", "empty_slot.json"),
               {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/empty_slot"}})
    write_json(os.path.join(PACK, "assets", NS, "items", "empty_slot.json"), {"model": leaf(f"{NS}:item/empty_slot")})

    # rainbow Killer weapons, Scepter, Sigil
    for item in SIMPLE:
        rainbow_item(f"killer/{item}", leaf(f"minecraft:item/{item}"), 0.45, item)
    for item in ("bow", "crossbow"):
        rainbow_item(f"killer/{item}", VANILLA[item], 0.45, item)
    rainbow_item("scepter", leaf("minecraft:item/nether_star"), 0.6, "nether_star")
    rainbow_item("sigil", leaf("minecraft:item/netherite_upgrade_smithing_template"), 0.55, "netherite_upgrade_smithing_template")

    # optional chroma glint pack
    write_json(os.path.join(GLINT, "pack.mcmeta"), {"pack": {
        "description": "§dOmnipotence§r - rainbow enchant glint (all items)", **MCMETA_FORMAT}})
    make_pack_icon(os.path.join(GLINT, "pack.png"), glint=True)
    tex = os.path.join(GLINT, "assets", "minecraft", "textures", "misc")
    make_glint_texture(os.path.join(tex, "enchanted_glint_item.png"))
    make_glint_texture(os.path.join(tex, "enchanted_glint_armor.png"))

    print(f"Done: {len(powers)} power icons, {len(SIMPLE) + 2} rainbow weapons, scepter, sigil, tooltip style.")


if __name__ == "__main__":
    main()
