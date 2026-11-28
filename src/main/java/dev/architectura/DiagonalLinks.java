package dev.architectura;

/** Pure diagonal placement rules. World corner bits: NE, SE, SW, NW. */
public final class DiagonalLinks {
    private static final int[] JUNCTIONS={3,6,9,12,15,7,11,13,14};
    private DiagonalLinks(){}
    public static int mode(int worldCorners,int facing){
        int local=((worldCorners>>>facing)|(worldCorners<<(4-facing)))&15;
        if(local==0)return 0;
        if((local&5)==local)return 34;
        if((local&10)==local)return 35;
        for(int i=0;i<JUNCTIONS.length;i++)if(local==JUNCTIONS[i])return 38+i;
        throw new IllegalArgumentException("Invalid corner mask");
    }
    public static boolean nativeNegative(int facing){return (facing&1)==0;}
    public static boolean pointsToward(int facing,int dx,int dz){return nativeNegative(facing)==(dx!=dz);}
    /** A perpendicular neighbor cannot bend an otherwise isolated panel.
     * A turn needs at least one real continuation on its native axis. */
    public static int stableMode(int worldCorners,int facing){
        int axis=nativeNegative(facing)?5:10;
        return (worldCorners&axis)==0?0:mode(worldCorners,facing);
    }
    public static boolean negative(int facing,int mode){return ((facing&1)==0) != (mode==35);}
    /** A face click near the end of a diagonal projects to the next diagonal cell. */
    public static int[] endpoint(boolean negative,double x,double z,int sideX,int sideZ){
        int dz=negative?-1:1;
        double along=(x-.5)+dz*(z-.5);
        if(Math.abs(along)<.45)return null;
        int dx=along>0?1:-1;dz*=dx;
        if(dx*sideX+dz*sideZ<=0)return null;
        return new int[]{dx,dz};
    }
}
