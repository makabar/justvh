package de.tvprobe;
// Fixed QR Model 2, version 3-L, byte mode, mask 0. No external dependencies.
final class TokenQr {
    static final int N=29;
    final boolean[][] m=new boolean[N][N], f=new boolean[N][N];
    void put(int x,int y,boolean b){if(x>=0&&y>=0&&x<N&&y<N){m[y][x]=b;f[y][x]=true;}}
    void finder(int x,int y){for(int dy=-4;dy<=4;dy++)for(int dx=-4;dx<=4;dx++){int d=Math.max(Math.abs(dx),Math.abs(dy));put(x+dx,y+dy,d!=2&&d!=4);}}
    static int mul(int a,int b){int r=0;while(b!=0){if((b&1)!=0)r^=a;a<<=1;if((a&256)!=0)a^=285;b>>>=1;}return r;}
    static void bits(int[] a,int pos,int value,int count){for(int i=0;i<count;i++)if(((value>>>(count-1-i))&1)!=0)a[(pos+i)/8]|=1<<(7-(pos+i)%8);}
    static boolean[][] encode(String token){return new TokenQr().build(token);}
    boolean[][] build(String token){
        byte[] raw=token.getBytes(java.nio.charset.StandardCharsets.US_ASCII);if(raw.length>53||!token.matches("[A-Za-z0-9_:/#.-]+"))throw new IllegalArgumentException("Token");
        int[] a=new int[70];bits(a,0,4,4);bits(a,4,raw.length,8);int p=12;for(byte b:raw){bits(a,p,b&255,8);p+=8;}p=(Math.min(440,p+4)+7)/8;for(int i=p;i<55;i++)a[i]=((i-p)%2==0)?236:17;
        int[] g=new int[16];g[0]=1;int root=1;for(int i=0;i<15;i++){for(int j=i+1;j>0;j--)g[j]^=mul(g[j-1],root);root=mul(root,2);}int[] rem=a.clone();for(int i=0;i<55;i++){int v=rem[i];for(int j=0;j<=15;j++)rem[i+j]^=mul(g[j],v);}System.arraycopy(rem,55,a,55,15);
        for(int i=0;i<N;i++){put(6,i,i%2==0);put(i,6,i%2==0);}finder(3,3);finder(N-4,3);finder(3,N-4);
        for(int y=-2;y<=2;y++)for(int x=-2;x<=2;x++)put(22+x,22+y,Math.max(Math.abs(x),Math.abs(y))!=1);
        int format=0x77c4;for(int i=0;i<=5;i++)put(8,i,((format>>>i)&1)!=0);put(8,7,((format>>>6)&1)!=0);put(8,8,((format>>>7)&1)!=0);put(7,8,((format>>>8)&1)!=0);for(int i=9;i<15;i++)put(14-i,8,((format>>>i)&1)!=0);for(int i=0;i<8;i++)put(N-1-i,8,((format>>>i)&1)!=0);for(int i=8;i<15;i++)put(8,N-15+i,((format>>>i)&1)!=0);put(8,N-8,true);
        p=0;boolean up=true;for(int r=N-1;r>=1;r-=2){if(r==6)r--;for(int k=0;k<N;k++){int y=up?N-1-k:k;for(int x=r;x>=r-1;x--)if(!f[y][x]){boolean b=p<560&&((a[p/8]>>>(7-p%8))&1)!=0;m[y][x]=b^((x+y)%2==0);p++;}}up=!up;}if(p!=567)throw new IllegalStateException("QR layout");return m;
    }
}
