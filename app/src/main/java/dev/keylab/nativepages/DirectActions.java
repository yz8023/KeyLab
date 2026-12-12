package dev.keylab.nativepages;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
final class DirectActions {
 static Intent recordingIntent(Context c){
  for(String pkg:new String[]{"com.coloros.soundrecorder","com.oneplus.soundrecorder"}){
   Intent i=new Intent("oplus.intent.action.START_RECORD_FROM_CUBE_BUTTON").setPackage(pkg);
   ResolveInfo found=c.getPackageManager().resolveActivity(i,PackageManager.MATCH_DEFAULT_ONLY);
   if(found!=null&&found.activityInfo.enabled)return i.setComponent(new ComponentName(found.activityInfo.packageName,found.activityInfo.name));
  }
  throw new IllegalStateException("Recorder direct entry unavailable");
 }
 static Intent common(Context c,String arg){
  switch(arg){
   case "微信付款码":case "微信扫一扫":return new Intent("com.tencent.mm.ui.ShortCutDispatchAction").setComponent(new ComponentName("com.tencent.mm","com.tencent.mm.ui.ShortCutDispatchActivity")).putExtra("LauncherUI.Shortcut.LaunchType",arg.equals("微信付款码")?"launch_type_offline_wallet":"launch_type_scan_qrcode").putExtra("LauncherUI.From.Scaner.Shortcut",false).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
   case "支付宝付款码":return new Intent(Intent.ACTION_VIEW,Uri.parse("alipays://platformapi/startapp?saId=20000056")).setPackage("com.eg.android.AlipayGphone");
   case "支付宝收款码":return new Intent(Intent.ACTION_VIEW,Uri.parse("alipays://platformapi/startapp?appId=20000123")).setPackage("com.eg.android.AlipayGphone");
   case "支付宝扫一扫":return new Intent(Intent.ACTION_VIEW,Uri.parse("alipays://platformapi/startapp?saId=10000007")).setPackage("com.eg.android.AlipayGphone");
   case "小布记忆":return new Intent().setComponent(new ComponentName("com.oplus.aimemory","com.oplus.aimemory.MainActivity"));
   case "一键闪记":flashNotes(c);return null;
   default:throw new IllegalArgumentException("Unknown common action: "+arg);
  }
 }
 static void flashNotes(Context c){
  String[][] candidates={{"com.oplus.gleanerservice","com.oplus.gleanerservice.flashnotes.business.service.DataCollectService","oplus.gleanerservice.intent.action.COLLECT_DATA"},{"com.coloros.colordirectservice","com.oplus.directservice.flashnotes.business.service.DataCollectService","coloros.colordirectservice.intent.action.COLLECT_DATA"}};
  for(String[] candidate:candidates){
   Intent i=new Intent(candidate[2]).setComponent(new ComponentName(candidate[0],candidate[1])).putExtra("triggerType",1).putExtra("longPressEventType",0);
   ResolveInfo found=c.getPackageManager().resolveService(i,PackageManager.MATCH_ALL);
   if(found==null||!found.serviceInfo.enabled)continue;
   if(c.startForegroundService(i)==null)throw new IllegalStateException("Flash notes service rejected");
   return;
  }
  throw new IllegalStateException("Flash notes direct service unavailable");
 }
 static void shortcut(Context c,String tag){
  if(tag==null||tag.trim().isEmpty())throw new IllegalArgumentException("Empty shortcut tag");
  String authority="com.coloros.shortcuts.basecard.provider.FunctionSpecProvider";
  if(c.getPackageManager().resolveContentProvider(authority,0)==null)throw new IllegalStateException("Shortcut provider unavailable");
  Bundle extras=new Bundle();extras.putString("tag",tag.trim());extras.putString("widgetCode","");
  Bundle response=c.getContentResolver().call(Uri.parse("content://"+authority),"execute_one_shortcut",null,extras);
  Log.i(Entry.TAG,"SHORTCUT_REQUEST_SENT response="+(response==null?"null":response.keySet()));
 }
}
