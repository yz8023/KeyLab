package com.slimenull.customsidebuttonfunctions.gesture;

/** Pure bounds planning; no task selection, Android call, or vendor state mutation. */
public final class FloatingWindowBounds {
    public enum Size { SMALL, MEDIUM, LARGE, CUSTOM }
    public enum Position { TOP_LEFT, TOP_CENTER, TOP_RIGHT, CENTER_LEFT, CENTER, CENTER_RIGHT, BOTTOM_LEFT, BOTTOM_CENTER, BOTTOM_RIGHT, CUSTOM }
    public static final class Rect {
        public final int left, top, right, bottom;
        public Rect(int left,int top,int right,int bottom) { this.left=left;this.top=top;this.right=right;this.bottom=bottom; }
    }
    private FloatingWindowBounds() {}
    public static Rect plan(Rect u,Size size,Position position,int width,int height,int x,int y,int minWidth,int minHeight) {
        if (u==null || size==null || position==null || minWidth<=0 || minHeight<=0) return null;
        long w=(long)u.right-u.left,h=(long)u.bottom-u.top;
        if(w<=0||h<=0||w>Integer.MAX_VALUE||h>Integer.MAX_VALUE)return null;
        int wp,hp;
        switch(size) { case SMALL:wp=30;hp=30;break;case MEDIUM:wp=50;hp=50;break;case LARGE:wp=70;hp=70;break;case CUSTOM:wp=width;hp=height;break;default:return null; }
        if(wp<1||wp>100||hp<1||hp>100)return null;
        long rw=w*wp/100,rh=h*hp/100;
        if(rw<minWidth||rh<minHeight||rw>w||rh>h)return null;
        int xp,yp;
        switch(position) {
            case TOP_LEFT:xp=0;yp=0;break;case TOP_CENTER:xp=50;yp=0;break;case TOP_RIGHT:xp=100;yp=0;break;
            case CENTER_LEFT:xp=0;yp=50;break;case CENTER:xp=50;yp=50;break;case CENTER_RIGHT:xp=100;yp=50;break;
            case BOTTOM_LEFT:xp=0;yp=100;break;case BOTTOM_CENTER:xp=50;yp=100;break;case BOTTOM_RIGHT:xp=100;yp=100;break;
            case CUSTOM:xp=x;yp=y;break;default:return null;
        }
        if(xp<0||xp>100||yp<0||yp>100)return null;
        long l=u.left+(w-rw)*xp/100,t=u.top+(h-rh)*yp/100,r=l+rw,b=t+rh;
        if(l<Integer.MIN_VALUE||t<Integer.MIN_VALUE||r>Integer.MAX_VALUE||b>Integer.MAX_VALUE)return null;
        return new Rect((int)l,(int)t,(int)r,(int)b);
    }
}
