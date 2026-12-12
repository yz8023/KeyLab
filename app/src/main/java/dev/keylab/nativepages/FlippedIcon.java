package dev.keylab.nativepages;
import android.graphics.*;
import android.graphics.drawable.Drawable;
final class FlippedIcon extends Drawable {
 final Drawable source;
 FlippedIcon(Drawable d){source=d.mutate();}
 public int getIntrinsicWidth(){return source.getIntrinsicWidth();}public int getIntrinsicHeight(){return source.getIntrinsicHeight();}
 public void draw(Canvas c){Rect b=getBounds();source.setBounds(b);int n=c.save();c.scale(1,-1,b.exactCenterX(),b.exactCenterY());source.draw(c);c.restoreToCount(n);}
 public void setAlpha(int a){source.setAlpha(a);invalidateSelf();}public void setColorFilter(ColorFilter f){source.setColorFilter(f);invalidateSelf();}public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
