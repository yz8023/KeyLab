package dev.keylab.nativepages;
import android.content.*;
final class PageRoutes {
 static Intent intent(String side){
  if(!"left".equals(side)&&!"right".equals(side))throw new IllegalArgumentException("side");
  return new Intent().setComponent(new ComponentName("com.oplus.gesture","com.oplus.gesture.sprucekey.SpruceSettingsActivity")).putExtra("dev.keylab.PAGE_SIDE",side).putExtra(":settings:oplus_from_main_page",true).putExtra("settings_from","0");
 }
 public static void main(String[] args){for(String side:args){Intent i=intent(side);System.out.println("PAGE_INTENT_OK side="+i.getStringExtra("dev.keylab.PAGE_SIDE")+" component="+i.getComponent());}}
}
