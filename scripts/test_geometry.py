import json
from pathlib import Path
from join_geometry import occupied, rotate, variants_for, surface_elements
catalog=json.loads(Path("src/main/resources/architectura_catalog.json").read_text())
shapes={s["id"]:s for s in catalog["shapes"]}
for s in shapes.values():
    for k,boxes in variants_for(s).items():
        assert boxes, (s["id"],k)
        assert all(0<=b[i]<b[i+3]<=(24 if i==1 and s.get("joinProfile")=="spatial" else 16) for b in boxes for i in range(3)), (s["id"],k)
        cells=occupied(boxes)
        for e in surface_elements(boxes):
            assert all(0<=u<=16 for face in e["faces"].values() for u in face["uv"])
        if s.get("joinProfile")=="line":
            base=occupied(s["boxes"])
            if k in ("0","2","8","10"):assert cells==base,(s["id"],k)
            if k in ("1","4","5"):assert cells==occupied([rotate(b,1) for b in s["boxes"]]),(s["id"],k)
for sid in ("diagonal_wall","diagonal_panel"):
    g=variants_for(shapes[sid])
    cells=occupied(g["0"])
    assert (0,0,15) in cells and (15,0,0) in cells
    assert occupied(g["1"])==occupied(g["4"])==occupied(g["5"])
    assert occupied(g["2"])==occupied(g["8"])==occupied(g["10"])
for sid in ("railing","lattice"):
    g=variants_for(shapes[sid])
    for mask in (3,6,9,12,7,11,13,14,15):
        cells=occupied(g[str(mask)])
        # Each requested direction must reach its boundary.
        for bit,axis,val in ((1,2,0),(2,0,15),(4,2,15),(8,0,0)):
            if mask&bit:assert any(p[axis]==val for p in cells),(sid,mask,bit)
assert "arch_center" in shapes
print("Geometry regression checks passed:",len(shapes),"forms")

for sid in ("railing","double_railing","beam","beam_thick","diagonal_beam","diagonal_brace"):
    variants=variants_for(shapes[sid])
    assert len(variants)==47
    # A rise from west to east reaches both endpoints and has a positive
    # height gradient. Verify both diagonal plan orientations.
    ramp=occupied(variants["18"])
    assert max(y for x,y,z in ramp if x==15)>max(y for x,y,z in ramp if x==0)
    for k in ("34","35"):
        cells=occupied(variants[k])
        assert any(x==0 for x,y,z in cells) and any(x==15 for x,y,z in cells)
print("Spatial join regression tests passed")

from join_geometry import window_frame_boxes, window_glass_boxes
for sid in ("window_frame","cross_window","window_tall","window_triple"):
    s=shapes[sid]
    for mask in range(16):
        frame=occupied(window_frame_boxes(s,mask,True))
        glass=occupied(window_glass_boxes(s,mask,True))
        assert not frame&glass
        assert {(x,y) for x,y,z in frame|glass}=={(x,y) for x in range(16) for y in range(16)}
        for bit,point in ((1,(0,8,8)),(2,(15,8,8)),(4,(8,0,8)),(8,(8,15,8))):
            assert (point in frame)==(not bool(mask&bit)), (sid,mask,bit)
    assert not window_frame_boxes(s,15,True)
    assert window_frame_boxes(s,0,False)==s["boxes"]
import math
for sid in ("slope_45","slope_reverse","slope_22","slope_22_reverse"):
    e=shapes[sid]["smooth"]
    length=e["to"][2]-e["from"][2]
    assert abs(length*math.cos(math.radians(e["rotation"]["angle"]))-16)<1e-7
print("Glazing and slope geometry regression checks passed")

from join_geometry import DIAGONAL_JUNCTIONS, gutter_boxes
for mask in (3,6,9,12,7,11,13,14,15):
    cells=occupied(gutter_boxes(mask))
    assert (8,0,8) in cells and (8,2,8) not in cells,(mask,"closed channel")
    for bit,axis,val in ((1,2,0),(2,0,15),(4,2,15),(8,0,0)):
        if mask&bit:
            edge={(p[0 if axis==2 else 2],p[1]) for p in cells if p[axis]==val}
            expected={(w,y) for w in range(4,12) for y in range(2)}
            expected|={(w,y) for w in (4,5,10,11) for y in range(2,5)}
            assert edge==expected,(mask,bit,edge^expected)
for sid in ("diagonal_wall","diagonal_panel","diagonal_border"):
    variants=variants_for(shapes[sid])
    for i,mask in enumerate(DIAGONAL_JUNCTIONS):
        cells=occupied(variants[str(38+i)])
        for j,(x,z) in enumerate(((15,0),(15,15),(0,15),(0,0))):
            assert ((x,0,z) in cells)==bool(mask&(1<<j)),(sid,mask,j)
print("Gutter and diagonal junction regression checks passed")

for s in shapes.values():
    if s.get("spatialFamily")=="rail":
        v=variants_for(s)
        assert occupied(v["2"])==occupied(v["8"])==occupied(v["10"])==occupied(s["boxes"]),s["id"]
print("Straight railing style preservation passed")

from join_geometry import diagonal_rectangles, diagonal_band
assert shapes["merlon"]["legacy"] and shapes["stair_open"]["legacy"]
border=shapes["stone_border"]["boxes"][0]
diag=shapes["diagonal_border"]
assert diag["diagonalWidth"]==border[5]-border[2]==6
assert max(b[4] for b in diag["boxes"])==border[4]==4
for s in (shapes["diagonal_wall"],shapes["diagonal_panel"],diag):
    width=s["diagonalWidth"]; y0=min(b[1] for b in s["boxes"]);y1=max(b[4] for b in s["boxes"])
    assert occupied(s["boxes"])==occupied(diagonal_band(width,y0,y1))
    for mask in DIAGONAL_JUNCTIONS:
        rects=diagonal_rectangles(width,mask)
        assert len(rects)==1+mask.bit_count()
        for i,(a,b,A,B) in enumerate(rects):
            assert A>a and B>b
            for c,d,C,D in rects[i+1:]:
                assert min(A,C)<=max(a,c)+1e-8 or min(B,D)<=max(b,d)+1e-8
        area=sum((A-a)*(B-b) for a,b,A,B in rects)
        assert abs(area-(width**2+mask.bit_count()*width*(8*math.sqrt(2)-width/2)))<1e-7
print("Smooth diagonal junction and matching border tests passed")

# Catalog cleanup: preserve retired shapes while suppressing their recipes and creative entries.
retired=["wall_screen","wall_half","brace_long","corner","display_plinth","garden_pedestal","floor_molding","picture_rail","arcade_crown","roof_cap","sill_deep","roof_terrace"]
for sid in retired:
    assert shapes[sid].get("legacy") is True,sid
for sid in ("thin_wall","garden_wall","beam","pedestal","skirting","wall_molding","arch_center","roof_ridge","window_sill","low_slab","stone_border"):
    assert not shapes[sid].get("legacy"),sid
print("Catalog retirement checks passed")
