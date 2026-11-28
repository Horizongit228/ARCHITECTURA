import dev.architectura.AlignmentMath;
public class AlignmentMathTest{
    static void eq(double a,double b){if(Math.abs(a-b)>1e-8)throw new AssertionError(a+" != "+b);}
    public static void main(String[] args){
        for(int i=0;i<16;i++)for(int j=i+1;j<=16;j++)for(int k=0;k<16;k++)for(int l=k+1;l<=16;l++)for(int mode=0;mode<6;mode++){
            double x=i/16.,X=j/16.,z=k/16.,Z=l/16.;
            double[] d=AlignmentMath.offset(x,X,z,Z,mode);
            if(x+d[0]<-1e-8||X+d[0]>1+1e-8||z+d[1]<-1e-8||Z+d[1]>1+1e-8)throw new AssertionError("out of cell");
            if(mode==0){eq(d[0],0);eq(d[1],0);}
            else {
                if(mode==3)eq(X+d[0],1);else if(mode==5)eq(x+d[0],0);else eq((x+X)/2+d[0],.5);
                if(mode==2)eq(z+d[1],0);else if(mode==4)eq(Z+d[1],1);else eq((z+Z)/2+d[1],.5);
            }
        }
        System.out.println("Alignment bounds and edge tests passed");
    }
}
