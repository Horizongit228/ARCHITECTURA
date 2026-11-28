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
    sid=shape["id"]
    # A single connection chooses an axis, not a corner. Preserve the
    # original full-length cross section at both ends of a straight run.
    if mask in (0,2,8,10):return base
    if mask in (1,4,5):return [rotate(b,1) for b in base]
    if sid=="bench":
        # Seats meet at cell faces; backrests must run along the outside
        # edge, never turn into the middle of the seat.
        boxes=[[1,7,1,15,10,15],[6,0,6,10,7,10]]
        for d in range(4):
            if mask&(1<<d):
                boxes.append(rotate([8,7,1,16,10,15],d-1))
        if mask in (3,6,9,12):
            # For NE, for example, the outside back is south and west.
            # Extend each back from its boundary all the way to the
            # outside corner, with matching endpoints.
            if mask==3:boxes.extend([[1,10,13,16,16,15],[1,10,0,3,16,13]])
            if mask==6:boxes.extend([[1,10,1,16,16,3],[1,10,3,3,16,16]])
            if mask==9:boxes.extend([[0,10,13,15,16,15],[13,10,0,15,16,13]])
            if mask==12:boxes.extend([[0,10,1,15,16,3],[13,10,3,15,16,16]])
        else:
            # At T/cross junctions keep an unobstructed central seat.
            for d in range(4):
                if mask&(1<<d):boxes.append(rotate([12,10,1,16,16,3],d-1))
        return boxes
    profiles={
      "railing":([[0,12,6,16,15,10]], [7,0,7,9,12,9], [[12,0,7,14,12,9]]),
      "lattice":([[0,3,7,16,5,9],[0,11,7,16,13,9]], [7,0,7,9,16,9], [[12,0,7,14,16,9]]),
      "window_frame":([[0,0,6,16,2,10],[0,14,6,16,16,10]], [7,0,7,9,16,9], [[14,0,6,16,16,10]]),
      "cross_window":([[0,0,6,16,2,10],[0,7,6,16,9,10],[0,14,6,16,16,10]], [7,0,7,9,16,9], [[14,0,6,16,16,10]])
    }
    if sid in profiles:
        rails,post,extra=profiles[sid]
        boxes=[post]
        for b in rails:
            a=min(b[2],16-b[5]); B=16-a
            boxes.append([a,b[1],a,B,b[4],B])
        for d in range(4):
            if mask&(1<<d):
                boxes.extend(rotate([8,b[1],b[2],16,b[4],b[5]],d-1) for b in rails)
                boxes.extend(rotate(b,d-1) for b in extra)
        return boxes
    # Offset mouldings need an actual elbow rather than a disconnected
    # centered stub. Extend each full-length cross-section to its turn.
    boxes=[]
    for d in range(4):
        if mask&(1<<d):
            for b in base:
                if b[3]>8:boxes.append(rotate([max(8,b[0]),b[1],b[2],b[3],b[4],b[5]],d-1))
    for b in base:
        if b[0]==0 and b[3]==16:
            lo=min(8,b[2]);hi=max(8,b[5])
            for d in range(4):
                if mask&(1<<d):
                    boxes.append(rotate([lo,b[1],b[2],max(8,hi),b[4],b[5]],d-1))
            boxes.append([lo,b[1],lo,hi,b[4],hi])
    return boxes or base

def diagonal_boxes(shape,mask):
    # Corner-to-corner diagonal band, clipped to the block cell. Cardinal
    # neighbours explicitly request a straight or corner wall instead.
    if mask==0:return shape["boxes"]
    width=shape["diagonalWidth"]
    a=8-width//2; b=8+width//2
    if mask in (2,8,10):return [[0,0,a,16,16,b]]
    if mask in (1,4,5):return [[a,0,0,b,16,16]]
    out=[[a,0,a,b,16,b]]
    arms=[[a,0,0,b,16,a],[b,0,a,16,16,b],[a,0,b,b,16,16],[0,0,a,a,16,b]]
    return out+[arm for i,arm in enumerate(arms) if mask&(1<<i)]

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
    if profile in ("line","surface","diagonal"):
        fn={"line":line_boxes,"surface":surface_boxes,"diagonal":diagonal_boxes}[profile]
        return {str(mask):list(volume_boxes(occupied(fn(shape,mask)))) for mask in range(16)}
    return {}
