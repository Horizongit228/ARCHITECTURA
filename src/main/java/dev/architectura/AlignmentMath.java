package dev.architectura;

/** World-axis horizontal alignment; mode 0 preserves native placement. */
public final class AlignmentMath {
    private AlignmentMath(){}
    public static double[] offset(double minX,double maxX,double minZ,double maxZ,int mode){
        if(mode<1||mode>5)return new double[]{0,0};
        double x=.5-(minX+maxX)/2,z=.5-(minZ+maxZ)/2;
        if(mode==2)z=-minZ;
        if(mode==3)x=1-maxX;
        if(mode==4)z=1-maxZ;
        if(mode==5)x=-minX;
        // Never translate an axis whose geometry cannot fit in one cell.
        if(maxX-minX>=1-1e-8)x=0;
        if(maxZ-minZ>=1-1e-8)z=0;
        return new double[]{x,z};
    }
}
