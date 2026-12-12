package dev.keylab.nativepages;
import org.json.JSONObject;
final class ShellSpec {
 String command="",file="",interpreter="/system/bin/sh",cwd="/storage/emulated/0",env="";boolean root=false,receipt=true;int timeout=30;
 static ShellSpec parse(String text,boolean script){ShellSpec s=new ShellSpec();try{JSONObject j=new JSONObject(text);if(j.optInt("keylabShell")!=1)throw new IllegalArgumentException();s.command=j.optString("command");s.file=j.optString("file");s.interpreter=j.optString("interpreter","/system/bin/sh");s.cwd=j.optString("cwd","/storage/emulated/0");s.env=j.optString("env");s.root=j.optBoolean("root");s.receipt=j.optBoolean("receipt",true);s.timeout=Math.max(1,Math.min(600,j.optInt("timeout",30)));}catch(Exception e){if(script)s.file=text;else s.command=text;}return s;}
 String encode(){try{return new JSONObject().put("keylabShell",1).put("command",command).put("file",file).put("interpreter",interpreter).put("cwd",cwd).put("env",env).put("root",root).put("receipt",receipt).put("timeout",timeout).toString();}catch(Exception e){throw new IllegalStateException(e);}}
 static String quote(String s){return "'"+s.replace("'","'\\''")+"'";}
 String launch(boolean script){
  if(!MtShell.ID.equals(interpreter)&&(!interpreter.startsWith("/")||interpreter.indexOf('\n')>=0))throw new IllegalArgumentException("解释器需要绝对路径");
  StringBuilder b=new StringBuilder("export PATH=/system/bin:/system/xbin:/vendor/bin:$PATH; ");
  for(String line:env.split("\\r?\\n")){if(line.trim().isEmpty())continue;int at=line.indexOf('=');if(at<1||!line.substring(0,at).matches("[A-Za-z_][A-Za-z0-9_]*"))throw new IllegalArgumentException("环境变量格式为 NAME=value");b.append("export ").append(line.substring(0,at)).append('=').append(quote(line.substring(at+1))).append("; ");}
  if(!cwd.trim().isEmpty())b.append("cd ").append(quote(cwd.trim())).append(" || exit 125; ");
  if(script){if(!file.startsWith("/")||!file.endsWith(".sh"))throw new IllegalArgumentException("脚本需要 .sh 文件绝对路径");b.append("test -f ").append(quote(file)).append(" || { printf '%s\\n' 'Script file missing' >&2; exit 126; }; ");}
  if(MtShell.ID.equals(interpreter)){b.append(MtShell.launch(this,script?quote(file):"-c "+quote(command)));return b.toString();}
  b.append("exec ").append(quote(interpreter));if(new java.io.File(interpreter).getName().equals("busybox"))b.append(" ash");b.append(script?" "+quote(file):" -c "+quote(command));return b.toString();
 }
 String summary(boolean script){return (root?"Root":"手势服务")+" · "+(MtShell.ID.equals(interpreter)?"MT Bash":interpreter)+"\n"+(script?file:command.replace('\n',' '));}
}
