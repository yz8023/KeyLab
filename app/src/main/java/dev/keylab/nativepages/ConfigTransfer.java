package dev.keylab.nativepages;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
final class ConfigTransfer {
 static final int LIMIT=1048576;
 static final String[] KEYS={"left.single","left.double","left.long","right.single","right.double","right.long"};
 static JSONObject validate(String text)throws Exception{
  JSONObject j=new JSONObject(text);if(!"KeyLabNativePages".equals(j.optString("format"))||j.optInt("schema")!=1)throw new Exception("配置格式或版本不匹配");
  JSONObject slots=j.getJSONObject("slots");if(slots.length()!=6)throw new Exception("需要完整的六项按压配置");
  Set<String> supported=new HashSet<>(Arrays.asList(Pages.IDS));
  for(String k:KEYS){JSONObject v=slots.getJSONObject(k);Object id=v.get("action"),arg=v.get("arg");if(!(id instanceof String)||!(arg instanceof String)||!supported.contains(id)||!Actions.normalize(k,(String)id).equals(id))throw new Exception("配置动作无效："+k);if(((String)arg).length()>65536)throw new Exception("参数过长："+k);}
  return j;
 }
 static String command(String...args)throws Exception{java.lang.Process p=new ProcessBuilder(args).redirectErrorStream(true).start();String output=read(p.getInputStream());if(!p.waitFor(10,java.util.concurrent.TimeUnit.SECONDS)){p.destroyForcibly();throw new Exception("settings timeout");}if(p.exitValue()!=0)throw new Exception("settings command failed");return output.endsWith("\n")?output.substring(0,output.length()-1):output;}
 static String get(String key)throws Exception{String v=command("/system/bin/settings","--user","0","get","system",key);return "null".equals(v)?null:v;}
 static boolean put(String key,String value)throws Exception{if(value==null)command("/system/bin/settings","--user","0","delete","system",key);else command("/system/bin/settings","--user","0","put","system",key,value);return true;}
 static JSONObject snapshot(Context c)throws Exception{
  JSONObject slots=new JSONObject();for(String k:KEYS){String id=get("keylab_native_"+k),arg=get("keylab_native_"+k+".arg");if(id==null)id=k.endsWith("single")?"ORIGINAL":"NONE";slots.put(k,new JSONObject().put("action",Actions.normalize(k,id)).put("arg",arg==null?"":arg));}
  return new JSONObject().put("format","KeyLabNativePages").put("schema",1).put("version","0.4.4").put("slots",slots);
 }
 static String read(InputStream in)throws Exception{try(InputStream stream=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=stream.read(b))!=-1){if(out.size()+n>LIMIT)throw new Exception("配置文件超过1MB");out.write(b,0,n);}return out.toString("UTF-8");}}
 static void write(File f,String text)throws Exception{try(FileOutputStream out=new FileOutputStream(f)){out.write(text.getBytes(StandardCharsets.UTF_8));}}
 static String root(ActivityBridge a,String op,File f)throws Exception{return a.run(op,f);}
 interface ActivityBridge{String run(String op,File f)throws Exception;}
 public static void main(String[] args)throws Exception{
  if(args.length!=2)throw new IllegalArgumentException("operation path");
  Class<?> vm=Class.forName("dalvik.system.VMRuntime");WindowActions.call(vm.getMethod("getRuntime").invoke(null),"setHiddenApiExemptions",(Object)new String[]{"L"});
  Looper.prepareMainLooper();Context c=null;File f=new File(args[1]);
  if("export".equals(args[0])){write(f,snapshot(c).toString(2));System.out.println("CONFIG_EXPORT_OK");return;}
  JSONObject j=validate(read(new FileInputStream(f)));if("validate".equals(args[0])){System.out.println("CONFIG_VALIDATE_OK");return;}
  if(!"import".equals(args[0]))throw new IllegalArgumentException("operation");
  LinkedHashMap<String,String> before=new LinkedHashMap<>(),after=new LinkedHashMap<>();
  for(String k:KEYS){JSONObject v=j.getJSONObject("slots").getJSONObject(k);after.put("keylab_native_"+k,v.getString("action"));after.put("keylab_native_"+k+".arg",v.getString("arg"));}
  for(String k:after.keySet())before.put(k,get(k));
  try{for(Map.Entry<String,String> e:after.entrySet()){if(!put(e.getKey(),e.getValue()))throw new Exception("写入失败");}for(Map.Entry<String,String> e:after.entrySet())if(!e.getValue().equals(get(e.getKey())))throw new Exception("回读校验失败");}
  catch(Exception e){boolean restored=true;for(Map.Entry<String,String> old:before.entrySet())try{restored &= put(old.getKey(),old.getValue());}catch(Exception x){restored=false;}throw new Exception("导入失败，回滚="+restored,e);}
  System.out.println("CONFIG_IMPORT_OK");
 }
}
