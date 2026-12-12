package dev.keylab.nativepages;
import android.app.*;
import android.content.*;
import android.view.View;
import android.widget.Button;
import android.util.Log;
final class NativeDialogs {
 static volatile String builderClass;
 final Object builder; final Context context;
 NativeDialogs(Context c){Object b;
  try{String name=builderClass;if(name==null)throw new ClassNotFoundException("DexKit dialog builder not resolved");b=c.getClassLoader().loadClass(name).getConstructor(Context.class).newInstance(c);Log.i(Entry.TAG,"NATIVE_DIALOG_BUILDER "+name);}
  catch(Exception e){Log.w(Entry.TAG,"NATIVE_DIALOG_FALLBACK",e);b=new AlertDialog.Builder(c,android.R.style.Theme_DeviceDefault_Dialog_Alert);}
  builder=b;try{context=(Context)b.getClass().getMethod("getContext").invoke(b);}catch(Exception e){throw new IllegalStateException(e);}
 }
 static NativeDialogs builder(Context c){return new NativeDialogs(c);}
 NativeDialogs invoke(String name,Class<?>[] types,Object... args){try{builder.getClass().getMethod(name,types).invoke(builder,args);return this;}catch(Exception e){throw new IllegalStateException(name,e);}}
 NativeDialogs setTitle(CharSequence t){return invoke("setTitle",new Class[]{CharSequence.class},t);}
 NativeDialogs setView(View v){return invoke("setView",new Class[]{View.class},v);}
 NativeDialogs setPositiveButton(CharSequence s,DialogInterface.OnClickListener l){return invoke("setPositiveButton",new Class[]{CharSequence.class,DialogInterface.OnClickListener.class},s,l);}
 NativeDialogs setNegativeButton(CharSequence s,DialogInterface.OnClickListener l){return invoke("setNegativeButton",new Class[]{CharSequence.class,DialogInterface.OnClickListener.class},s,l);}
 NativeDialogs setNeutralButton(CharSequence s,DialogInterface.OnClickListener l){return invoke("setNeutralButton",new Class[]{CharSequence.class,DialogInterface.OnClickListener.class},s,l);}
 Dialog create(){try{return (Dialog)builder.getClass().getMethod("create").invoke(builder);}catch(Exception e){throw new IllegalStateException(e);}}
 Dialog show(){Dialog d=create();d.show();return d;}
 static Button button(Dialog d,int which){int id=which==-1?android.R.id.button1:which==-2?android.R.id.button2:android.R.id.button3;Button b=d.findViewById(id);if(b==null)throw new IllegalStateException("Dialog button missing: "+which);return b;}
}
