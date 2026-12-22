"""Writes the resources of one BarelyPipes module: textures, models, item definitions, blockstate, recipes and lang.

Usage: python scripts/make_assets.py <mc> <forge|neoforge> [--check]

Pipe textures are drawn by make_textures.py; the item icons in textures/item and the lang file are kept by hand. Everything else is
written here so all ten modules stay identical apart from the format differences between Minecraft versions:

  26.x    items/<id>.json item definitions, models/item/<id>.json, data/<ns>/recipe/, result {id, count}
  1.21.1  models/item/<id>.json, data/<ns>/recipe/, result {id, count}
  1.20.1  models/item/<id>.json, data/<ns>/recipes/, result {item, count}, tags as {"tag": ...}
"""
import json
import os
import shutil
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
AF = r"H:\Minecraft Projects\AeroFlux\versions"
MODID = "barelypipes"
TIERS = ["iron", "gold", "diamond"]
TIERED = ["fluid", "item", "energy", "gas"]
UNTIERED = ["redstone", "me", "dense_me", "storage"]



def family(mc):
    return "26" if mc.startswith("26") else mc


def pipe_ids():
    ids = []
    for t in TIERED:
        for tier in TIERS:
            ids.append((f"{tier}_{t}_pipe", t, tier))
    for t in UNTIERED:
        ids.append((f"{t}_pipe", t, None))
    return ids


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2, ensure_ascii=False)
        f.write("\n")


def ref(namespace_path):
    return f"{MODID}:{namespace_path}"


def item_model(kind, tier):
    """The pipe's connector node for the inventory icon: its type glyph, in the tier's color, on every side."""
    face_texture = ref("block/pipe_" + kind + "_plug" + (f"_t{TIERS.index(tier) + 1}" if tier else ""))
    textures = {"node": face_texture, "particle": face_texture}
    sides = ("north", "south", "up", "down", "west", "east")
    core = {
        "from": [2, 2, 2], "to": [14, 14, 14],
        "faces": {side: {"uv": [0, 0, 16, 16], "texture": "#node"} for side in sides},
    }
    return {
        "gui_light": "side",
        "textures": textures,
        "elements": [core],
        "display": {
            "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
            "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
            "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
            "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
        },
    }


FLAT_ITEMS = ["speed_upgrade", "capacity_upgrade", "filter_upgrade", "priority_upgrade"]


def recipes(fam):
    """Recipes as (name, builder(fam) -> json). Vanilla ingredients only, so no loader tag differences."""
    def ing(item):
        if fam != "26":
            return {"item": item}
        return item

    def result(item, count=1):
        if fam == "1.20.1":
            return {"item": f"{MODID}:{item}", "count": count}
        return {"id": f"{MODID}:{item}", "count": count}

    def shaped(pattern, key, out, count=1, category="misc"):
        data = {"type": "minecraft:crafting_shaped", "category": category,
                "key": {k: ing(v) for k, v in key.items()}, "pattern": pattern, "result": result(out, count)}
        return data

    out = {}
    base = {"iron": "minecraft:iron_ingot", "gold": "minecraft:gold_ingot", "diamond": "minecraft:diamond"}
    carrier = {"item": "minecraft:copper_ingot", "fluid": "minecraft:glass", "energy": "minecraft:redstone",
               "gas": "minecraft:amethyst_shard"}
    for t in TIERED:
        for tier in TIERS:
            out[f"{tier}_{t}_pipe"] = shaped(["TTT", "CCC", "TTT"], {"T": base[tier], "C": carrier[t]},
                                             f"{tier}_{t}_pipe", 6)
    out["redstone_pipe"] = shaped(["III", "RRR", "III"], {"I": "minecraft:iron_ingot", "R": "minecraft:redstone"},
                                  "redstone_pipe", 6, "redstone")
    out["storage_pipe"] = shaped(["III", "EEE", "III"], {"I": "minecraft:iron_ingot", "E": "minecraft:emerald"},
                                 "storage_pipe", 6)
    out["conduit_tool"] = shaped(["I I", " D ", " I "], {"I": "minecraft:iron_ingot", "D": "minecraft:diamond"},
                                 "conduit_tool", 1, "equipment")
    out["speed_upgrade"] = shaped(["RGR", "RQR", "RGR"], {"R": "minecraft:redstone", "G": "minecraft:gold_ingot",
                                                          "Q": "minecraft:quartz"}, "speed_upgrade")
    out["capacity_upgrade"] = shaped(["RGR", "RCR", "RGR"], {"R": "minecraft:redstone", "G": "minecraft:gold_ingot",
                                                             "C": "minecraft:chest"}, "capacity_upgrade")
    out["filter_upgrade"] = shaped(["IPI", "PHP", "IPI"], {"I": "minecraft:iron_ingot", "P": "minecraft:paper",
                                                           "H": "minecraft:hopper"}, "filter_upgrade")
    out["priority_upgrade"] = shaped(["IPI", "PCP", "IPI"], {"I": "minecraft:iron_ingot", "P": "minecraft:paper",
                                                             "C": "minecraft:comparator"}, "priority_upgrade")
    return out


def conditional(data, loader, fam, modid):
    """Adds the mod-loaded condition for recipes that need another mod."""
    if loader == "neoforge" and fam != "1.20.1":
        data = {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": modid}], **data}
    elif loader == "neoforge":
        data = {"conditions": [{"type": "forge:mod_loaded", "modid": modid}], **data}
    elif fam == "26":
        # Forge 26.x wraps a conditional recipe in a forge:conditional entry.
        data = {"type": "forge:conditional", "forge:condition": {"type": "forge:mod_loaded", "modid": modid},
                "recipes": [{"recipe": data}]}
    else:
        data = {"conditions": [{"type": "forge:mod_loaded", "modid": modid}], **data}
    return data


def ae_recipes(fam):
    def ing(item):
        return {"item": item} if fam != "26" else item

    def result(item, count=1):
        return {"item": f"{MODID}:{item}", "count": count} if fam == "1.20.1" else {"id": f"{MODID}:{item}", "count": count}

    me = {"type": "minecraft:crafting_shaped", "category": "misc",
          "key": {"C": ing("minecraft:copper_ingot"), "D": ing("minecraft:glowstone_dust"),
                  "X": ing("minecraft:amethyst_shard")},
          "pattern": ["CCC", "DXD", "CCC"], "result": result("me_pipe", 8)}
    dense_in = [ing(f"{MODID}:me_pipe")] * 4 + [ing("minecraft:glowstone_dust"), ing("minecraft:redstone")]
    dense = {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": dense_in,
             "result": result("dense_me_pipe")}
    return {"me_pipe": me, "dense_me_pipe": dense}


def main(mc, loader):
    fam = family(mc)
    mod = os.path.join(ROOT, f"{loader}-{mc}")
    res = os.path.join(mod, "src", "main", "resources")
    common = os.path.join(ROOT, "common", "src", "main", "resources")
    assets = os.path.join(common, "assets", MODID)  # shared by every module: textures, glyphs, item models, lang
    mod_assets = os.path.join(res, "assets", MODID)  # per module: the blockstate (loader specific)
    data = os.path.join(res, "data", MODID)
    # textures
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import make_textures
    make_textures.main()
    afres = os.path.join(AF, f"mc{mc}" if f"mc{mc}" in os.listdir(AF) else "mc26.1.2", loader, "src", "main", "resources", "assets", "aeroflux")
    if fam == "26":
        # Barely Core draws the bundle; the model only supplies the break particles.
        write_json(os.path.join(mod_assets, "blockstates", "conduit_bundle.json"), {"variants": {"": {"model": ref("block/conduit_bundle")}}})
        write_json(os.path.join(mod_assets, "models", "block", "conduit_bundle.json"), {"textures": {"particle": ref("block/pipe_node")}})
    else:
        # blockstate: the loaders differ, so copy AeroFlux's and rename
        bs = open(os.path.join(afres, "blockstates", "conduit_bundle.json"), encoding="utf-8").read().replace("aeroflux", MODID)
        os.makedirs(os.path.join(mod_assets, "blockstates"), exist_ok=True)
        open(os.path.join(mod_assets, "blockstates", "conduit_bundle.json"), "w", encoding="utf-8", newline="\n").write(bs)
        write_json(os.path.join(mod_assets, "models", "block", "conduit_bundle.json"),
                   {"loader": ref("conduit_bundle"), "textures": {"node": ref("block/pipe_node"), "particle": ref("block/pipe_node")}})
    # item models and definitions
    for pid, kind, tier in pipe_ids():
        write_json(os.path.join(assets, "models", "item", pid + ".json"), item_model(kind, tier))
        if fam == "26":
            write_json(os.path.join(assets, "items", pid + ".json"),
                       {"model": {"type": "minecraft:model", "model": ref("item/" + pid)}})
    for name in FLAT_ITEMS:
        write_json(os.path.join(assets, "models", "item", name + ".json"),
                   {"parent": "minecraft:item/generated", "textures": {"layer0": ref("item/" + name)}})
        if fam == "26":
            write_json(os.path.join(assets, "items", name + ".json"),
                       {"model": {"type": "minecraft:model", "model": ref("item/" + name)}})
    # recipes
    rdir = os.path.join(data, "recipes" if fam == "1.20.1" else "recipe")
    shutil.rmtree(rdir, ignore_errors=True)
    for name, body in recipes(fam).items():
        if name == "storage_pipe" and fam in ("1.20.1", "1.21.1"):
            continue  # BarelyStorage has no build for these Minecraft versions: the pipe stays uncraftable
        write_json(os.path.join(rdir, name + ".json"), body)
    if not (loader == "forge" and mc == "1.21.1"):  # AE2 has no Forge build for 1.21.1, so its ME pipes get no recipe there
        for name, body in ae_recipes(fam).items():
            write_json(os.path.join(rdir, name + ".json"), conditional(body, loader, fam, "ae2"))
    print("assets written for", mod)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
