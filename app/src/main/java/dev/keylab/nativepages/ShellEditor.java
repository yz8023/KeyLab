package dev.keylab.nativepages;
import android.app.*;
import android.content.*;
import android.os.*;
import android.widget.*;
import java.io.*;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.concurrent.*;
final class ShellEditor {
 static final int PICK=0x4b53;static final Map<Activity,Pending> pending=new WeakHashMap<>();
 static final ExecutorService imports=Executors.newSingleThreadExecutor();
 static final class Pending{final WeakReference<EditText> input;Pending(EditText v){input=new WeakReference<>(v);}}
 static boolean dark(Context c){return (c.getResources().getConfiguration().uiMode&48)==32;}
 static int color(Context c,int attr,int fallback){android.util.TypedValue v=new android.util.TypedValue();if(c.getTheme().resolveAttribute(attr,v,true)){
  if(v.resourceId!=0)try{return c.getColorStateList(v.resourceId).getDefaultColor();}catch(Exception ignored){}
  if(v.type>=android.util.TypedValue.TYPE_FIRST_COLOR_INT&&v.type<=android.util.TypedValue.TYPE_LAST_COLOR_INT)return v.data;
 }return fallback;}
 static int nativeColor(Context c,String name,int fallback){int id=c.getResources().getIdentifier(name,"attr",c.getPackageName());return id==0?fallback:color(c,id,fallback);}
 static int ink(Context c){return nativeColor(c,"couiColorLabelPrimary",dark(c)?0xffeeeeee:0xff1c1c1e);}
 static int secondary(Context c){return nativeColor(c,"couiColorLabelSecondary",dark(c)?0xffaaaaaa:0xff66666b);}
 static int fill(Context c){return nativeColor(c,"couiColorFillThin",dark(c)?0xff303034:0xfff3f3f6);}
 static int accent(Context c){return nativeColor(c,"couiColorPrimary",dark(c)?0xff8eafff:0xff3568d4);}
 static void control(Context c,android.widget.CompoundButton v){v.setTextColor(ink(c));v.setButtonTintList(new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{accent(c),secondary(c)}));}
 static LinearLayout column(Context a){LinearLayout b=new LinearLayout(a);b.setOrientation(1);return b;}
 static void note(Context a,LinearLayout b,String text){TextView t=new TextView(a);t.setText(text);t.setTextSize(12);t.setTextColor(secondary(a));t.setPadding(0,Pages.dp(a,6),0,Pages.dp(a,8));b.addView(t);}
 static EditText field(Context a,LinearLayout box,String label,String value,int lines){
  TextView t=new TextView(a);t.setText(label);t.setTextSize(13);t.setTextColor(secondary(a));t.setPadding(0,Pages.dp(a,12),0,Pages.dp(a,6));box.addView(t);
  EditText v=new EditText(a);v.setText(value);v.setTextSize(15);v.setTextColor(ink(a));v.setHintTextColor(secondary(a));v.setBackgroundTintList(null);v.setMinLines(lines);v.setMaxLines(lines==1?1:10);v.setSingleLine(lines==1);v.setGravity(android.view.Gravity.TOP);v.setPadding(Pages.dp(a,12),Pages.dp(a,12),Pages.dp(a,12),Pages.dp(a,12));
  android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setColor(fill(a));bg.setCornerRadius(Pages.dp(a,12));bg.setStroke(Pages.dp(a,1),nativeColor(a,"couiColorDivider",dark(a)?0xff424247:0xffe3e3e8));v.setBackground(bg);box.addView(v,new LinearLayout.LayoutParams(-1,-2));return v;
 }
 static Button button(Context a,String title){Button b=new Button(a,null,android.R.attr.borderlessButtonStyle);b.setText(title);b.setTextColor(accent(a));b.setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_NONE);b.setTextSize(14);b.setAllCaps(false);b.setMinHeight(Pages.dp(a,44));return b;}
 static void show(Activity a,SharedPreferences p,String key,boolean script,Runnable refresh){
  NativeDialogs nativeBuilder=NativeDialogs.builder(a);Context ui=nativeBuilder.context;
  String selected=Actions.read(a,key,"NONE");ShellSpec old=(selected.equals("SHELL_COMMAND")||selected.equals("SHELL_SCRIPT"))?ShellSpec.parse(Actions.read(a,key+".arg",p.getString(key+".arg","")),script):new ShellSpec();
  LinearLayout box=column(ui);int pad=Pages.dp(a,20);box.setPadding(pad,0,pad,pad);ScrollView scroll=new ScrollView(ui);scroll.setFillViewport(false);scroll.addView(box);
  note(ui,box,script?"填写原文件路径，或通过系统文件选择器导入副本。":"保存后由实体按键直接执行；测试执行不会修改已保存的配置。");
  EditText content=field(ui,box,script?"脚本路径":"命令内容",script?old.file:old.command,script?1:5);content.setHint(script?"/storage/emulated/0/Download/example.sh":"输入 Shell 命令，支持多行");content.setTypeface(android.graphics.Typeface.MONOSPACE);content.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS|(script?0:android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE));
  LinearLayout tools=new LinearLayout(ui);box.addView(tools);
  Button paste=button(ui,"粘贴");tools.addView(paste);paste.setOnClickListener(v->{android.content.ClipboardManager cm=(android.content.ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);if(cm.hasPrimaryClip()&&cm.getPrimaryClip().getItemCount()>0)content.setText(cm.getPrimaryClip().getItemAt(0).coerceToText(a));});
  if(script){Button choose=button(ui,"选择 .sh 文件");tools.addView(choose);choose.setOnClickListener(v->{try{pending.put(a,new Pending(content));a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),PICK);}catch(Exception e){pending.remove(a);Toast.makeText(a,e.getMessage(),1).show();}});}
  else {Button expand=button(ui,"展开编辑");tools.addView(expand);expand.setOnClickListener(v->{LinearLayout editor=column(ui);editor.setPadding(pad,0,pad,pad);EditText large=field(ui,editor,"多行命令",content.getText().toString(),12);large.setTypeface(android.graphics.Typeface.MONOSPACE);large.setMaxLines(24);NativeDialogs.builder(a).setTitle("编辑 Shell 命令").setView(editor).setPositiveButton("完成",(d,w)->content.setText(large.getText())).setNegativeButton("取消",null).show();});}
  TextView identityLabel=new TextView(ui);identityLabel.setText("执行身份");identityLabel.setTextColor(secondary(ui));identityLabel.setPadding(0,Pages.dp(a,12),0,0);box.addView(identityLabel);
  final boolean[] rootSelected={old.root},receiptSelected={old.receipt};
  LinearLayout identity=new LinearLayout(ui);identity.setPadding(0,Pages.dp(a,8),0,Pages.dp(a,8));box.addView(identity);
  Button service=button(ui,"手势服务"),root=button(ui,"Root · su");identity.addView(service,new LinearLayout.LayoutParams(0,Pages.dp(a,48),1));identity.addView(root,new LinearLayout.LayoutParams(0,Pages.dp(a,48),1));
  Runnable updateIdentity=()->{for(int index=0;index<2;index++){Button item=index==0?service:root;boolean checked=rootSelected[0]==(index==1);android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setColor(checked?fill(ui):android.graphics.Color.TRANSPARENT);bg.setCornerRadius(Pages.dp(a,10));bg.setStroke(Pages.dp(a,1),checked?accent(ui):fill(ui));item.setBackground(bg);item.setTextColor(checked?accent(ui):ink(ui));item.setTextSize(15);item.setContentDescription(item.getText()+(checked?"，已选":"，未选"));}};
  service.setOnClickListener(v->{rootSelected[0]=false;updateIdentity.run();});root.setOnClickListener(v->{rootSelected[0]=true;updateIdentity.run();});updateIdentity.run();
  Button receipt=button(ui,"");box.addView(receipt,new LinearLayout.LayoutParams(-1,Pages.dp(a,48)));Runnable updateReceipt=()->{receipt.setText("实时执行回执   "+(receiptSelected[0]?"已开启":"已关闭"));receipt.setTextColor(ink(ui));receipt.setGravity(android.view.Gravity.CENTER_VERTICAL|android.view.Gravity.START);};receipt.setOnClickListener(v->{receiptSelected[0]=!receiptSelected[0];updateReceipt.run();});updateReceipt.run();
  Button advancedToggle=button(ui,"高级设置  ▾");box.addView(advancedToggle);LinearLayout advanced=column(ui);box.addView(advanced);
  EditText interpreter=field(ui,advanced,"解释器绝对路径 / MT 预设",old.interpreter,1);interpreter.setHint("/system/bin/sh");
  LinearLayout presets=new LinearLayout(ui);advanced.addView(presets);Button system=button(ui,"系统 sh"),busybox=button(ui,"BusyBox"),mt=button(ui,"MT Bash");presets.addView(system);presets.addView(busybox);presets.addView(mt);mt.setOnClickListener(v->{interpreter.setText(MtShell.ID);rootSelected[0]=true;updateIdentity.run();Toast.makeText(a,"MT Bash 使用 Root，需先在 MT 管理器安装终端环境",1).show();});system.setOnClickListener(v->interpreter.setText("/system/bin/sh"));busybox.setOnClickListener(v->interpreter.setText("/data/adb/magisk/busybox"));
  note(ui,advanced,"直接执行解释器，不打开终端界面。MT Bash 需先安装 MT 终端环境，选中预设会切换 Root 身份；BusyBox 自动使用 ash。");
  EditText cwd=field(ui,advanced,"工作目录",old.cwd,1),env=field(ui,advanced,"环境变量 · 每行 NAME=value",old.env,2),timeout=field(ui,advanced,"超时秒数 · 1–600",String.valueOf(old.timeout),1);timeout.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
  advanced.setVisibility(android.view.View.GONE);advancedToggle.setOnClickListener(v->{boolean open=advanced.getVisibility()!=android.view.View.VISIBLE;advanced.setVisibility(open?android.view.View.VISIBLE:android.view.View.GONE);advancedToggle.setText(open?"收起高级设置  ▴":"高级设置  ▾");scroll.getLayoutParams().height=android.view.ViewGroup.LayoutParams.WRAP_CONTENT;scroll.requestLayout();});
  LinearLayout actions=new LinearLayout(ui);box.addView(actions);Button test=button(ui,"测试执行"),last=button(ui,"上次回执");actions.addView(test,new LinearLayout.LayoutParams(0,-2,1));actions.addView(last,new LinearLayout.LayoutParams(0,-2,1));last.setOnClickListener(v->ShellRunner.last(a));
  Dialog dialog=nativeBuilder.setTitle(script?"执行脚本文件":"执行 Shell 命令").setView(scroll).setPositiveButton("保存",null).setNegativeButton("取消",null).create();
  java.util.function.Supplier<ShellSpec> read=()->{ShellSpec spec=new ShellSpec();String text=content.getText().toString();if(text.trim().isEmpty())throw new IllegalArgumentException(script?"请选择脚本或填写路径":"请输入命令");if(script)spec.file=text.trim();else spec.command=text;spec.root=rootSelected[0];spec.interpreter=interpreter.getText().toString().trim();spec.cwd=cwd.getText().toString().trim();spec.env=env.getText().toString();try{spec.timeout=Integer.parseInt(timeout.getText().toString());}catch(NumberFormatException e){throw new IllegalArgumentException("超时请输入1–600的整数");}if(spec.timeout<1||spec.timeout>600)throw new IllegalArgumentException("超时范围1–600秒");spec.receipt=receiptSelected[0];spec.launch(script);return spec;};
  test.setOnClickListener(v->{try{ShellSpec spec=read.get();spec.receipt=true;ShellRunner.submit(a,spec.encode(),script);}catch(Exception e){Toast.makeText(a,e.getMessage(),1).show();}});
  dialog.setOnShowListener(d->{dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);int height=(int)(a.getResources().getDisplayMetrics().heightPixels*.60f);int width=a.getResources().getDisplayMetrics().widthPixels-Pages.dp(a,64);box.measure(android.view.View.MeasureSpec.makeMeasureSpec(width,android.view.View.MeasureSpec.EXACTLY),android.view.View.MeasureSpec.makeMeasureSpec(0,android.view.View.MeasureSpec.UNSPECIFIED));scroll.getLayoutParams().height=Math.min(height,box.getMeasuredHeight());scroll.requestLayout();NativeDialogs.button(dialog,-1).setOnClickListener(v->{try{ShellSpec spec=read.get();Pages.save(a,p,key,script?"SHELL_SCRIPT":"SHELL_COMMAND",spec.encode(),refresh);dialog.dismiss();}catch(Exception e){Toast.makeText(a,e.getMessage(),1).show();}});});dialog.setOnDismissListener(d->pending.remove(a));dialog.show();
 }
 static boolean result(Activity a,int request,int result,Intent data){if(request!=PICK)return false;Pending selected=pending.remove(a);if(result!=Activity.RESULT_OK||selected==null||data==null||data.getData()==null)return true;
  android.net.Uri uri=data.getData();EditText input=selected.input.get();if(input==null)return true;
  Toast.makeText(a,"正在导入脚本副本…",0).show();imports.execute(()->{File output=null;try{
   String name="script.sh";
   try(android.database.Cursor cursor=a.getContentResolver().query(uri,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){
    if(cursor!=null&&cursor.moveToFirst())name=cursor.getString(0);
   }
   if(name==null||!name.toLowerCase(java.util.Locale.ROOT).endsWith(".sh"))throw new IOException("请选择 .sh 脚本文件");
   name=name.replaceAll("[^\\p{L}\\p{N}._-]","_");
   File dir=new File(a.getFilesDir(),"keylab_scripts");if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("创建脚本目录失败");
   output=new File(dir,java.util.UUID.randomUUID()+"-"+name);try(InputStream in=a.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(output)){if(in==null)throw new IOException("读取文件失败");byte[] buffer=new byte[8192];int n,total=0;while((n=in.read(buffer))!=-1){total+=n;if(total>2*1024*1024)throw new IOException("脚本上限2MiB");out.write(buffer,0,n);}}
   String path=output.getAbsolutePath();Actions.handler.post(()->{if(!a.isDestroyed()){input.setText(path);Toast.makeText(a,"已导入独立脚本副本，源文件修改不会自动同步",1).show();}});
  }catch(Exception e){if(output!=null)output.delete();Actions.handler.post(()->Toast.makeText(a,"导入失败："+e.getMessage(),1).show());}});return true;
 }
}
