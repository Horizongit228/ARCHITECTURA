"""Canonical join geometry shared by generated models and runtime collision tables."""
from functools import lru_cache

def rotate(box, turns):
    x,y,z,X,Y,Z=box
    for _ in range(turns%4):
        x,z,X,Z=16-Z,x,16-z,X
    return [x,y,z,X,Y,Z]

def occupied(boxes):
    return {(x,y,z) for a,b,c,A,B,C in boxes for x in range(a,A) for y in range(b,B) for z in range(c,C)}

def rectangles(points):
    points=set(points)
    while points:
        a,b=min(points)
        A=a+1
        while (A,b) in points: A+=1
        B=b+1
        while all((u,B) in points for u in range(a,A)): B+=1
        for u in range(a,A):
            for v in range(b,B): points.remove((u,v))
        yield a,b,A,B

def volume_boxes(cells):
    """Disjoint collision boxes; no duplicate volumes."""
    cells=set(cells)
    while cells:
        x,y,z=min(cells); X=x+1; Y=y+1; Z=z+1
        while (X,y,z) in cells: X+=1
        while all((u,Y,z) in cells for u in range(x,X)): Y+=1
        while all((u,v,Z) in cells for u in range(x,X) for v in range(y,Y)): Z+=1
        cells.difference_update((u,v,w) for u in range(x,X) for v in range(y,Y) for w in range(z,Z))
        yield [x,y,z,X,Y,Z]

def surface_elements(boxes):
    """Greedy exterior-face meshing. No hidden or coplanar duplicate quads."""
    cells=occupied(boxes)
    planes={}
    specs=[("west",0,-1),("east",0,1),("down",1,-1),("up",1,1),("north",2,-1),("south",2,1)]
    for p in cells:
        for face,axis,step in specs:
            q=list(p);q[axis]+=step
            if tuple(q) in cells: continue
            axes=[i for i in range(3) if i!=axis]
            plane=p[axis]+(step>0)
            planes.setdefault((face,axis,plane),set()).add((p[axes[0]],p[axes[1]]))
    result=[]
    for (face,axis,plane),points in sorted(planes.items()):
        axes=[i for i in range(3) if i!=axis]
        for a,b,A,B in rectangles(points):
            lo=[0,0,0];hi=[0,0,0];lo[axis]=hi[axis]=plane
            lo[axes[0]]=a;lo[axes[1]]=b;hi[axes[0]]=A;hi[axes[1]]=B
            x,y,z=lo;X,Y,Z=hi
            uv={"down":[x,16-Z,X,16-z],"up":[x,z,X,Z],"north":[16-X,16-Y,16-x,16-y],
                "south":[x,16-Y,X,16-y],"west":[z,16-Y,Z,16-y],"east":[16-Z,16-Y,16-z,16-y]}[face]
            face_data={"texture":"#all","uv":uv}
            if (face in ("west","down","north") and plane==0) or (face in ("east","up","south") and plane==16):
                face_data["cullface"]=face
            result.append({"from":lo,"to":hi,"faces":{face:face_data}})
    assert result
    return result

def line_boxes(shape,mask):
    base=shape["boxes"]
    if mask==0 or mask==10:return base
    if mask==5:return [rotate(b,1) for b in base]
    # One straight continuation keeps the original free end. A perpendicular
    # continuation turns toward the existing facing instead of adding a T.
    if mask in (2,8):return base
    if mask in (1,4):mask|=2
    sid=shape["id"]
    # A centered cross-section is shared by the arms. Preserve vertical
    # features via an explicit central post for frame-like forms.
    boxes=[]
    if sid in ("railing","lattice","window_frame","cross_window"):
        profiles={
          "railing":([[0,12,6,16,15,10]], [7,0,7,9,12,9], [[12,0,7,14,12,9]]),
          "lattice":([[0,3,7,16,5,9],[0,11,7,16,13,9]], [7,0,7,9,16,9], [[12,0,7,14,16,9]]),
          "window_frame":([[0,0,6,16,2,10],[0,14,6,16,16,10]], [7,0,6,9,16,10], [[14,0,6,16,16,10]]),
          "cross_window":([[0,0,6,16,2,10],[0,7,6,16,9,10],[0,14,6,16,16,10]], [7,0,6,9,16,10], [[14,0,6,16,16,10]])
        }
        rails,post,extra=profiles[sid]
        boxes=[post]
        for d in range(4):
            if mask&(1<<d):
                boxes.extend(rotate([8,b[1],b[2],16,b[4],b[5]],d-1) for b in rails)
                boxes.extend(rotate(b,d-1) for b in extra)
        return boxes
    if sid=="bench":
        # Seat and back form a continuous L/T, with a central leg and no
        # duplicated legs at cell boundaries.
        boxes=[[1,7,1,15,10,15],[6,0,6,10,7,10]]
        for d in range(4):
            if not mask&(1<<d):continue
            boxes.append(rotate([8,7,1,16,10,15],d-1))
            # Choose which side of the seat receives the back. At an L,
            # point both backrests toward the same corner so they actually
            # intersect. Keep the usual north-side back for EW runs.
            if d in (1,3):
                back_north=bool(mask&1) or not bool(mask&4)
                rail=[8,10,1 if back_north else 13,16,16,3 if back_north else 15]
                if d==3:rail=[0,rail[1],rail[2],8,rail[4],rail[5]]
                boxes.append(rail)
            else:
                back_east=bool(mask&2) or not bool(mask&8)
                rail=[13 if back_east else 1,10,0 if d==0 else 8,15 if back_east else 3,16,8 if d==0 else 16]
                boxes.append(rail)
        # Bridge the two perpendicular backrest runs across the hub.
        for horizontal,vertical,x,z in [(1,0,13,1),(3,0,1,1),(1,2,13,13),(3,2,1,13)]:
            if mask==(1<<horizontal)|(1<<vertical):
                boxes.append([x,10,z,x+2,16,z+2])
        return boxes
    # Extrude each original cross-section from the center to the selected
    # cell edges. Edge-mounted pieces use the same local side on each arm.
    for d in range(4):
        if mask&(1<<d):
            for b in base:
                a=max(8,b[0])
                if a<b[3]:boxes.append(rotate([a,b[1],b[2],b[3],b[4],b[5]],d-1))
            # If the profile ends short of the center or edge, extend its
            # representative horizontal section so it actually joins.
            for b in base:
                if b[0]==0 and b[3]==16:
                    boxes.append(rotate([8,b[1],b[2],16,b[4],b[5]],d-1))
    # Central hub for offset profiles so perpendicular arms meet.
    for b in base:
        if b[0]==0 and b[3]==16:
            width=b[5]-b[2]
            a=max(0,8-width//2);B=min(16,a+width)
            boxes.append([a,b[1],a,B,b[4],B])
            # Connect offset arm to hub, only in the corner cell.
            for d in range(4):
                if mask&(1<<d):
                    lo=min(a,b[2]);hi=max(B,b[5])
                    boxes.append(rotate([8,b[1],lo,min(16,8+max(2,width)),b[4],hi],d-1))
    return boxes or base

def surface_boxes(shape,mask):
    base=shape["boxes"]
    if shape["id"]=="table":
        # Keep the continuous tabletop; suppress legs at joined edges.
        out=[base[0]]
        for b in base[1:]:
            flags=(1 if b[2]<8 else 4)|(8 if b[0]<8 else 2)
            if not mask&flags:out.append(b)
        if len(out)==1:out.append([6,0,6,10,13,10])
        return out
    if shape["id"]=="cabinet":
        out=[list(b) for b in base]
        b=out[0]
        if mask&1:b[2]=0
        if mask&2:b[3]=16
        if mask&4:b[5]=16
        if mask&8:b[0]=0
        return out
    # Solid tops already meet edge-to-edge; do not distort them.
    return base

def roof_boxes(shape,kind):
    base=shape["boxes"]
    if kind=="straight":return base
    cells=occupied(base)
    turn=3 if kind.endswith("left") else 1
    other=occupied([rotate(b,turn) for b in base])
    if "smooth" not in shape:
        joined=cells & other if kind.startswith("outer") else cells | other
    else:
        # Thin roof shells: take the column from the higher/lower of the
        # two intersecting planes instead of stacking two sheets.
        joined=set()
        for x in range(16):
            for z in range(16):
                a={y for y in range(16) if (x,y,z) in cells}
                b={y for y in range(16) if (x,y,z) in other}
                if not a:a=b
                if not b:b=a
                if not a:continue
                pick=(max if kind.startswith("inner") else min)([a,b],key=lambda ys:sum(ys)/len(ys))
                joined.update((x,y,z) for y in pick)
    return list(volume_boxes(joined)) if joined else base

ROOF_KINDS=("straight","inner_left","inner_right","outer_left","outer_right")
def variants_for(shape):
    profile=shape.get("joinProfile")
    if profile=="roof":
        return {k:roof_boxes(shape,k) for k in ROOF_KINDS}
    if profile in ("line","surface"):
        fn=line_boxes if profile=="line" else surface_boxes
        return {str(mask):list(volume_boxes(occupied(fn(shape,mask)))) for mask in range(16)}
    return {}
