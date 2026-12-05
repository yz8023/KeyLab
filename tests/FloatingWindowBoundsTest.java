import com.slimenull.customsidebuttonfunctions.gesture.FloatingWindowBounds;
import com.slimenull.customsidebuttonfunctions.gesture.FloatingWindowBounds.*;
import java.util.Random;
public class FloatingWindowBoundsTest {
    static void ck(boolean b,String m){if(!b)throw new AssertionError(m);}
    static Rect p(Rect u,Size s,Position pos,int w,int h,int x,int y,int mw,int mh){return FloatingWindowBounds.plan(u,s,pos,w,h,x,y,mw,mh);}
    public static void main(String[] args){
        Rect u=new Rect(10,20,1010,2020);
        Rect tl=p(u,Size.MEDIUM,Position.TOP_LEFT,0,0,0,0,1,1);
        ck(tl.left==10 && tl.top==20 && tl.right==510 && tl.bottom==1020,"safe origin");
        Rect br=p(u,Size.MEDIUM,Position.BOTTOM_RIGHT,0,0,0,0,1,1);
        ck(br.left==510 && br.top==1020 && br.right==1010 && br.bottom==2020,"edge anchoring");
        Rect custom=p(u,Size.CUSTOM,Position.CUSTOM,25,40,100,0,1,1);
        ck(custom.left==760 && custom.top==20 && custom.right==1010 && custom.bottom==820,"custom geometry");
        ck(p(u,Size.CUSTOM,Position.CENTER,0,40,0,0,1,1)==null,"invalid size");
        ck(p(u,Size.CUSTOM,Position.CUSTOM,25,40,101,0,1,1)==null,"invalid position");
        ck(p(u,Size.SMALL,Position.CENTER,0,0,0,0,301,1)==null,"system minimum rejected");
        ck(p(new Rect(0,0,0,100),Size.SMALL,Position.CENTER,0,0,0,0,1,1)==null,"zero display");
        ck(p(new Rect(Integer.MIN_VALUE,0,Integer.MAX_VALUE,100),Size.SMALL,Position.CENTER,0,0,0,0,1,1)==null,"overflowing display");
        Random r=new Random(1337);
        for(int i=0;i<10000;i++){
            int width=100+r.nextInt(4000),height=100+r.nextInt(4000),ox=r.nextInt(500)-250,oy=r.nextInt(500)-250;
            Rect safe=new Rect(ox,oy,ox+width,oy+height);
            Rect v=p(safe,Size.CUSTOM,Position.CUSTOM,1+r.nextInt(100),1+r.nextInt(100),r.nextInt(101),r.nextInt(101),1,1);
            ck(v!=null && v.left>=safe.left && v.top>=safe.top && v.right<=safe.right && v.bottom<=safe.bottom && v.left<v.right && v.top<v.bottom,"bounded geometry");
        }
        System.out.println("FloatingWindowBounds: presets, custom geometry, limits and 10000 bounded cases passed");
    }
}
