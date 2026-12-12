package dev.keylab.nativepages;
import android.app.*;
import android.os.*;
import android.util.Log;
import java.lang.reflect.*;
import java.util.*;
import io.github.libxposed.api.*;
public class Entry extends XposedModule {
 static final ThreadLocal<Boolean> bypass=new ThreadLocal<>();
 static final String TAG="KeyLabNativePages";
 static final Set<Object> rightIcons=Collections.newSetFromMap(new WeakHashMap<>());
 static final Map<Object,String> routes=new WeakHashMap<>();
 final Set<Object> pending=Collections.newSetFromMap(new WeakHashMap<>());
 public void onPackageReady(XposedModuleInterface.PackageReadyParam p){
  try{
   if(!"com.oplus.gesture".equals(p.getPackageName())&&!"com.android.settings".equals(p.getPackageName()))return;
   Map<String,String> targets=DexResolver.resolve(p.getApplicationInfo(),getModuleApplicationInfo(),p.getClassLoader());
   hook(Application.class.getDeclaredMethod("onCreate")).intercept(c->{Object r=c.proceed();try{RuntimeStatus.install((Application)c.getThisObject());}catch(Throwable e){Log.e(TAG,"status receiver",e);}return r;});
   if("com.oplus.gesture".equals(p.getPackageName())){
    hook(Application.class.getDeclaredMethod("onCreate")).intercept(chain->{Object value=chain.proceed();Application app=(Application)chain.getThisObject();if("com.oplus.gesture".equals(Application.getProcessName())){PressureMode.start(app);WindowActions.install(app);}
     app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks(){
      public void onActivityCreated(Activity a,Bundle b){}public void onActivityStarted(Activity a){}public void onActivityResumed(Activity a){}
      public void onActivityPaused(Activity a){}public void onActivitySaveInstanceState(Activity a,Bundle b){}public void onActivityDestroyed(Activity a){}
      public void onActivityPostResumed(Activity a){mountKeyPage(a,targets);}
      public void onActivityStopped(Activity a){HostPages.stopped(a);}
     });return value;});
    // A singleTop host retains its original Intent. Recreate only when switching side,
    // otherwise already-mounted preferences would still write the previous side's keys.
    Class<?> routeClass=p.getClassLoader().loadClass(targets.get("right"));Method newIntent=null;
    for(Class<?> k=routeClass;k!=null;k=k.getSuperclass()){try{newIntent=k.getDeclaredMethod("onNewIntent",android.content.Intent.class);break;}catch(NoSuchMethodException ignored){}}
    if(newIntent!=null)hook(newIntent).intercept(c->{Object result=c.proceed();Activity a=(Activity)c.getThisObject();android.content.Intent incoming=(android.content.Intent)c.getArg(0);
     if(a.getClass().getName().equals(targets.get("right"))){String side=incoming.getStringExtra("dev.keylab.PAGE_SIDE");if("left".equals(side)||"right".equals(side)){
      String old=a.getIntent().getStringExtra("dev.keylab.PAGE_SIDE");a.setIntent(new android.content.Intent(incoming));
      if(!side.equals(old)){Log.i(TAG,"PAGE_SIDE_RECREATE from="+old+" to="+side);a.recreate();}
     }}return result;});
    Method result=Activity.class.getDeclaredMethod("onActivityResult",int.class,int.class,android.content.Intent.class);
    hook(result).intercept(c->{if(ShellEditor.result((Activity)c.getThisObject(),(Integer)c.getArg(0),(Integer)c.getArg(1),(android.content.Intent)c.getArg(2)))return null;return c.proceed();});
    String observer=targets.get("observer");
    if(observer!=null){Method event=p.getClassLoader().loadClass(observer).getDeclaredMethod("onKeyEvent",android.view.KeyEvent.class);
     hook(event).intercept(chain->{android.view.KeyEvent key=(android.view.KeyEvent)chain.getArg(0);Object receiver=chain.getThisObject();android.content.Context context=Actions.context(receiver);
      // Copy event and call the hooked method later under a reentry guard if native single is delayed.
      Runnable nativeCall=()->{try{bypass.set(true);event.invoke(receiver,new android.view.KeyEvent(key));}catch(Throwable e){Log.e(TAG,"native replay",e);}finally{bypass.remove();}};
      if(Boolean.TRUE.equals(bypass.get()))return chain.proceed();
      if(Actions.intercept(context,key,nativeCall))return null;return chain.proceed();});
     Log.i(TAG,"KEY_HOOK_OK "+observer);
    }else Log.e(TAG,"KEY_HOOK_MISSING");
    Log.i(TAG,"gesture lifecycle hook installed");
   }else if("com.android.settings".equals(p.getPackageName())){
    hook(Activity.class.getDeclaredMethod("onPostResume")).intercept(c->{Object result=c.proceed();Activity a=(Activity)c.getThisObject();a.getWindow().getDecorView().postDelayed(()->scanScreens(a),400);return result;});
    Class<?> preference=p.getClassLoader().loadClass("androidx.preference.Preference");
    for(Method click:preference.getDeclaredMethods())if(click.getName().equals("performClick")&&click.getParameterCount()==0)hook(click).intercept(c->{Object pref=c.getThisObject();int role=kind(pref);if(role==1||role==2){android.content.Context context=(android.content.Context)call(pref,"getContext");openKeyPage(context,role==2?"right":"left");return null;}return c.proceed();});
    Class<?> group=p.getClassLoader().loadClass("androidx.preference.PreferenceGroup");
    for(Method m:group.getDeclaredMethods())if(m.getName().equals("addPreference")||m.getName().equals("onAttached"))hook(m).intercept(c->{Object r=c.proceed();schedule(c.getThisObject());return r;});
    String controller=targets.get("controller");if(controller==null){Log.w(TAG,"No unique DexKit settings controller; generic preference ordering remains active");return;}
    Class<?> ctrl=p.getClassLoader().loadClass(controller);
    for(Method m:ctrl.getDeclaredMethods())if(m.getName().equals("displayPreference"))hook(m).intercept(c->{Object r=c.proceed();schedule(c.getArg(0));return r;});
    Log.i(TAG,"settings ordering hook installed");
   }
  }catch(Throwable e){Log.e(TAG,"install",e);}
 }
 void mountKeyPage(Activity a,Map<String,String> targets){
  String n=a.getClass().getName();if(!n.equals(targets.get("right"))&&!n.equals(targets.get("left")))return;
  a.getWindow().getDecorView().post(()->{try{if(a.isFinishing()||a.isDestroyed())return;if(n.equals(targets.get("left"))){openKeyPage(a,"left");a.finish();return;}
   String side=a.getIntent().getStringExtra("dev.keylab.PAGE_SIDE");Pages.mount(a,"left".equals(side)?"left":"right");
  }catch(Throwable e){Log.e(TAG,"mount",e);}});
 }
 void scanScreens(Activity activity){
  try{
   for(Object screen:Pages.findScreens(activity))reorder(screen);
   Object manager=call(activity,"getSupportFragmentManager");scanFragments(manager);
  }catch(Throwable e){Log.w(TAG,"settings resume scan "+e);}
 }
 void scanFragments(Object manager)throws Exception{
  Object fragments=call(manager,"getFragments");if(!(fragments instanceof List))return;
  for(Object fragment:(List<?>)fragments){if(fragment==null)continue;
   try{Object screen=call(fragment,"getPreferenceScreen");if(screen!=null)reorder(screen);}catch(NoSuchMethodException ignored){}
   try{scanFragments(call(fragment,"getChildFragmentManager"));}catch(Exception ignored){}
  }
 }
 void schedule(Object group){synchronized(pending){if(!pending.add(group))return;}new Handler(Looper.getMainLooper()).postDelayed(()->{synchronized(pending){pending.remove(group);}try{reorder(group);}catch(Throwable e){Log.e(TAG,"reorder",e);}},180);}
 static Object call(Object o,String name,Object...args)throws Exception{
  for(Class<?> k=o.getClass();k!=null;k=k.getSuperclass())for(Method m:k.getDeclaredMethods())if(m.getName().equals(name)&&m.getParameterCount()==args.length){try{m.setAccessible(true);return m.invoke(o,args);}catch(IllegalArgumentException ex){}}
  throw new NoSuchMethodException(o.getClass()+"."+name);
 }
 static void collect(Object g,List<Object> all){try{int n=(int)call(g,"getPreferenceCount");for(int i=0;i<n;i++){Object p=call(g,"getPreference",i);all.add(p);collect(p,all);}}catch(Exception e){}}
 static int kind(Object p){
  String title="",key="",intent="";
  try{title=String.valueOf(call(p,"getTitle"));}catch(Exception ignored){}
  if(title.equals("快启键"))return 2;if(title.equals("快捷键"))return 1;
  try{key=String.valueOf(call(p,"getKey"));}catch(Exception ignored){}
  try{intent=String.valueOf(call(p,"getIntent"));}catch(Exception ignored){}
  String desc=(key+" "+intent).toLowerCase(Locale.ROOT);
  if(desc.contains("keylab_action_button"))return 2;
  if(desc.contains("spruce"))return 2;
  if(desc.contains("actionbutton")||desc.contains("magic_cube"))return 1;return 0;
 }
 static android.content.Intent pageIntent(String side){return PageRoutes.intent(side);}
 static void openKeyPage(android.content.Context context,String side){android.content.Intent intent=pageIntent(side);
  android.content.Context activity=context;while(activity instanceof android.content.ContextWrapper&&!(activity instanceof Activity)){android.content.Context base=((android.content.ContextWrapper)activity).getBaseContext();if(base==activity)break;activity=base;}
  if(activity instanceof Activity)context=activity;else intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
  Log.i(TAG,"ROUTE_CLICK side="+side+" component="+intent.getComponent());context.startActivity(intent);}
 static void bindRoute(Object preference,String side)throws Exception{
  if(side.equals(routes.get(preference))){Object value=call(preference,"getIntent");if(value instanceof android.content.Intent&&pageIntent(side).getComponent().equals(((android.content.Intent)value).getComponent()))return;}
  call(preference,"setIntent",pageIntent(side));
  try{call(preference,"setFragment",(Object)null);}catch(NoSuchMethodException ignored){}
  for(Class<?> c=preference.getClass();c!=null;c=c.getSuperclass())for(Method method:c.getDeclaredMethods()){
   if(!method.getName().equals("setOnPreferenceClickListener")||method.getParameterCount()!=1)continue;
   Class<?> listener=method.getParameterTypes()[0];
   Object proxy=Proxy.newProxyInstance(listener.getClassLoader(),new Class[]{listener},(o,m,args)->{
    if(m.getDeclaringClass()==Object.class){if(m.getName().equals("hashCode"))return System.identityHashCode(o);if(m.getName().equals("equals"))return o==args[0];return "KeyLabExplicitRoute";}
    openKeyPage((android.content.Context)call(preference,"getContext"),side);return true;
   });method.setAccessible(true);method.invoke(preference,proxy);routes.put(preference,side);Log.i(TAG,"ROUTE_BOUND side="+side+" component="+pageIntent(side).getComponent());return;
  }
  Log.w(TAG,"Route listener missing; explicit Intent remains");
 }
 static void reorder(Object g)throws Exception{
  Object root=g;for(int i=0;i<12;i++){Object par=call(root,"getParent");if(par==null)break;root=par;}
  List<Object> all=new ArrayList<>();collect(root,all);Object left=null,right=null;
  for(Object p:all){int k=kind(p);if(k==1)left=p;if(k==2)right=p;}
  if(left==null)return;
  if(right==null){
   android.content.Context context=(android.content.Context)call(left,"getContext");
   try{right=left.getClass().getConstructor(android.content.Context.class).newInstance(context);}catch(Throwable e){right=context.getClassLoader().loadClass("androidx.preference.Preference").getConstructor(android.content.Context.class).newInstance(context);}
   call(right,"setKey","keylab_action_button_entry");call(right,"setTitle","快启键");
   call(right,"setIntent",pageIntent("right"));
   call(call(left,"getParent"),"addPreference",right);
  }
  if(left==right)return;
  call(right,"setVisible",true);
  try{if(!rightIcons.contains(right)){
   android.content.Context context=(android.content.Context)call(right,"getContext");
   int icon=context.getResources().getIdentifier("magic_cube_ic_right","drawable","com.android.settings");
   if(icon==0)throw new android.content.res.Resources.NotFoundException("magic_cube_ic_right");
   android.graphics.drawable.Drawable source=context.getDrawable(icon);
   Log.i(TAG,"ENTRY_ICON_SOURCE class="+source.getClass().getName());
   // Inflate the native XML directly: themed Resources may return a vendor wrapper.
   android.content.res.XmlResourceParser xml=context.getResources().getXml(icon);
   try{source=android.graphics.drawable.Drawable.createFromXml(context.getResources(),xml,context.getTheme());}finally{xml.close();}
   android.graphics.drawable.Drawable result=source;
   if(source instanceof android.graphics.drawable.LayerDrawable)result=new KeyEntryIcon(context,source);
   else Log.w(TAG,"ENTRY_ICON_NATIVE_PRESERVED class="+source.getClass().getName());
   call(right,"setIcon",new FlippedIcon(result));
   rightIcons.add(right);Log.i(TAG,"ENTRY_ICON_OK side=right resource=magic_cube_ic_right verticalFlip=true");
  }}catch(Throwable e){Log.e(TAG,"right entry icon",e);}

  bindRoute(right,"right");bindRoute(left,"left");
  Object parent=call(left,"getParent"),old=call(right,"getParent");if(parent==null||old==null)return;
  List<Object> siblings=new ArrayList<>();int count=(int)call(parent,"getPreferenceCount");for(int i=0;i<count;i++){Object p=call(parent,"getPreference",i);if(p!=right)siblings.add(p);}
  int at=siblings.indexOf(left);if(at<0)return;siblings.add(at+1,right);
  boolean same=parent==old;
  if(same){int lo=(int)call(left,"getOrder"),ro=(int)call(right,"getOrder");if(ro==lo+10&&lo!=Integer.MAX_VALUE)return;}
  boolean already=same&&at+1<count&&call(parent,"getPreference",at+1)==right;
  if(already)return;
  if(!same){call(old,"removePreference",right);call(parent,"addPreference",right);}
  for(int i=0;i<siblings.size();i++)call(siblings.get(i),"setOrder",i*10);
  Log.i(TAG,"ORDER_OK 快捷键 -> 快启键 ("+all.size()+" preferences)");
 }
}
