package dev.keylab.nativepages;
/** Fixed MT terminal layout: do not copy executables or access user terminal data. */
final class MtShell {
 static final String ID="mt",PREFIX="/data/user/0/bin.mt.plus/files/term";
 static String launch(ShellSpec s,String args){
  if(!s.root)throw new IllegalArgumentException("MT Bash 位于 MT 私有目录，请选择 Root · su 执行身份");
  // Root can see a different mount namespace. Enter init's mount namespace explicitly.
  String inner="export PREFIX="+ShellSpec.quote(PREFIX)+"; export PATH=\"$PREFIX/bin:/system/bin:/system/xbin:$PATH\"; export LD_LIBRARY_PATH=\"$PREFIX/lib${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}\"; "+
   "test -x \"$PREFIX/bin/bash\" || { echo 'MT Bash not installed: open MT terminal to install runtime' >&2; exit 126; }; "+
   "exec \"$PREFIX/bin/bash\" --noprofile --norc "+args;
  return "exec /system/bin/nsenter -t 1 -m -- /system/bin/sh -c "+ShellSpec.quote(inner);
 }
}
