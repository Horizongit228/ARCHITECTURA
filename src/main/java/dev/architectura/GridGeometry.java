package dev.architectura;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 4096-bit cell, with disjoint collision volumes and greedy exposed-face meshing. */
public final class GridGeometry {
    public static final int WORDS=64;
    private GridGeometry(){}
    public record Cuboid(int x,int y,int z,int X,int Y,int Z){}
    // axis 0=X, 1=Y, 2=Z; u,v are the remaining axes in increasing order.
    public record Face(int axis,int sign,int plane,int u,int v,int U,int V){}
    public static long[] full(){long[] a=new long[WORDS];Arrays.fill(a,-1L);return a;}
    public static int index(int x,int y,int z){return x+(z<<4)+(y<<8);}
    public static boolean get(long[] a,int x,int y,int z){
        if(x<0||x>=16||y<0||y>=16||z<0||z>=16)return false;
        int i=index(x,y,z);return (a[i>>>6]&(1L<<(i&63)))!=0;
    }
    public static void set(long[] a,int x,int y,int z,boolean value){
        if(x<0||x>=16||y<0||y>=16||z<0||z>=16)return;
        int i=index(x,y,z);long bit=1L<<(i&63);
        if(value)a[i>>>6]|=bit;else a[i>>>6]&=~bit;
    }
    public static int count(long[] a){int n=0;for(long l:a)n+=Long.bitCount(l);return n;}
    public static boolean valid(long[] a){return a!=null&&a.length==WORDS&&count(a)>0;}
    public static long[] rotate(long[] a){long[] r=new long[WORDS];for(int y=0;y<16;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++)if(get(a,x,y,z))set(r,15-z,y,x,true);return r;}
    public static long[] mirror(long[] a){long[] r=new long[WORDS];for(int y=0;y<16;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++)if(get(a,x,y,z))set(r,15-x,y,z,true);return r;}
    public static List<Cuboid> boxes(long[] a){
        long[] r=a.clone();List<Cuboid> out=new ArrayList<>();
        for(int y=0;y<16;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++){
            if(!get(r,x,y,z))continue;
            int X=x+1,Y=y+1,Z=z+1;
            while(X<16&&get(r,X,y,z))X++;
            outer:while(Z<16){for(int i=x;i<X;i++)if(!get(r,i,y,Z))break outer;Z++;}
            outer:while(Y<16){for(int j=z;j<Z;j++)for(int i=x;i<X;i++)if(!get(r,i,Y,j))break outer;Y++;}
            for(int j=y;j<Y;j++)for(int k=z;k<Z;k++)for(int i=x;i<X;i++)set(r,i,j,k,false);
            out.add(new Cuboid(x,y,z,X,Y,Z));
        }
        return List.copyOf(out);
    }
    private static boolean sample(long[] a,int axis,int p,int u,int v){
        return switch(axis){case 0->get(a,p,u,v);case 1->get(a,u,p,v);default->get(a,u,v,p);};
    }
    public static List<Face> faces(long[] a){
        List<Face> out=new ArrayList<>();
        for(int axis=0;axis<3;axis++)for(int sign:new int[]{-1,1})for(int p=0;p<=16;p++){
            boolean[][] m=new boolean[16][16];
            for(int u=0;u<16;u++)for(int v=0;v<16;v++)
                m[u][v]=sample(a,axis,sign>0?p-1:p,u,v)&&!sample(a,axis,sign>0?p:p-1,u,v);
            for(int v=0;v<16;v++)for(int u=0;u<16;u++){
                if(!m[u][v])continue;
                int U=u+1,V=v+1;while(U<16&&m[U][v])U++;
                outer:while(V<16){for(int i=u;i<U;i++)if(!m[i][V])break outer;V++;}
                for(int j=v;j<V;j++)for(int i=u;i<U;i++)m[i][j]=false;
                out.add(new Face(axis,sign,p,u,v,U,V));
            }
        }
        return List.copyOf(out);
    }
}
