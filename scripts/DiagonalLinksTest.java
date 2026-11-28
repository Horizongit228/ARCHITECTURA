import dev.architectura.DiagonalLinks;
public class DiagonalLinksTest {
    public static void main(String[] args){
        for(int facing=0;facing<4;facing++){
            for(int mask=0;mask<16;mask++){
                int mode=DiagonalLinks.mode(mask,facing);
                if(mode!=0&&(mode<34||mode==36||mode==37))throw new AssertionError("flattened diagonal");
                if(mask==1||mask==4||mask==5){
                    if(!DiagonalLinks.negative(facing,mode))throw new AssertionError("NE/SW");
                }
                if(mask==2||mask==8||mask==10){
                    if(DiagonalLinks.negative(facing,mode))throw new AssertionError("NW/SE");
                }
            }
        }
        int[] ne=DiagonalLinks.endpoint(true,.95,.05,1,0);
        if(ne==null||ne[0]!=1||ne[1]!=-1)throw new AssertionError("NE snap");
        int[] sw=DiagonalLinks.endpoint(true,.05,.95,0,1);
        if(sw==null||sw[0]!=-1||sw[1]!=1)throw new AssertionError("SW snap");
        int[] se=DiagonalLinks.endpoint(false,.95,.95,0,1);
        if(se==null||se[0]!=1||se[1]!=1)throw new AssertionError("SE snap");
        if(DiagonalLinks.endpoint(true,.5,.5,1,0)!=null)throw new AssertionError("center snap");
        if(DiagonalLinks.endpoint(true,.95,.05,-1,0)!=null)throw new AssertionError("wrong face");
        for(int facing=0;facing<4;facing++){
            int own=DiagonalLinks.nativeNegative(facing)?5:10;
            for(int mask=0;mask<16;mask++){
                int stable=DiagonalLinks.stableMode(mask,facing);
                if((mask&own)==0&&stable!=0)throw new AssertionError("false bend");
                if((mask&~own)==0&&stable>=38)throw new AssertionError("straight became a junction");
            }
            if(DiagonalLinks.pointsToward(facing,1,-1)!=DiagonalLinks.nativeNegative(facing))throw new AssertionError("parallel neighbor");
        }
        System.out.println("Diagonal direction and endpoint tests passed");
    }
}
