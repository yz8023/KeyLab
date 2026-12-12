package dev.keylab.nativepages;
import org.json.*;
public class ModelProbe {
 public static void main(String[] args)throws Exception{
  if(BackgroundSpec.exclude(""))throw new Exception("legacy default");
  if(!BackgroundSpec.exclude(BackgroundSpec.encode(true)))throw new Exception("hide roundtrip");
  if(BackgroundSpec.exclude(BackgroundSpec.encode(false)))throw new Exception("keep roundtrip");
  for(boolean value:new boolean[]{false,true}){
   JSONObject slots=new JSONObject();for(String k:ConfigTransfer.KEYS)slots.put(k,new JSONObject().put("action","BACKGROUND_CURRENT_APP").put("arg",BackgroundSpec.encode(value)));
   String json=new JSONObject().put("format","KeyLabNativePages").put("schema",1).put("slots",slots).toString();
   JSONObject parsed=ConfigTransfer.validate(json);for(String k:ConfigTransfer.KEYS)if(BackgroundSpec.exclude(parsed.getJSONObject("slots").getJSONObject(k).getString("arg"))!=value)throw new Exception("backup roundtrip");
  }
  ShellSpec s=new ShellSpec();s.interpreter="mt";s.command="printf x";
  boolean rejected=false;try{s.launch(false);}catch(IllegalArgumentException expected){rejected=true;}if(!rejected)throw new Exception("MT must require root");
  s.root=true;String launch=s.launch(false);if(!launch.contains("nsenter")||!launch.contains("--noprofile --norc"))throw new Exception("MT command");
  s.file="/data/local/tmp/keylab-mt044.sh";if(!s.launch(true).contains(s.file))throw new Exception("MT script");
  if(!"mt".equals(ShellSpec.parse(s.encode(),true).interpreter))throw new Exception("shell roundtrip");
  System.out.println("MODEL_PROBE_OK background defaults/options/config backup + MT root/command/script/roundtrip");
 }
}
