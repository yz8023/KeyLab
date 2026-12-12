package dev.keylab.nativepages;
import android.app.*;
import android.content.*;
import android.graphics.Typeface;
import android.graphics.Bitmap;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.concurrent.*;
final class AppPicker implements AppCatalog.Listener {
 interface Selection{void selected(String pkg,String label);}
 final Activity activity;final AppCatalog catalog;final Selection selection;
 final Handler main=new Handler(Looper.getMainLooper());
 final ExecutorService filters=Executors.newSingleThreadExecutor();
 List<AppCatalog.Entry> inventory=Collections.emptyList(),visible=Collections.emptyList();
 EditText search;CheckBox system;TextView status;ListView list;AlertDialog dialog;boolean closed,complete;int revision;
 final Rows rows=new Rows();
 static void show(Activity a,Selection selected){new AppPicker(a,selected).open();}
 AppPicker(Activity a,Selection s){activity=a;selection=s;catalog=AppCatalog.get(a);}
 int dp(int n){return Pages.dp(activity,n);}
 void open(){
  LinearLayout body=new LinearLayout(activity);body.setOrientation(1);body.setPadding(dp(20),dp(4),dp(20),dp(4));
  search=new EditText(activity);search.setSingleLine(true);search.setHint("搜索应用名称或包名");search.setTextSize(15);body.addView(search,new LinearLayout.LayoutParams(-1,dp(52)));
  LinearLayout options=new LinearLayout(activity);options.setGravity(Gravity.CENTER_VERTICAL);
  status=new TextView(activity);status.setText("正在加载…");options.addView(status,new LinearLayout.LayoutParams(0,dp(44),1));
  system=new CheckBox(activity);system.setText("系统应用");options.addView(system);body.addView(options);
  list=new ListView(activity);list.setAdapter(rows);list.setDividerHeight(dp(5));
  int height=Math.min(dp(440),(int)(activity.getResources().getDisplayMetrics().heightPixels*.49));body.addView(list,new LinearLayout.LayoutParams(-1,height));
  TextView empty=new TextView(activity);empty.setText("正在读取应用列表…");empty.setGravity(Gravity.CENTER);body.addView(empty);list.setEmptyView(empty);
  dialog=Pages.builder(activity).setTitle("选择打开的应用").setView(body).setNegativeButton("取消",null).create();
  dialog.setOnDismissListener(d->{closed=true;revision++;main.removeCallbacksAndMessages(null);catalog.remove(this);filters.shutdownNow();});
  list.setOnItemClickListener((p,v,i,id)->{AppCatalog.Entry e=visible.get(i);selection.selected(e.info.packageName,e.label);dialog.dismiss();});
  search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int count,int after){}public void onTextChanged(CharSequence s,int st,int before,int count){main.removeCallbacks(debounce);main.postDelayed(debounce,100);}public void afterTextChanged(Editable e){}});
  system.setOnCheckedChangeListener((v,b)->filter());dialog.show();catalog.observe(this);
 }
 final Runnable debounce=()->filter();
 public void changed(List<AppCatalog.Entry> entries,boolean done,String error){if(closed)return;inventory=entries;complete=done;if(error!=null)status.setText(error);filter();}
 void filter(){if(closed)return;final int token=++revision;String query=search.getText().toString();boolean include=system.isChecked();List<AppCatalog.Entry> source=inventory;
  filters.execute(()->{List<AppCatalog.Entry> result=AppCatalog.filter(source,query,include);AppCatalog.sort(result,3);main.post(()->{if(closed||token!=revision)return;visible=result;rows.notifyDataSetChanged();status.setText(result.size()+" 个应用"+(complete?"":" · 加载名称中"));});});
 }
 final class Rows extends BaseAdapter{
  public int getCount(){return visible.size();}public Object getItem(int p){return visible.get(p);}public long getItemId(int p){return p;}
  public View getView(int position,View convert,ViewGroup parent){Holder h;
   if(convert==null){LinearLayout row=new LinearLayout(activity);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(8),dp(10),dp(8),dp(10));
    ImageView icon=new ImageView(activity);row.addView(icon,new LinearLayout.LayoutParams(dp(42),dp(42)));
    LinearLayout texts=new LinearLayout(activity);texts.setOrientation(1);texts.setPadding(dp(14),0,0,0);TextView name=new TextView(activity);name.setTextSize(15);name.setTypeface(Typeface.create("sans-serif-medium",0));name.setSingleLine(true);name.setEllipsize(TextUtils.TruncateAt.END);TextView pkg=new TextView(activity);pkg.setTextSize(12);pkg.setAlpha(.65f);pkg.setSingleLine(true);pkg.setEllipsize(TextUtils.TruncateAt.MIDDLE);texts.addView(name);texts.addView(pkg);row.addView(texts,new LinearLayout.LayoutParams(0,-2,1));h=new Holder(icon,name,pkg);convert=row;convert.setTag(h);
   }else h=(Holder)convert.getTag();
   AppCatalog.Entry e=visible.get(position);h.name.setText(e.label);h.pkg.setText(e.info.packageName);String key=e.key();h.icon.setTag(key);Bitmap cached=catalog.cachedIcon(e);if(cached!=null)h.icon.setImageBitmap(cached);else{h.icon.setImageResource(android.R.drawable.sym_def_app_icon);WeakReference<ImageView> target=new WeakReference<>(h.icon);catalog.icon(e,bitmap->{ImageView v=target.get();if(!closed&&v!=null&&key.equals(v.getTag())&&bitmap!=null)v.setImageBitmap(bitmap);});}return convert;
  }
 }
 static final class Holder{final ImageView icon;final TextView name,pkg;Holder(ImageView i,TextView n,TextView p){icon=i;name=n;pkg=p;}}
}
