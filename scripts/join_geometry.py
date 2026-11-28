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

def window_frame_boxes(shape,mask,outline):
    # Local bits: west, east, down, up. Frame always lies in the XY plane.
    if not outline:
        return shape["boxes"]
    out=[]
    for bit,box in enumerate(([0,0,6,2,16,10],[14,0,6,16,16,10],[0,0,6,16,2,10],[0,14,6,16,16,10])):
        if not mask&(1<<bit):out.append(box)
    return out

def window_glass_boxes(shape,mask,outline):
    frame=window_frame_boxes(shape,mask,outline)
    covered={(x,y) for a,b,c,A,B,C in frame for x in range(a,A) for y in range(b,B)}
    points={(x,y) for x in range(16) for y in range(16) if (x,y) not in covered}
    return [[x,y,7,X,Y,9] for x,y,X,Y in rectangles(points)]

def window_collision(shape,mask,outline):
    return list(volume_boxes(occupied(window_frame_boxes(shape,mask,outline)+window_glass_boxes(shape,mask,outline))))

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
        if axis!=1:
            y_index=axes.index(1)
            bands={v[y_index]//16 for v in points}
            groups=[{v for v in points if v[y_index]//16==band} for band in sorted(bands)]
        else:groups=[points]
        for a,b,A,B in (r for group in groups for r in rectangles(group)):
            lo=[0,0,0];hi=[0,0,0];lo[axis]=hi[axis]=plane
            lo[axes[0]]=a;lo[axes[1]]=b;hi[axes[0]]=A;hi[axes[1]]=B
            x,y,z=lo;X,Y,Z=hi
            uv={"down":[x,16-Z,X,16-z],"up":[x,z,X,Z],"north":[16-X,16-Y,16-x,16-y],
                "south":[x,16-Y,X,16-y],"west":[z,16-Y,Z,16-y],"east":[16-Z,16-Y,16-z,16-y]}[face]
            face_data={"texture":"#all","uv":[max(0,min(16,v)) for v in uv]}
            if axis!=1:
                base_y=(y//16)*16
                face_data["uv"][1]=16-(Y-base_y)
                face_data["uv"][3]=16-(y-base_y)
            if (face in ("west","down","north") and plane==0) or (face in ("east","up","south") and plane==16):
                face_data["cullface"]=face
            result.append({"from":lo,"to":hi,"faces":{face:face_data}})
    assert result
    return result

def gutter_boxes(mask):
    base=[[0,0,4,16,2,12],[0,2,4,16,5,6],[0,2,10,16,5,12]]
    if mask in (0,2,8,10):return base
    if mask in (1,4,5):return [rotate(b,1) for b in base]
    # The entire connected footprint has a flat bottom. Wall voxels are
    # only along exposed edges, never across open ports.
    footprint={(x,z) for x in range(4,12) for z in range(4,12)}
    arms=[[8,0,4,16,1,12],[8,0,4,16,1,12]]
    for d in range(4):
        if mask&(1<<d):
            a,_,c,A,_,C=rotate(arms[0],d-1)
            footprint.update((x,z) for x in range(a,A) for z in range(c,C))
    def outside(x,z):
        if 0<=x<16 and 0<=z<16:return (x,z) not in footprint
        # Continue an open port outside the cell, with its normal width.
        if x<0:return not(mask&8 and 4<=z<12)
        if x>=16:return not(mask&2 and 4<=z<12)
        if z<0:return not(mask&1 and 4<=x<12)
        return not(mask&4 and 4<=x<12)
    cells={(x,y,z) for x,z in footprint for y in range(2)}
    for x,z in footprint:
        if any(outside(x+dx,z+dz) for dx,dz in ((1,0),(-1,0),(0,1),(0,-1),(2,0),(-2,0),(0,2),(0,-2))):
            cells.update((x,y,z) for y in range(2,5))
    return list(volume_boxes(cells))

def line_boxes(shape,mask):
    base=shape["boxes"]
    sid=shape["id"]
    if sid=="gutter":return gutter_boxes(mask)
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

SPATIAL_COUNT=47
DIAGONAL_JUNCTIONS=(3,6,9,12,15,7,11,13,14)

def diagonal_rectangles(width,mask):
    """Union in an orthogonal coordinate frame rotated 45 degrees.
    The hub is shared by all arms; each arm ends exactly at the next
    cell's matching endpoint. All rectangles are interior-disjoint."""
    import math
    h=width/2
    end=8*math.sqrt(2)
    a,b=8-h,8+h
    return [(a,a,b,b)]+[rect for i,rect in enumerate(
        ((b,a,8+end,b),(a,b,b,8+end),(8-end,a,a,b),(a,8-end,b,a)))
        if mask&(1<<i)]

def diagonal_junction(shape,mask):
    import math
    width=shape.get("diagonalWidth",4)
    rects=diagonal_rectangles(width,mask)
    y0=min(b[1] for b in shape["boxes"]);y1=max(b[4] for b in shape["boxes"])
    cells=set()
    for x in range(16):
        for z in range(16):
            u=8+(x+.5-8-(z+.5-8))/math.sqrt(2)
            v=8+(x+.5-8+(z+.5-8))/math.sqrt(2)
            if any(a<=u<=A and b<=v<=B for a,b,A,B in rects):
                cells.update((x,y,z) for y in range(y0,y1))
    return list(volume_boxes(cells))

def diagonal_band(width,y0,y1,positive=False):
    import math
    result=[]
    for z in range(16):
        x=z if positive else 15-z
        xs=[i for i in range(16) if abs(i-x)<=width/math.sqrt(2)+1e-8]
        if xs:result.append([xs[0],y0,z,xs[-1]+1,y1,z+1])
    return result

def spatial_boxes(shape,mode):
    family=shape["spatialFamily"]
    sid=shape["id"]
    if mode>=38:
        return diagonal_junction(shape,DIAGONAL_JUNCTIONS[mode-38]) if family=="diagonal" else shape["boxes"]
    if mode==0:
        if shape.get("slopeDefault"):
            return spatial_boxes(shape,18)
        return shape["boxes"]
    if family=="diagonal":
        if mode in (34,35):
            return diagonal_band(shape.get("diagonalWidth",4),min(b[1] for b in shape["boxes"]),max(b[4] for b in shape["boxes"]),mode==35)
        if mode>=16:return shape["boxes"]
        width=shape.get("diagonalWidth",4)
        a,b=8-width//2,8+width//2
        y0,y1=min(b[1] for b in shape["boxes"]),max(b[4] for b in shape["boxes"])
        if mode in (2,8,10):return [[0,y0,a,16,y1,b]]
        if mode in (1,4,5):return [[a,y0,0,b,y1,16]]
        arms=[[a,y0,0,b,y1,a],[b,y0,a,16,y1,b],[a,y0,b,b,y1,16],[0,y0,a,a,y1,b]]
        return [[a,y0,a,b,y1,b]]+[arm for i,arm in enumerate(arms) if mode&(1<<i)]
    if family=="beam":
        width=8 if sid=="beam_thick" else 2 if sid=="beam_slim" else 6 if sid=="beam_reinforced" else 4
        a,b=8-width//2,8+width//2
        levels=[(8,width)]
    else:
        width=4
        a,b=6,10
        levels=[(13.5,3)]
        if sid in ("double_railing","balustrade","bridge_railing"):
            levels.append((4 if sid!="bridge_railing" else 6,2))
    if mode in (34,35):
        boxes=[]
        for center,h in levels:
            lo=int(center-h/2);hi=int(center+h/2)
            boxes.extend(diagonal_band(width,lo,hi,mode==35))
        if family=="rail":boxes.append([7,0,7,9,12,9])
        return boxes
    if mode==36: # vertical beam / post
        return [[a,0,a,b,16,b]]
    if mode==37: # vertical hub + horizontal beams
        return [[a,0,a,b,16,b],[0,a,a,16,b,b],[a,a,0,b,b,16]]
    if mode<16:
        # Straight endpoints use one canonical profile, even for an originally
        # diagonal or sloped part. Mixed beam/rail shapes share the endpoint.
        if family=="rail":
            base=shape["boxes"]
            if mode in (2,8,10):return base
            if mode in (1,4,5):return [rotate(b,1) for b in base]
            out=[[7,0,7,9,12,9]]
            for center,h in levels:
                lo=int(center-h/2);hi=int(center+h/2)
                out.append([a,lo,a,b,hi,b])
                for d in range(4):
                    if mode&(1<<d):out.append(rotate([8,lo,a,16,hi,b],d-1))
            for d in range(4):
                if mode&(1<<d):out.append(rotate([12,0,7,14,12,9],d-1))
            return out
        if mode in (2,8,10):return [[0,a,a,16,b,b]]
        if mode in (1,4,5):return [[a,a,0,b,b,16]]
        arms=[[a,a,0,b,b,a],[b,a,a,16,b,b],[a,a,b,b,b,16],[0,a,a,a,b,b]]
        return [[a,a,a,b,b,b]]+[arm for i,arm in enumerate(arms) if mode&(1<<i)]
    turn=1 if mode>=25 else 0
    code=mode-(25 if turn else 16)
    west=code//3-1;east=code%3-1
    boxes=[]
    # Linear half-segments join at y=center. At a shared face the lower
    # cell's +8 endpoint equals the higher cell's -8 endpoint in world Y.
    for x in range(16):
        u=(x+.5-8)/8
        delta=8*abs(u)*(west if x<8 else east)
        for center,h in levels:
            lo=max(0,int(round(center+delta-h/2)))
            hi=max(lo+1,int(round(center+delta+h/2)))
            hi=min(24,hi)
            if hi>lo:boxes.append([x,lo,a,x+1,hi,b])
    if family=="rail":
        for x in (3,12):
            u=(x+.5-8)/8;dy=8*abs(u)*(west if x<8 else east)
            top=max(1,min(23,int(round(12+dy))))
            boxes.append([x,0,7,x+2,top,9])
    return [rotate(b,turn) for b in boxes]

ROOF_KINDS=("straight","inner_left","inner_right","outer_left","outer_right")
def variants_for(shape):
    profile=shape.get("joinProfile")
    if profile=="roof":
        return {k:roof_boxes(shape,k) for k in ROOF_KINDS}
    if profile=="window":
        return {str(mode):window_collision(shape,mode&15,mode<16) for mode in range(32)}
    if profile=="spatial":
        return {str(mode):list(volume_boxes(occupied(spatial_boxes(shape,mode)))) for mode in range(SPATIAL_COUNT)}
    if profile in ("line","surface","diagonal"):
        fn={"line":line_boxes,"surface":surface_boxes,"diagonal":diagonal_boxes}[profile]
        return {str(mask):list(volume_boxes(occupied(fn(shape,mask)))) for mask in range(16)}
    return {}
