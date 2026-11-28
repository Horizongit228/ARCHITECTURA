"""Generate Minecraft 1.21.1 assets and data from the same catalog used by Java."""
import json, sys, pathlib, shutil, hashlib, struct, zlib, math, re
from join_geometry import variants_for, surface_elements, ROOF_KINDS, SPATIAL_COUNT, window_frame_boxes, window_glass_boxes
from functools import lru_cache
root = pathlib.Path(sys.argv[1])
catalog = json.loads(pathlib.Path("src/main/resources/architectura_catalog.json").read_text(encoding="utf-8"))
if root.exists():
    shutil.rmtree(root)
root.mkdir(parents=True)
shared=set()
model_aliases={}
material_models={}
def compact(data):
    return json.dumps(data,ensure_ascii=False,separators=(",",":"),sort_keys=True)
def write(path, data):
    # Vanilla model inheritance: geometry and lighting are independent of
    # material. Store each exact geometry once; child models bind textures.
    if path.startswith("assets/architectura/models/block/") and "elements" in data and data["elements"] and "textures" in data:
        template={k:v for k,v in data.items() if k!="textures"}
        digest=hashlib.sha256(compact(template).encode("utf-8")).hexdigest()[:24]
        if digest not in shared:
            shared.add(digest)
            write("assets/architectura/models/block/shared/"+digest+".json",template)
        data={"parent":"architectura:block/shared/"+digest,"textures":data["textures"]}
        # Keep public base/item model paths. Internal state variants can
        # point directly at a canonical material/geometry combination.
        ref="architectura:"+path.removeprefix("assets/architectura/models/").removesuffix(".json")
        key=compact(data)
        name=path.rsplit("/",1)[1]
        is_variant=bool(re.search(r"(?:_auto_(?:[0-9]+|(?:inner|outer)_(?:left|right)|straight)|_join_[0-9]+|_window_[0-9]+|_ns)\.json$",name))
        if is_variant:
            canonical=material_models.get(key)
            if canonical is None:
                digest=hashlib.sha256(key.encode("utf-8")).hexdigest()[:24]
                canonical="architectura:block/v/"+digest
                material_models[key]=canonical
                variant_path="assets/architectura/models/block/v/"+digest+".json"
                q=root/variant_path
                q.parent.mkdir(parents=True,exist_ok=True)
                q.write_text(key,encoding="utf-8")
            model_aliases[ref]=canonical
            return
        material_models.setdefault(key,ref)
    if path.startswith("assets/architectura/blockstates/") and "variants" in data:
        data={"variants":{k:{**v,"model":model_aliases.get(v["model"],v["model"])} for k,v in data["variants"].items()}}
    p=root/path
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_text(compact(data),encoding="utf-8")

def glass_texture():
    # Seamless clear glazing: no baked border on each block.
    def chunk(name,data):
        return struct.pack(">I",len(data))+name+data+struct.pack(">I",zlib.crc32(name+data)&0xffffffff)
    rows=[]
    for y in range(16):
        row=bytearray([0])
        for x in range(16):
            mark=(x,y) in ((3,3),(4,2),(11,11),(12,10))
            row.extend((185,221,233,255) if mark else (0,0,0,0))
        rows.append(bytes(row))
    p=root/"assets/architectura/textures/block/clear_glass.png"
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",16,16,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(b"".join(rows),9))+chunk(b"IEND",b""))
glass_texture()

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
DIRECTIONS = ("north", "east", "south", "west")
def wall_boxes(width, height, mask, facing):
    a,b=8-width//2,8+width//2
    if mask==0:
        return [[a,0,0,b,height,16]] if facing in ("east","west") else [[0,0,a,16,height,b]]
    if mask in (1,4,5):return [[a,0,0,b,height,16]]
    if mask in (2,8,10):return [[0,0,a,16,height,b]]
    center=[[a,0,a,b,height,b]]
    arms=[[a,0,0,b,height,a],[b,0,a,16,height,b],[a,0,b,b,height,16],[0,0,a,a,height,b]]
    return center+[arm for i,arm in enumerate(arms) if mask & (1<<i)]
@lru_cache(maxsize=None)
def mesh(key):
    return surface_elements(key)
def model_data(material, boxes):
    tex="minecraft:block/"+material["texture"]
    return {"parent":"minecraft:block/block","textures":{"all":tex,"particle":tex},"elements":mesh(tuple(tuple(b) for b in boxes))}
def rotated_elements(element):
    # Tile in local model space at 16 texels per block unit. Split only
    # along the long axis, suppress internal end caps, preserve rotation.
    a=element["from"]; b=element["to"]
    lengths=[b[i]-a[i] for i in range(3)]
    axis=max(range(3),key=lambda i:lengths[i])
    cuts=[a[axis]]
    while cuts[-1]+16<b[axis]-1e-8:cuts.append(cuts[-1]+16)
    cuts.append(b[axis])
    result=[]
    ends=(("west","east"),("down","up"),("north","south"))[axis]
    for i in range(len(cuts)-1):
        lo=list(a);hi=list(b);lo[axis]=cuts[i];hi[axis]=cuts[i+1]
        x,y,z=[hi[j]-lo[j] for j in range(3)]
        uv={"up":[0,0,x,z],"down":[0,0,x,z],"north":[0,0,x,y],"south":[0,0,x,y],"west":[0,0,z,y],"east":[0,0,z,y]}
        face_data={d:{"texture":"#all","uv":[round(min(16,v),6) for v in uv[d]]} for d in faces}
        if i:face_data.pop(ends[0],None)
        if i<len(cuts)-2:face_data.pop(ends[1],None)
        result.append({"from":lo,"to":hi,"rotation":element["rotation"],"shade":False,"faces":face_data})
    return result

def smooth_model(material,s):
    data=model_data(material,s["boxes"])
    data["ambientocclusion"]=False
    data["elements"]=rotated_elements(s["smooth"])
    return data

def window_model(material,s,mode):
    mask=mode&15; outline=mode<16
    frame=window_frame_boxes(s,mask,outline)
    glass=window_glass_boxes(s,mask,outline)
    data={"parent":"minecraft:block/block","textures":{"all":"minecraft:block/"+material["texture"],"particle":"minecraft:block/"+material["texture"],"glass":"architectura:block/clear_glass"},"ambientocclusion":False,"elements":[]}
    if frame:data["elements"].extend(surface_elements(frame))
    if glass:
        for element in surface_elements(glass):
            # Only the pane's front/back faces: no opaque seam at joins.
            pane={k:{**v,"texture":"#glass"} for k,v in element["faces"].items() if k in ("north","south")}
            if pane:data["elements"].append({**element,"shade":False,"faces":pane})
    return data
def partial_light(data):
    # Disable cube-based directional darkening on non-cubic meshes.
    # This preserves actual world sky/block light; it is not emissive.
    data["ambientocclusion"]=False
    data["elements"]=[{**e,"shade":False,"faces":{d:{k:v for k,v in face.items() if k!="cullface"} for d,face in e["faces"].items()}} for e in data["elements"]]
    return data

def diagonal_joint_elements(s,mask):
    # All four diagonal directions are perpendicular in the same rotated
    # local frame. Mesh the central hub and each arm without internal caps
    # or overlapping top faces. No voxel staircase on visible surfaces.
    from join_geometry import diagonal_rectangles
    y0=min(b[1] for b in s["boxes"]);y1=max(b[4] for b in s["boxes"])
    rects=diagonal_rectangles(s["diagonalWidth"],mask)
    sides=("east","south","west","north")
    opposite=("west","north","east","south")
    indices=[i for i in range(4) if mask&(1<<i)]
    out=[]
    for k,(x,z,X,Z) in enumerate(rects):
        elements=rotated_elements({"from":[x,y0,z],"to":[X,y1,Z],
            "rotation":{"origin":[8,8,8],"axis":"y","angle":45,"rescale":False}})
        assert len(elements)==1
        e=elements[0]
        if k==0:
            for i in indices:e["faces"].pop(sides[i],None)
        else:e["faces"].pop(opposite[indices[k-1]],None)
        out.append(e)
    return out

def spatial_model(material,s,mode,boxes):
    data=model_data(material,boxes)
    family=s.get("spatialFamily")
    diag=mode in (34,35) or (mode==0 and s.get("diagonalDefault"))
    if mode>=38 and family=="diagonal":
        from join_geometry import DIAGONAL_JUNCTIONS
        data["elements"]=diagonal_joint_elements(s,DIAGONAL_JUNCTIONS[mode-38])
    elif diag and family in ("diagonal","beam"):
        import math
        width=s.get("diagonalWidth",4)
        y0=min(b[1] for b in s["boxes"]);y1=max(b[4] for b in s["boxes"])
        if family=="beam":y0,y1=6,10
        length=16*math.sqrt(2)
        data["ambientocclusion"]=False
        data["elements"]=rotated_elements({"from":[8-length/2,y0,8-width/2],"to":[8+length/2,y1,8+width/2],
            "rotation":{"origin":[8,8,8],"axis":"y","angle":-45 if mode==35 else 45,"rescale":False}})
    return partial_light(data)
join_data={s["id"]:variants_for(s) for s in catalog["shapes"] if s.get("joinProfile")}
write("architectura_joins.json",join_data)
for m in catalog["materials"]:
    for s in catalog["shapes"]:
        n=m["id"]+"_"+s["id"]
        rid="architectura:"+n
        model="architectura:block/"+n
        if s.get("connectionWidth"):
            w,h=s["connectionWidth"],s["connectionHeight"]
            assert w in (2,4,6,8) and 0<h<=16
            variants={}
            write("assets/architectura/models/block/"+n+".json",model_data(m,wall_boxes(w,h,0,"north")))
            write("assets/architectura/models/block/"+n+"_ns.json",model_data(m,wall_boxes(w,h,0,"east")))
            for mask in range(1,16):
                write("assets/architectura/models/block/"+n+"_join_"+str(mask)+".json",model_data(m,wall_boxes(w,h,mask,"north")))
            for facing in DIRECTIONS:
                for mask in range(16):
                    key="facing="+facing+","+",".join(d+"="+str(bool(mask & (1<<i))).lower() for i,d in enumerate(DIRECTIONS))
                    target=model+("_join_"+str(mask) if mask else "_ns" if facing in ("east","west") else "")
                    variants[key]={"model":target}
            assert len(variants)==64
        elif s.get("joinProfile")=="window":
            variants={}
            default=0 if s["id"]=="window_frame" else 16
            for mode in range(17):
                suffix="" if mode==default else "_window_"+str(mode)
                write("assets/architectura/models/block/"+n+suffix+".json",window_model(m,s,mode))
                for turn,f in enumerate(DIRECTIONS):
                    variants["facing="+f+",window="+str(mode)]={"model":model+suffix,**({"y":turn*90} if turn else {})}
        elif s.get("joinProfile"):
            profile=s["joinProfile"]
            variants={}
            geo=join_data[s["id"]]
            default="straight" if profile=="roof" else "0"
            suffixes={}
            signatures={}
            for variant,boxes in geo.items():
                signature=("spatial",variant) if profile=="spatial" and (variant in ("34","35") or (s.get("spatialFamily")=="diagonal" and int(variant)>=38) or (variant=="0" and s.get("diagonalDefault"))) else ("smooth",) if variant==default and "smooth" in s else tuple(tuple(b) for b in boxes)
                if signature in signatures:
                    suffixes[variant]=signatures[signature]
                    continue
                suffix="" if variant==default else "_auto_"+variant
                suffixes[variant]=signatures[signature]=suffix
                data=spatial_model(m,s,int(variant),boxes) if profile=="spatial" else smooth_model(m,s) if variant==default and "smooth" in s else model_data(m,boxes)
                if profile=="roof" or s["id"].startswith(("diagonal_","slope_")):
                    data=partial_light(data)
                write("assets/architectura/models/block/"+n+suffix+".json",data)
            for turn,f in enumerate(DIRECTIONS):
                if profile=="roof":
                    for variant in ROOF_KINDS:
                        suffix=suffixes[variant]
                        variants["facing="+f+",shape="+variant]={"model":model+suffix,**({"y":turn*90} if turn else {})}
                elif profile=="spatial":
                    for mode in range(SPATIAL_COUNT):
                        variants["facing="+f+",link="+str(mode)]={"model":model+suffixes[str(mode)],**({"y":turn*90} if turn else {})}
                else:
                    for mask in range(16):
                        local=((mask>>turn)|(mask<<(4-turn)))&15
                        suffix=suffixes[str(local)]
                        key="facing="+f+","+",".join(d+"="+str(bool(mask & (1<<i))).lower() for i,d in enumerate(DIRECTIONS))
                        variants[key]={"model":model+suffix,**({"y":turn*90} if turn else {})}
        else:
            variants={"facing="+f:{"model":model,"y":r} if r else {"model":model} for f,r in (("north",0),("east",90),("south",180),("west",270))}
            data=model_data(m,s["boxes"])
            if "smooth" in s:
                data=smooth_model(m,s)
            write("assets/architectura/models/block/"+n+".json",data)
        write("assets/architectura/blockstates/"+n+".json",{"variants":variants})
        write("assets/architectura/models/item/"+n+".json",{"parent":model})
        if not s.get("legacy"):write("data/architectura/recipe/"+n+".json",{"type":"minecraft:stonecutting","ingredient":{"item":"minecraft:"+m["id"]},"result":{"id":rid,"count":1}})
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
en.update({"block.architectura.multipart_cell":"Architecture Cell","item.architectura.precision_chisel":"Precision Chisel","message.architectura.part_material":"Hold a fixed architectural block in your offhand (not a smart wall)","message.architectura.part_occupied":"Part slot occupied, cell full or blocked"})
ru.update({"block.architectura.multipart_cell":"Архитектурная клетка","item.architectura.precision_chisel":"Резец точного строительства","message.architectura.part_material":"Возьми обычный архитектурный блок во вторую руку (не умную стену)","message.architectura.part_occupied":"Место занято, клетка заполнена или есть препятствие"})
write("assets/architectura/models/item/precision_chisel.json",{"parent":"minecraft:item/handheld","textures":{"layer0":"minecraft:item/iron_hoe"}})
write("assets/architectura/blockstates/multipart_cell.json",{"variants":{"":{"model":"architectura:block/multipart_cell"}}})
write("assets/architectura/models/block/multipart_cell.json",{"textures":{"particle":"minecraft:block/stone"},"elements":[]})
for name,tex,pattern,keys,english,russian in [
    ("micro_chisel","golden_hoe",["  G"," C ","S  "],{"G":"gold_ingot","C":"copper_ingot","S":"stick"},"Micro Chisel","Микрорезец"),
    ("positioner","compass_16",[" I ","ICI"," I "],{"I":"iron_ingot","C":"copper_ingot"},"Precision Positioner","Позиционер деталей"),
    ("scaler","spyglass",[" A ","ICI"," S "],{"A":"amethyst_shard","I":"iron_ingot","C":"copper_ingot","S":"stick"},"Precision Scaler","Масштабатор деталей")
]:
    en["item.architectura."+name]=english
    ru["item.architectura."+name]=russian
    write("assets/architectura/models/item/"+name+".json",{"parent":"minecraft:item/handheld","textures":{"layer0":"minecraft:item/"+tex}})
en["message.architectura.edit_architecture"]="Aim at an architectural block, or hold one in your offhand"
ru["message.architectura.edit_architecture"]="Наведи на архитектурный блок или возьми его во вторую руку"
en["message.architectura.edit_first"]="First shrink an architectural block with an empty-offhand chisel or Shift + scaler"
ru["message.architectura.edit_first"]="Сначала уменьши блок резцом с пустой второй рукой или Shift + масштабатором"
en["message.architectura.part_size_limit"]="The part is already at its size limit"
ru["message.architectura.part_size_limit"]="Достигнут предел размера детали"
en["message.architectura.part_material"]="Hold an architectural block in your offhand"
ru["message.architectura.part_material"]="Возьми архитектурный блок во вторую руку"
en["message.architectura.transform"]="Position: %s, %s, %s | Size: %s/16"
ru["message.architectura.transform"]="Положение: %s, %s, %s | Размер: %s/16"
en.update({"block.architectura.constructor_block":"Block Constructor","key.architectura.preview":"Toggle placement preview","key.architectura.constructor":"Edit constructor block","category.architectura":"ARCHITECTURA","message.architectura.preview_0":"Preview off","message.architectura.preview_1":"Outline preview","message.architectura.preview_2":"Model preview","message.architectura.constructor_saved":"Construction saved","message.architectura.constructor_blocked":"Shape intersects an entity","screen.architectura.constructor":"ARCHITECTURA | Block Studio","screen.architectura.layer":"Layer %s/16 | Voxels %s","screen.architectura.lower":"Y -","screen.architectura.higher":"Y +","screen.architectura.fill":"Fill","screen.architectura.clear":"Clear","screen.architectura.copy_below":"Copy layer below","screen.architectura.rotate":"Rotate","screen.architectura.mirror":"Mirror","screen.architectura.copy":"Copy","screen.architectura.paste":"Paste","screen.architectura.undo":"Undo","screen.architectura.texture_on":"Offhand texture: on","screen.architectura.texture_off":"Offhand texture: off","screen.architectura.apply":"Apply","screen.architectura.hint":"LMB add | RMB erase"})
ru.update({"block.architectura.constructor_block":"Конструктор блока","key.architectura.preview":"Переключить предпросмотр","key.architectura.constructor":"Редактировать конструктор","category.architectura":"ARCHITECTURA","message.architectura.preview_0":"Предпросмотр выключен","message.architectura.preview_1":"Контурный предпросмотр","message.architectura.preview_2":"Предпросмотр модели","message.architectura.constructor_saved":"Конструкция сохранена","message.architectura.constructor_blocked":"Форма пересекается с сущностью","screen.architectura.constructor":"ARCHITECTURA | Конструктор","screen.architectura.layer":"Слой %s/16 | Вокселей %s","screen.architectura.lower":"Y -","screen.architectura.higher":"Y +","screen.architectura.fill":"Залить","screen.architectura.clear":"Очистить","screen.architectura.copy_below":"Копировать нижний слой","screen.architectura.rotate":"Поворот","screen.architectura.mirror":"Зеркало","screen.architectura.copy":"Копия","screen.architectura.paste":"Вставить","screen.architectura.undo":"Отменить","screen.architectura.texture_on":"Текстура из руки: да","screen.architectura.texture_off":"Текстура из руки: нет","screen.architectura.apply":"Применить","screen.architectura.hint":"ЛКМ добавить | ПКМ убрать"})
write("assets/architectura/blockstates/constructor_block.json",{"variants":{"":{"model":"architectura:block/constructor_block"}}})
write("assets/architectura/models/block/constructor_block.json",{"textures":{"particle":"minecraft:block/stone"},"elements":[]})
write("assets/architectura/models/item/constructor_block.json",{"parent":"minecraft:block/cube_all","textures":{"all":"minecraft:block/chiseled_stone_bricks"}})
for name in ("precision_chisel","micro_chisel","positioner","scaler","architect_hammer","material_brush"):
    en["item.architectura."+name]="Retired tool (inactive)"
    ru["item.architectura."+name]="Устаревший инструмент (неактивен)"
for key in list(en):
    if key.startswith("message.architectura.") and key.split(".")[-1] in ("part_material","part_occupied","edit_architecture","edit_first","part_size_limit","transform","creative_only","choose_material"):
        en.pop(key,None);ru.pop(key,None)
en.update({"block.architectura.positioned_block":"Aligned Architecture","key.architectura.rotate":"Rotate block","key.architectura.align":"Change alignment","message.architectura.rotation_auto":"Rotation: automatic"})
ru.update({"block.architectura.positioned_block":"Смещённая архитектурная деталь","key.architectura.rotate":"Повернуть блок","key.architectura.align":"Изменить положение","message.architectura.rotation_auto":"Поворот: автоматически"})
for i,(english,russian) in enumerate(zip(("North","East","South","West"),("Север","Восток","Юг","Запад"))):
    en["message.architectura.rotation_"+str(i)]="Rotation: "+english
    ru["message.architectura.rotation_"+str(i)]="Поворот: "+russian
for i,(english,russian) in enumerate(zip(("Auto","Center","North edge","East edge","South edge","West edge"),("Автоматически","Центр","Северный край","Восточный край","Южный край","Западный край"))):
    en["message.architectura.align_"+str(i)]="Alignment: "+english
    ru["message.architectura.align_"+str(i)]="Положение: "+russian
write("assets/architectura/blockstates/positioned_block.json",{"variants":{"":{"model":"architectura:block/positioned_block"}}})
write("assets/architectura/models/block/positioned_block.json",{"textures":{"particle":"minecraft:block/stone"},"elements":[]})
en.update({"screen.architectura.universal":"ARCHITECTURA | Studio 2.0","screen.architectura.studio_width":"Width: %s/16","screen.architectura.studio_height":"Height: %s/16","screen.architectura.studio_depth":"Depth: %s/16","screen.architectura.studio_style":"Style %s","screen.architectura.studio_join_on":"Auto join: on","screen.architectura.studio_join_off":"Auto join: off","screen.architectura.studio_export":"Copy code","screen.architectura.studio_import":"Paste code","screen.architectura.studio_voxels":"Voxel editor","screen.architectura.form_wall":"Wall","screen.architectura.form_slab":"Slab","screen.architectura.form_beam":"Beam","screen.architectura.form_column":"Column","screen.architectura.form_border":"Border","screen.architectura.form_window":"Window","screen.architectura.form_rail":"Railing","screen.architectura.form_roof":"Roof","screen.architectura.form_arch":"Arch","screen.architectura.form_cornice":"Cornice","screen.architectura.form_curve":"Curved wall","screen.architectura.form_dome":"Dome","screen.architectura.form_vault":"Vault","screen.architectura.studio_align_0":"Align: Native","screen.architectura.studio_align_1":"Align: North","screen.architectura.studio_align_2":"Align: East","screen.architectura.studio_align_3":"Align: South","screen.architectura.studio_align_4":"Align: West","screen.architectura.studio_align_5":"Align: Bottom","screen.architectura.studio_align_6":"Align: Top","screen.architectura.studio_glass_0":"Glass: Clear","screen.architectura.studio_glass_1":"Glass: Blue","screen.architectura.studio_glass_2":"Glass: Red","screen.architectura.studio_glass_3":"Glass: Green","screen.architectura.studio_glass_4":"Glass: Yellow"})
ru.update({"screen.architectura.universal":"ARCHITECTURA | Студия 2.0","screen.architectura.studio_width":"Ширина: %s/16","screen.architectura.studio_height":"Высота: %s/16","screen.architectura.studio_depth":"Глубина: %s/16","screen.architectura.studio_style":"Вид %s","screen.architectura.studio_join_on":"Автостыки: вкл.","screen.architectura.studio_join_off":"Автостыки: выкл.","screen.architectura.studio_export":"Копия кода","screen.architectura.studio_import":"Вставить код","screen.architectura.studio_voxels":"Воксельный редактор","screen.architectura.form_wall":"Стена","screen.architectura.form_slab":"Плита","screen.architectura.form_beam":"Балка","screen.architectura.form_column":"Колонна","screen.architectura.form_border":"Бордюр","screen.architectura.form_window":"Окно","screen.architectura.form_rail":"Перила","screen.architectura.form_roof":"Крыша","screen.architectura.form_arch":"Арка","screen.architectura.form_cornice":"Карниз","screen.architectura.form_curve":"Изогнутая стена","screen.architectura.form_dome":"Купол","screen.architectura.form_vault":"Свод","screen.architectura.studio_align_0":"Положение: Исходное","screen.architectura.studio_align_1":"Положение: Север","screen.architectura.studio_align_2":"Положение: Восток","screen.architectura.studio_align_3":"Положение: Юг","screen.architectura.studio_align_4":"Положение: Запад","screen.architectura.studio_align_5":"Положение: Низ","screen.architectura.studio_align_6":"Положение: Верх","screen.architectura.studio_glass_0":"Стекло: Прозрачное","screen.architectura.studio_glass_1":"Стекло: Синее","screen.architectura.studio_glass_2":"Стекло: Красное","screen.architectura.studio_glass_3":"Стекло: Зелёное","screen.architectura.studio_glass_4":"Стекло: Жёлтое"})
en["block.architectura.constructor_block"]="Universal Architecture Block"
ru["block.architectura.constructor_block"]="Универсальный архитектурный блок"
en.update({"key.architectura.blueprint_copy":"Mark blueprint corners","key.architectura.blueprint_paste":"Paste construction","message.architectura.blueprint_first":"First corner marked. Press B at the second corner.","message.architectura.blueprint_large":"Max. 8 blocks per axis and 64 universal cells","message.architectura.blueprint_blocked":"Area is occupied, unloaded, or protected","message.architectura.blueprint_empty":"No universal cells in clipboard or selection","message.architectura.blueprint_copied":"Copied %s universal cells","message.architectura.blueprint_pasted":"Pasted %s universal cells"})
ru.update({"key.architectura.blueprint_copy":"Выбрать углы чертежа","key.architectura.blueprint_paste":"Вставить конструкцию","message.architectura.blueprint_first":"Первый угол выбран. Нажми B на втором углу.","message.architectura.blueprint_large":"До 8 блоков по каждой оси и 64 универсальных клеток","message.architectura.blueprint_blocked":"Область занята, не загружена или защищена","message.architectura.blueprint_empty":"Нет универсальных клеток в выборе или буфере","message.architectura.blueprint_copied":"Скопировано клеток: %s","message.architectura.blueprint_pasted":"Вставлено клеток: %s"})
en.update({"item.architectura.architect_tablet":"Architect's Tablet","screen.architectura.tablet_title":"ARCHITECTURA | Architect's Tablet","screen.architectura.tablet_search":"Search material","screen.architectura.tablet_project":"Project %s / 6","screen.architectura.tablet_save":"Save & build","screen.architectura.form_stair":"Stair","screen.architectura.form_gutter":"Gutter","screen.architectura.form_buttress":"Buttress","screen.architectura.form_lattice":"Lattice","screen.architectura.form_arch_ring":"Arch ring"})
ru.update({"item.architectura.architect_tablet":"Планшет архитектора","screen.architectura.tablet_title":"ARCHITECTURA | Планшет архитектора","screen.architectura.tablet_search":"Поиск материала","screen.architectura.tablet_project":"Проект %s / 6","screen.architectura.tablet_save":"Сохранить и строить","screen.architectura.form_stair":"Ступень","screen.architectura.form_gutter":"Водосточный жёлоб","screen.architectura.form_buttress":"Контрфорс","screen.architectura.form_lattice":"Решётка","screen.architectura.form_arch_ring":"Сегмент арки"})
en.update({"screen.architectura.tablet_view_0":"View: top","screen.architectura.tablet_view_1":"View: front","screen.architectura.tablet_view_2":"View: side","screen.architectura.tablet_summary":"Geometry | voxels"})
ru.update({"screen.architectura.tablet_view_0":"Вид сверху","screen.architectura.tablet_view_1":"Вид спереди","screen.architectura.tablet_view_2":"Вид сбоку","screen.architectura.tablet_summary":"Геометрия | воксели"})
frames=json.loads(pathlib.Path("src/main/resources/architectura_frames.json").read_text(encoding="utf-8"))
en["itemGroup.architectura.frames"]="ARCHITECTURA | Frames"
ru["itemGroup.architectura.frames"]="ARCHITECTURA | Каркасы"
en["itemGroup.architectura.structures"]="ARCHITECTURA | Archive: structures"
ru["itemGroup.architectura.structures"]="ARCHITECTURA | Архив: конструкции"
en["itemGroup.architectura.interiors"]="ARCHITECTURA | Archive: interiors"
ru["itemGroup.architectura.interiors"]="ARCHITECTURA | Архив: интерьер"
en["item.architectura.architect_tablet"]="Retired tablet (inactive)"
ru["item.architectura.architect_tablet"]="Устаревший планшет (неактивен)"
write("assets/architectura/models/item/architect_tablet.json",{"parent":"minecraft:item/generated","textures":{"layer0":"minecraft:item/paper"}})
# Original unpainted frame material: light wooden lattice and bronze joints.
def frame_surface():
    def chunk(name,data):return struct.pack(">I",len(data))+name+data+struct.pack(">I",zlib.crc32(name+data)&0xffffffff)
    rows=[]
    for y in range(16):
        row=bytearray([0])
        for x in range(16):
            wood=(169,129,78)
            grain=((x*7+y*11+x*y*3)%17)-8
            col=tuple(max(0,min(255,c+grain)) for c in wood)
            if x%8 in (0,1) or y%8 in (0,1):col=(104,77,49)
            elif x%8 in (2,7) or y%8 in (2,7):col=(205,166,107)
            if x%8==1 and y%8==1:col=(225,187,115)
            row.extend((*col,255))
        rows.append(bytes(row))
    p=root/"assets/architectura/textures/block/frame_surface.png";p.parent.mkdir(parents=True,exist_ok=True)
    p.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",16,16,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(b"".join(rows),9))+chunk(b"IEND",b""))
frame_surface()
for frame in frames:
    name="frame_"+frame["id"]
    en["item.architectura."+name]="Frame: "+frame["en"]
    ru["item.architectura."+name]="Каркас: "+frame["ru"]
    write("assets/architectura/models/item/"+name+".json",{"parent":"architectura:block/oak_planks_"+frame["model"],"textures":{"all":"architectura:block/frame_surface","particle":"architectura:block/frame_surface"}})
    if frame["id"]=="wall":
        write("data/architectura/recipe/"+name+".json",{"type":"minecraft:crafting_shaped","pattern":["SSS","S S","SSS"],"key":{"S":{"item":"minecraft:stick"}},"result":{"id":"architectura:"+name,"count":8}})
    else:
        write("data/architectura/recipe/"+name+".json",{"type":"minecraft:stonecutting","ingredient":{"item":"architectura:frame_wall"},"result":{"id":"architectura:"+name,"count":1}})
write("assets/architectura/lang/en_us.json",en)
write("assets/architectura/lang/ru_ru.json",ru)
print(f"Generated {len(catalog['materials'])*len(catalog['shapes'])} architectural blocks using {len(shared)} shared meshes")
