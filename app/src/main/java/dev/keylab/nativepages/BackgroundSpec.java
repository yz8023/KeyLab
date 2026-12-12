package dev.keylab.nativepages;
import android.app.*;import android.content.*;import android.widget.*;
import org.json.*;
final class BackgroundSpec {
 static boolean configurable(String id){return "BACKGROUND_CURRENT_APP".equals(id)||"TOGGLE_CURRENT_APP_BACKGROUND".equals(id);}
 static boolean exclude(String arg){if(arg==null||arg.isEmpty())return false;try{return new JSONObject(arg).optBoolean("hideRecents",false);}catch(Exception e){return false;}}
 static String encode(boolean hide){try{return new JSONObject().put("keylabBackground",1).put("hideRecents",hide).toString();}catch(Exception e){throw new IllegalStateException(e);}}
 static void show(Activity a,SharedPreferences p,String key,String id,Runnable refresh){
  NativeDialogs builder=NativeDialogs.builder(a);Context ui=builder.context;
  LinearLayout box=ShellEditor.column(ui);int pad=Pages.dp(ui,20);box.setPadding(pad,0,pad,pad);
  ShellEditor.note(ui,box,"直接将原任务转到后台，不经过小窗，不结束应用。恢复时使用“恢复后台应用到前台”或切换动作。");
  boolean old=id.equals(Actions.read(a,key,""))&&exclude(Actions.read(a,key+".arg",""));
  CheckBox hide=new CheckBox(ui);hide.setText("同时从最近任务中隐藏");hide.setChecked(old);ShellEditor.control(ui,hide);box.addView(hide);
  ShellEditor.note(ui,box,"默认保留最近任务卡片。开启后，通过按键恢复会重新显示卡片；后台应用仍可能被系统回收。恢复记录会保留至本次开机结束。");
  builder.setTitle("应用转后台设置").setView(box).setPositiveButton("保存",(d,w)->Pages.save(a,p,key,id,encode(hide.isChecked()),refresh)).setNegativeButton("取消",null).show();
 }
}
