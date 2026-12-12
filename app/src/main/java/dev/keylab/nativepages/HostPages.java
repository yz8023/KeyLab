package dev.keylab.nativepages;
import android.app.*;import android.content.*;import android.util.Log;
/** Only pages launched explicitly from the module are ephemeral. */
final class HostPages {
 static final String EXTRA="dev.keylab.FROM_MODULE";
 static boolean owned(Activity a){return a.getIntent()!=null&&a.getIntent().getBooleanExtra(EXTRA,false)&&a.getClass().getName().endsWith("sprucekey.SpruceSettingsActivity");}
 static void mount(Activity a){if(!owned(a))return;try{
  for(ActivityManager.AppTask task:a.getSystemService(ActivityManager.class).getAppTasks())if(task.getTaskInfo().taskId==a.getTaskId()){task.setExcludeFromRecents(true);break;}
  Log.i("KeyLabHost","MODULE_PAGE task="+a.getTaskId()+" excluded=true");
 }catch(Exception e){Log.e("KeyLabHost","exclude module page",e);}}
 static void stopped(Activity a){
  if(!owned(a)||a.isChangingConfigurations()||ShellEditor.pending.containsKey(a))return;
  a.getWindow().getDecorView().post(()->{if(a.isChangingConfigurations()||a.isDestroyed()||ShellEditor.pending.containsKey(a))return;
   if(a.isTaskRoot()){Log.i("KeyLabHost","REMOVE_MODULE_TASK task="+a.getTaskId());a.finishAndRemoveTask();}
   else if(!a.isFinishing())a.finish();
  });
 }
}
