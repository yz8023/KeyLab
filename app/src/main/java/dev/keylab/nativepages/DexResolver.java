package dev.keylab.nativepages;
import android.app.Activity;
import android.content.pm.ApplicationInfo;
import android.util.Log;
import java.io.*;
import java.util.*;
import org.luckypray.dexkit.DexKitBridge;
import org.luckypray.dexkit.query.FindClass;
import org.luckypray.dexkit.query.matchers.ClassMatcher;
import org.luckypray.dexkit.result.ClassData;
final class DexResolver {
 static final int RULE_VERSION=4;
 static synchronized Map<String,String> resolve(ApplicationInfo target, ApplicationInfo module,ClassLoader loader)throws Exception {
  File apk=new File(target.sourceDir);String stamp=RULE_VERSION+":"+target.sourceDir+":"+apk.length()+":"+apk.lastModified();
  File cache=new File(target.dataDir,"cache/keylab-dexkit-v1.properties");Properties props=new Properties();
  if(cache.isFile())try(InputStream in=new FileInputStream(cache)){props.load(in);}catch(Exception ignored){}
  Map<String,String> out=new HashMap<>();
  if(stamp.equals(props.getProperty("stamp"))){for(String key:Arrays.asList("left","right","controller","observer","dialogBuilder")){String name=props.getProperty(key);if(name!=null){Class.forName(name,false,loader);out.put(key,name);}}if((target.packageName.equals("com.oplus.gesture")&&out.containsKey("left")&&out.containsKey("right")&&out.containsKey("observer")&&out.containsKey("dialogBuilder"))||(target.packageName.equals("com.android.settings")&&out.containsKey("controller"))){NativeDialogs.builderClass=out.get("dialogBuilder");Log.i(Entry.TAG,"DEXKIT_CACHE "+out);return out;}}
  System.load(module.nativeLibraryDir+"/libdexkit.so");long start=android.os.SystemClock.uptimeMillis();
  try(DexKitBridge bridge=DexKitBridge.create(target.sourceDir)){
   bridge.setThreadNum(2);
   if(target.packageName.equals("com.oplus.gesture")){
    for(ClassData data:bridge.findClass(FindClass.create().matcher(ClassMatcher.create().usingStrings("GestureKeyEventManager")))){Class<?> candidate=data.getInstance(loader);for(java.lang.reflect.Method method:candidate.getDeclaredMethods())if(method.getName().equals("onKeyEvent")&&method.getParameterCount()==1&&method.getParameterTypes()[0]==android.view.KeyEvent.class)out.put("observer",candidate.getName());}
    List<String> builders=new ArrayList<>();
    for(ClassData data:bridge.findClass(FindClass.create().matcher(ClassMatcher.create().usingStrings("COUIAlertDialogBuilder")))){
     Class<?> candidate=data.getInstance(loader);
     try{candidate.getConstructor(android.content.Context.class);candidate.getMethod("setView",android.view.View.class);candidate.getMethod("setTitle",CharSequence.class);
      if(android.app.Dialog.class.isAssignableFrom(candidate.getMethod("create").getReturnType()))builders.add(candidate.getName());
     }catch(ReflectiveOperationException ignored){}
    }
    if(builders.size()==1)out.put("dialogBuilder",builders.get(0));else Log.e(Entry.TAG,"DIALOG_BUILDER_AMBIGUOUS "+builders);
    NativeDialogs.builderClass=out.get("dialogBuilder");
    find(bridge,loader,out,"right","SpruceSettingsActivityLog",true);
    find(bridge,loader,out,"left","ActionButtonSettingsActivityLog",true);
   }else find(bridge,loader,out,"controller","magic_cube_key",false);
  }
  props.clear();props.setProperty("stamp",stamp);for(Map.Entry<String,String> e:out.entrySet())props.setProperty(e.getKey(),e.getValue());
  if(!out.isEmpty())try{cache.getParentFile().mkdirs();File tmp=new File(cache+".tmp");try(OutputStream stream=new FileOutputStream(tmp)){props.store(stream,"DexKit structural feature cache");}if(!tmp.renameTo(cache))tmp.delete();}catch(Exception e){Log.w(Entry.TAG,"cache write",e);}
  Log.i(Entry.TAG,"DEXKIT_SCAN "+out+" elapsed="+(android.os.SystemClock.uptimeMillis()-start));return out;
 }
 static void find(DexKitBridge b,ClassLoader loader,Map<String,String> out,String role,String feature,boolean activity)throws Exception{
  List<String> candidates=new ArrayList<>();
  for(ClassData data:b.findClass(FindClass.create().matcher(ClassMatcher.create().usingStrings(feature)))){
   Class<?> c=data.getInstance(loader);
   if(activity){if(Activity.class.isAssignableFrom(c))candidates.add(c.getName());}
   else for(java.lang.reflect.Method m:c.getDeclaredMethods())if(m.getName().equals("displayPreference")&&m.getParameterCount()==1&&m.getParameterTypes()[0].getName().equals("androidx.preference.PreferenceScreen")){candidates.add(c.getName());break;}
  }
  if(candidates.size()==1)out.put(role,candidates.get(0));else Log.w(Entry.TAG,"DEXKIT_AMBIGUOUS role="+role+" count="+candidates.size()+" candidates="+candidates);
 }
}
