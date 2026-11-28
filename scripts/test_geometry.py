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
for sid in ("railing","lattice","window_frame","cross_window"):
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
    assert len(variants)==38
    # A rise from west to east reaches both endpoints and has a positive
    # height gradient. Verify both diagonal plan orientations.
    ramp=occupied(variants["18"])
    assert max(y for x,y,z in ramp if x==15)>max(y for x,y,z in ramp if x==0)
    for k in ("34","35"):
        cells=occupied(variants[k])
        assert any(x==0 for x,y,z in cells) and any(x==15 for x,y,z in cells)
print("Spatial join regression tests passed")
