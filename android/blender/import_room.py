"""Import the exported project.json into Blender, including hidden surfaces.

blender --background --python import_room.py -- project.json room.blend
Or run this script from Blender's Scripting workspace after setting arguments.
"""
import json
import sys
from pathlib import Path


def import_room(source, destination):
    import bpy

    data = json.loads(Path(source).read_text(encoding="utf-8"))
    if data.get("schemaVersion") != 1 or data.get("units") != "metres":
        raise ValueError("Unsupported room project")
    collection = bpy.data.collections.new("Room Scan")
    bpy.context.scene.collection.children.link(collection)
    bpy.context.scene.unit_settings.system = "METRIC"
    bpy.context.scene.unit_settings.scale_length = 1.0
    for index, surface in enumerate(data["surfaces"]):
        raw = surface["vertices"]
        if len(raw) < 9 or len(raw) % 3:
            raise ValueError("Invalid surface polygon")
        # Rotate ARCore's Y-up basis into Blender's Z-up basis.
        vertices = [(raw[i], -raw[i + 2], raw[i + 1]) for i in range(0, len(raw), 3)]
        mesh = bpy.data.meshes.new(f"surface_{index}")
        mesh.from_pydata(vertices, [], [tuple(range(len(vertices)))])
        mesh.update()
        obj = bpy.data.objects.new(f"{surface['kind']} {surface['id']}", mesh)
        collection.objects.link(obj)
        color = surface["color"] & 0xFFFFFF
        rgb = [((color >> shift) & 255) / 255 for shift in (16, 8, 0)]
        # Android palette is sRGB; Blender shader colours are linear.
        linear = [c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4 for c in rgb]
        material = bpy.data.materials.new(f"Room surface {index}")
        material.diffuse_color = (*linear, 1)
        material.use_nodes = True
        material.node_tree.nodes.get("Principled BSDF").inputs["Base Color"].default_value = (*linear, 1)
        obj.data.materials.append(material)
        obj.hide_set(surface["hidden"])
        obj.hide_render = surface["hidden"]
        obj["source"] = data.get("source", "Room Scan estimated geometry")
    bpy.context.scene["room_scan_partial"] = data["partial"]
    bpy.ops.wm.save_as_mainfile(filepath=str(Path(destination).resolve()))


if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    if len(args) != 2:
        raise SystemExit("Pass -- project.json output.blend")
    import_room(*args)
