package dev.keylab.nativepages;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
final class KeyEntryIcon extends Drawable {
 final LayerDrawable icon; final int size;
 KeyEntryIcon(Context c,Drawable nativeIcon){size=Pages.dp(c,32);if(!(nativeIcon instanceof LayerDrawable))throw new IllegalArgumentException("Native layer icon required");
  icon=(LayerDrawable)nativeIcon.mutate();icon.setDrawable(1,new Marker());
 }
 public int getIntrinsicWidth(){return size;}public int getIntrinsicHeight(){return size;}
 public void draw(Canvas canvas){icon.setBounds(getBounds());icon.draw(canvas);}
 public void setAlpha(int a){icon.setAlpha(a);}public void setColorFilter(ColorFilter f){icon.setColorFilter(f);}public int getOpacity(){return PixelFormat.TRANSLUCENT;}
 static final class Marker extends Drawable {
  final Paint paint=new Paint(3);final Path[] paths=new Path[3];
  Marker(){try{Class<?> parser=Class.forName("android.util.PathParser");String[] data={"M6.961,6.8C6.681,6.8 6.541,6.8 6.434,6.855C6.34,6.903 6.264,6.98 6.216,7.073C6.161,7.18 6.161,7.32 6.161,7.6V8C6.161,8.28 6.161,8.42 6.216,8.527C6.264,8.621 6.34,8.697 6.434,8.745C6.541,8.8 6.681,8.8 6.961,8.8H8.402C9.346,8.8 9.633,8.808 9.845,8.862C10.555,9.042 11.111,9.598 11.291,10.308C11.345,10.52 11.352,10.807 11.352,11.75V24.401C11.352,24.68 11.353,24.82 11.407,24.927C11.455,25.021 11.531,25.098 11.625,25.146C11.732,25.2 11.873,25.2 12.152,25.2H12.553C12.832,25.2 12.972,25.2 13.079,25.146C13.173,25.098 13.25,25.021 13.298,24.927C13.352,24.82 13.352,24.68 13.352,24.401V11.75C13.352,10.928 13.36,10.33 13.229,9.815C12.868,8.394 11.759,7.284 10.338,6.923C9.823,6.792 9.225,6.8 8.402,6.8H6.961Z","M14.652,11.7C14.376,11.7 14.152,11.924 14.152,12.2V19.8C14.152,20.076 14.376,20.3 14.652,20.3H15.673C16.549,20.3 17.263,19.594 17.272,18.718L17.334,13.319C17.344,12.428 16.625,11.701 15.734,11.7H14.652Z","M23.839,13.745C23.839,12.88 22.813,12.423 22.17,13.002L19.665,15.257C19.224,15.654 19.224,16.346 19.665,16.743L22.17,18.998C22.813,19.577 23.838,19.121 23.839,18.255V17.1H27.339C27.615,17.1 27.839,16.876 27.839,16.6V15.4C27.839,15.124 27.615,14.9 27.339,14.9H23.839V13.745Z"};for(int i=0;i<3;i++)paths[i]=(Path)parser.getMethod("createPathFromPathData",String.class).invoke(null,data[i]);}catch(Exception e){throw new IllegalStateException(e);}paint.setColor(Color.WHITE);}
  public int getIntrinsicWidth(){return 32;}public int getIntrinsicHeight(){return 32;}
  public void draw(Canvas c){Rect b=getBounds();int save=c.save();c.translate(b.left,b.top);c.scale(b.width()/32f,b.height()/32f);c.drawPath(paths[0],paint);c.translate(0,5);c.drawPath(paths[1],paint);c.drawPath(paths[2],paint);c.restoreToCount(save);}
  public void setAlpha(int a){paint.setAlpha(a);}public void setColorFilter(ColorFilter f){paint.setColorFilter(f);}public int getOpacity(){return PixelFormat.TRANSLUCENT;}
 }
}
