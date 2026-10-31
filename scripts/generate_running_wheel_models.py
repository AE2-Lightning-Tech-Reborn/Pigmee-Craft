"""Generate Minecraft cuboid models; Pigmee parts retain TedXenon's existing texture/UVs."""
import copy
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources"
ASSETS = ROOT / "assets/pigmeecraft"


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n")


def box(start, end, texture, angle=0):
    # Keep a block's normal texel density instead of stretching a whole texture over every beam.
    x0, y0, z0 = start
    x1, y1, z1 = end
    uvs = {"north": [x0, 16-y1, x1, 16-y0], "south": [x0, 16-y1, x1, 16-y0],
           "east": [z0, 16-y1, z1, 16-y0], "west": [z0, 16-y1, z1, 16-y0],
           "up": [x0, z0, x1, z1], "down": [x0, z0, x1, z1]}
    result = {"from": start, "to": end, "faces": {
        face: {"uv": uv, "texture": "#" + texture} for face, uv in uvs.items()}}
    if angle:
        result["rotation"] = {"origin": [8, 8, 8], "axis": "x", "angle": angle}
    return result


textures = {"wood": "minecraft:block/dark_oak_planks", "metal": "create:block/andesite_block",
            "shaft": "create:block/axis", "shaft_end": "create:block/axis_top",
            "particle": "create:block/andesite_block"}
stand = [box([0, 0, 1], [16, 1, 15], "wood")]
for x in [0, 14.5]:
    # A hollow bearing clears the rotating 4-pixel shaft at every angle, with no coplanar faces.
    stand += [box([x, 1, 6.5], [x + 1.5, 4.5, 9.5], "wood"),
              box([x, 4.5, 4.5], [x + 1.5, 5, 11.5], "metal"),
              box([x, 11, 4.5], [x + 1.5, 11.5, 11.5], "metal"),
              box([x, 5, 4.5], [x + 1.5, 11, 5], "metal"),
              box([x, 5, 11], [x + 1.5, 11, 11.5], "metal")]
wheel = []
for x0, x1 in [(0, 3), (13, 16)]:
    axle = box([x0, 6, 6], [x1, 10, 10], "shaft")
    for side, face in axle["faces"].items():
        if side in ["east", "west"]:
            face.update(texture="#shaft_end", uv=[6, 6, 10, 10])
        else:
            face.update(uv=[6, x0, 10, x1], rotation=90)
    wheel.append(axle)
for x in [2, 13]:
    for y in [1, 14]:
        for angle in [-45, 0, 45]:
            wheel.append(box([x, y, 5.1], [x + 1, y + 1, 10.9], "metal", angle))
    for z in [1, 14]:
        wheel.append(box([x, 5.1, z], [x + 1, 10.9, z + 1], "metal"))
    wheel += [box([x + .2, 1.8, 7.7], [x + .8, 14.2, 8.3], "wood"),
              box([x + .2, 7.7, 1.8], [x + .8, 8.3, 14.2], "wood")]
for y in [1.3, 13.9]:
    for angle in [-45, 0, 45]:
        wheel.append(box([3, y, 7.1], [13, y + .8, 8.9], "wood", angle))
for z in [1.3, 13.9]:
    wheel.append(box([3, 7.1, z], [13, 8.9, z + .8], "wood"))
base = {"parent": "minecraft:block/block", "textures": textures}
write(ASSETS / "models/block/pigmee_running_wheel.json", dict(base, elements=stand))
write(ASSETS / "models/block/running_wheel/wheel.json", dict(base, elements=wheel))
write(ASSETS / "models/item/pigmee_running_wheel.json", dict(base, elements=stand + wheel,
      display={"gui": {"rotation": [25, 135, 0], "translation": [0, 0, 0], "scale": [.65, .65, .65]},
               "ground": {"translation": [0, 3, 0], "scale": [.25, .25, .25]},
               "fixed": {"rotation": [0, 90, 0], "scale": [.5, .5, .5]}}))
write(ASSETS / "blockstates/pigmee_running_wheel.json", {"variants": {
    "facing=" + face: {"model": "pigmeecraft:block/pigmee_running_wheel", "y": angle}
    for face, angle in [("north", 0), ("east", 90), ("south", 180), ("west", 270)]}})

pigmee = json.loads((ASSETS / "models/block/pigmee_fumo.json").read_text())
parts = {"pigmee_body": [e for e in pigmee["elements"] if e.get("name") != "leg"]}
parts.update({f"pigmee_leg_{i}": [leg] for i, leg in enumerate(e for e in pigmee["elements"] if e.get("name") == "leg")})
for name, elements in parts.items():
    part = copy.deepcopy(pigmee)
    part["elements"] = elements
    part.pop("display", None)
    write(ASSETS / f"models/block/running_wheel/{name}.json", part)

write(ROOT / "data/pigmeecraft/recipe/pigmee_running_wheel.json", {
    "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "create"}],
    "type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["PPP", "S S", "ILI"],
    "key": {"P": {"tag": "minecraft:planks"}, "S": {"item": "create:shaft"},
            "I": {"item": "minecraft:iron_ingot"}, "L": {"item": "create:andesite_alloy"}},
    "result": {"id": "pigmeecraft:pigmee_running_wheel", "count": 1}})
write(ROOT / "data/pigmeecraft/loot_table/blocks/pigmee_running_wheel.json", {
    "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "create"}],
    "type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item",
    "name": "pigmeecraft:pigmee_running_wheel"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
write(ROOT / "data/minecraft/tags/block/mineable/axe.json", {"replace": False,
    "values": [{"id": "pigmeecraft:pigmee_running_wheel", "required": False}]})
