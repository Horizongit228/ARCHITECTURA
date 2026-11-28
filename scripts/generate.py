"""Generate Minecraft 1.21.1 assets and data from the same catalog used by Java."""
import json, sys, pathlib, shutil
root = pathlib.Path(sys.argv[1])
catalog = json.loads(pathlib.Path("src/main/resources/architectura_catalog.json").read_text(encoding="utf-8"))
if root.exists():
    shutil.rmtree(root)
root.mkdir(parents=True)
def write(path, data):
    p=root/path
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_text(json.dumps(data, ensure_ascii=False, indent=2)+"\n",encoding="utf-8")

en={"itemGroup.architectura.structures":"ARCHITECTURA | Structures","itemGroup.architectura.interiors":"ARCHITECTURA | Interiors",
"item.architectura.architect_hammer":"Architect's Hammer","item.architectura.material_brush":"Material Brush",
"message.architectura.creative_only":"Material brush requires Creative mode",
"message.architectura.choose_material":"Hold a supported building material in your offhand"}
ru={"itemGroup.architectura.structures":"ARCHITECTURA | Конструкции","itemGroup.architectura.interiors":"ARCHITECTURA | Интерьер",
"item.architectura.architect_hammer":"Молоток архитектора","item.architectura.material_brush":"Кисть материалов",
"message.architectura.creative_only":"Кисть материалов работает в творческом режиме",
"message.architectura.choose_material":"Возьми поддерживаемый материал во вторую руку"}
tags={"wood":[],"stone":[]}
assert len({m["id"] for m in catalog["materials"]})==len(catalog["materials"])
assert len({s["id"] for s in catalog["shapes"]})==len(catalog["shapes"])
faces={d:{"texture":"#all"} for d in ("north","south","west","east","up","down")}
for s in catalog["shapes"]:
    for b in s["boxes"]:
        assert len(b)==6 and all(0<=b[i]<b[i+3]<=16 for i in range(3)), (s,b)
for m in catalog["materials"]:
    for s in catalog["shapes"]:
        n=m["id"]+"_"+s["id"]
        rid="architectura:"+n
        model="architectura:block/"+n
        write("assets/architectura/blockstates/"+n+".json",{"variants":{"facing="+f:{"model":model,"y":r} if r else {"model":model} for f,r in (("north",0),("east",90),("south",180),("west",270))}})
        write("assets/architectura/models/block/"+n+".json",{"parent":"minecraft:block/block","textures":{"all":"minecraft:block/"+m["texture"],"particle":"minecraft:block/"+m["texture"]},"elements":[{"from":b[:3],"to":b[3:],"faces":faces} for b in s["boxes"]]})
        write("assets/architectura/models/item/"+n+".json",{"parent":model})
        write("data/architectura/recipe/"+n+".json",{"type":"minecraft:stonecutting","ingredient":{"item":"minecraft:"+m["id"]},"result":{"id":rid,"count":1}})
        write("data/architectura/loot_table/blocks/"+n+".json",{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":rid}],"conditions":[{"condition":"minecraft:survives_explosion"}]}]})
        tags["wood" if m["wood"] else "stone"].append(rid)
        en["block.architectura."+n]=m["en"]+" "+s["en"]
        ru["block.architectura."+n]=s["ru"]+" — "+m["ru"]
for path,values in (("mineable/axe",tags["wood"]),("mineable/pickaxe",tags["stone"]),("needs_stone_tool",[])):
    if values:
        write("data/minecraft/tags/block/"+path+".json",{"replace":False,"values":values})
for name,texture,pattern,key in [
    ("architect_hammer","iron_pickaxe",["III"," IS"," S "],{"I":{"item":"minecraft:iron_ingot"},"S":{"item":"minecraft:stick"}}),
    ("material_brush","brush",[" F ","ICI"," S "],{"F":{"item":"minecraft:feather"},"C":{"item":"minecraft:copper_ingot"},"S":{"item":"minecraft:stick"},"I":{"item":"minecraft:iron_ingot"}})]:
    write("assets/architectura/models/item/"+name+".json",{"parent":"minecraft:item/generated","textures":{"layer0":"minecraft:item/"+texture}})
    write("data/architectura/recipe/"+name+".json",{"type":"minecraft:crafting_shaped","pattern":pattern,"key":key,"result":{"id":"architectura:"+name,"count":1}})
write("assets/architectura/lang/en_us.json",en)
write("assets/architectura/lang/ru_ru.json",ru)
print(f"Generated {len(catalog['materials'])*len(catalog['shapes'])} architectural blocks and associated resources")
