package dev.keylab.nativepages;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.util.Xml;
import org.xmlpull.v1.XmlPullParser;
import java.io.*;
import java.util.*;
import java.util.regex.*;
/** Bundled SVG path renderer. Supports the absolute commands used by our 24x24 icons. */
final class SvgIcon extends Drawable {
 final List<Path> paths=new ArrayList<>();final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);final int size;
 SvgIcon(Context c,String name,int color,int dp){
  size=(int)(c.getResources().getDisplayMetrics().density*dp+.5f);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.8f);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);paint.setColor(color);
  try(InputStream in=c.getAssets().open("icons/"+name+".svg")){
   XmlPullParser xml=Xml.newPullParser();xml.setInput(in,"UTF-8");for(int event=xml.getEventType();event!=XmlPullParser.END_DOCUMENT;event=xml.next())if(event==XmlPullParser.START_TAG&&"path".equals(xml.getName()))paths.add(parse(xml.getAttributeValue(null,"d")));
   if(paths.isEmpty())throw new IOException("empty SVG: "+name);
  }catch(Exception e){throw new IllegalArgumentException("SVG "+name,e);}
 }
 static Path parse(String d){
  List<String> tokens=new ArrayList<>();Matcher m=Pattern.compile("[A-Za-z]|[-+]?(?:[0-9]*\\.)?[0-9]+(?:[eE][-+]?[0-9]+)?").matcher(d);while(m.find())tokens.add(m.group());
  Path p=new Path();int n=0;char cmd=0;float x=0,y=0,sx=0,sy=0;
  while(n<tokens.size()){
   String t=tokens.get(n);if(t.length()==1&&Character.isLetter(t.charAt(0))){cmd=t.charAt(0);n++;if(cmd=='Z'){p.close();x=sx;y=sy;continue;}}
   switch(cmd){
    case 'M':x=Float.parseFloat(tokens.get(n++));y=Float.parseFloat(tokens.get(n++));p.moveTo(x,y);sx=x;sy=y;cmd='L';break;
    case 'L':x=Float.parseFloat(tokens.get(n++));y=Float.parseFloat(tokens.get(n++));p.lineTo(x,y);break;
    case 'H':x=Float.parseFloat(tokens.get(n++));p.lineTo(x,y);break;
    case 'V':y=Float.parseFloat(tokens.get(n++));p.lineTo(x,y);break;
    case 'C':float a=Float.parseFloat(tokens.get(n++)),b=Float.parseFloat(tokens.get(n++)),c=Float.parseFloat(tokens.get(n++)),e=Float.parseFloat(tokens.get(n++));x=Float.parseFloat(tokens.get(n++));y=Float.parseFloat(tokens.get(n++));p.cubicTo(a,b,c,e,x,y);break;
    case 'Q':float qx=Float.parseFloat(tokens.get(n++)),qy=Float.parseFloat(tokens.get(n++));x=Float.parseFloat(tokens.get(n++));y=Float.parseFloat(tokens.get(n++));p.quadTo(qx,qy,x,y);break;
    default:throw new IllegalArgumentException("unsupported SVG command "+cmd);
   }
  }return p;
 }
 @Override public void draw(Canvas c){Rect b=getBounds();float scale=Math.min(b.width(),b.height())/24f;int save=c.save();c.translate(b.left+(b.width()-24*scale)/2,b.top+(b.height()-24*scale)/2);c.scale(scale,scale);for(Path p:paths)c.drawPath(p,paint);c.restoreToCount(save);}
 @Override public void setAlpha(int a){paint.setAlpha(a);invalidateSelf();}
 @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}
 @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
 @Override public int getIntrinsicWidth(){return size;}
 @Override public int getIntrinsicHeight(){return size;}
}
