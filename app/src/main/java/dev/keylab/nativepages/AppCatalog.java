// Application-loading design adapted from user-supplied DexScope 1.2.2 AppCatalog.
package dev.keylab.nativepages;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.AtomicFile;
import android.util.Log;
import android.util.LruCache;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Package inventory and labels are loaded once in the background. Icons are demand-loaded. */
final class AppCatalog {
    interface Listener { void changed(List<Entry> entries, boolean complete, String error); }
    interface IconCallback { void loaded(Bitmap bitmap); }

    static final class Entry {
        final ApplicationInfo info;
        final String label;
        final String searchText;
        final boolean system;
        final long installedAt;
        final long updatedAt;

        Entry(ApplicationInfo info, String label) { this(info, label, 0, 0); }
        Entry(ApplicationInfo info, String label, long installedAt, long updatedAt) {
            this.installedAt = installedAt;
            this.updatedAt = updatedAt;
            this.info = info;
            this.label = label;
            this.system = (info.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            this.searchText = (label + "\n" + info.packageName).toLowerCase(Locale.ROOT);
        }
        String key() { return info.packageName + "|" + info.sourceDir; }
    }

    private static AppCatalog instance;
    private final Context context;
    private final PackageManager packages;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService inventory = Executors.newSingleThreadExecutor();
    private final ThreadPoolExecutor icons = new ThreadPoolExecutor(2, 2, 30,
            TimeUnit.SECONDS, new ArrayBlockingQueue<Runnable>(64));
    private final LruCache<String, Bitmap> iconCache = new LruCache<String, Bitmap>(4 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap bitmap) { return bitmap.getAllocationByteCount(); }
    };
    private final List<Listener> listeners = new ArrayList<Listener>();
    private final Map<String, List<IconCallback>> pendingIcons = new HashMap<String, List<IconCallback>>();
    private List<Entry> snapshot = Collections.emptyList();
    private boolean loading;
    private boolean complete;
    private long loadedAt;
    private long requestedAt;

    static synchronized AppCatalog get(Context context) {
        if (instance == null) instance = new AppCatalog(context.getApplicationContext());
        return instance;
    }
    private AppCatalog(Context context) {
        this.context = context;
        this.packages = context.getPackageManager();
    }
    void observe(Listener listener) {
        listeners.add(listener);
        listener.changed(snapshot, complete, null);
        if (!loading && (!complete || SystemClock.elapsedRealtime() - loadedAt > 60000)) refresh();
    }
    void remove(Listener listener) { listeners.remove(listener); }
    void refresh() {
        if (loading) return;
        loading = true;
        complete = false;
        requestedAt = SystemClock.elapsedRealtime();
        inventory.execute(this::load);
    }
    private AtomicFile labelFile() {
        return new AtomicFile(new File(context.getCacheDir(), "application-labels-v1.json"));
    }
    private JSONObject cachedLabels() {
        try {
            byte[] bytes = labelFile().readFully();
            if (bytes.length > 2 * 1024 * 1024) return new JSONObject();
            JSONObject root = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
            if (!Locale.getDefault().toLanguageTag().equals(root.optString("locale"))) return new JSONObject();
            return root.optJSONObject("labels") == null ? new JSONObject() : root.getJSONObject("labels");
        } catch (Exception ignored) { return new JSONObject(); }
    }
    private void load() {
        long started = SystemClock.elapsedRealtime();
        try {
            JSONObject cached = cachedLabels();
            List<PackageInfo> apps = new ArrayList<>();
            android.content.Intent launcher=new android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER);
            java.util.Set<String> seen=new java.util.HashSet<>();
            for(android.content.pm.ResolveInfo resolved:packages.queryIntentActivities(launcher,0)){
                if(resolved.activityInfo==null||!resolved.activityInfo.enabled||!seen.add(resolved.activityInfo.packageName))continue;
                try{apps.add(packages.getPackageInfo(resolved.activityInfo.packageName,0));}catch(PackageManager.NameNotFoundException ignored){}
            }
            List<Entry> entries = new ArrayList<Entry>(apps.size());
            for (PackageInfo pack : apps) {
                ApplicationInfo app = pack.applicationInfo;
                if (app == null || app.packageName == null) continue;
                String key = app.packageName + "|" + app.sourceDir;
                String name = cached.optString(key, app.packageName);
                entries.add(new Entry(app, name, pack.firstInstallTime, pack.lastUpdateTime));
            }
            sort(entries, 0);
            publish(entries, false, null);
            int readLabels = 0;
            boolean firstLabelsPublished = false;
            long lastPublished = SystemClock.elapsedRealtime();
            JSONObject nextCache = new JSONObject();
            for (int i = 0; i < entries.size(); i++) {
                Entry entry = entries.get(i);
                String name = cached.optString(entry.key(), "");
                if (name.isEmpty()) {
                    try { name = packages.getApplicationLabel(entry.info).toString(); }
                    catch (RuntimeException ignored) { name = entry.info.packageName; }
                    readLabels++;
                }
                entries.set(i, new Entry(entry.info, name, entry.installedAt, entry.updatedAt));
                nextCache.put(entry.key(), name);
                long now = SystemClock.elapsedRealtime();
                if ((!firstLabelsPublished && readLabels >= 12) || now - lastPublished >= 180) {
                    firstLabelsPublished = true;
                    publish(entries, false, null);
                    lastPublished = now;
                }
            }
            sort(entries, 0);
            publish(entries, true, null);
            Log.i("KeyLabApps", "inventory=" + apps.size() + " shown=" + entries.size()
                    + " labelReads=" + readLabels + " totalMs=" + (SystemClock.elapsedRealtime() - started));
            JSONObject root = new JSONObject();
            root.put("locale", Locale.getDefault().toLanguageTag());
            root.put("labels", nextCache);
            AtomicFile file = labelFile();
            FileOutputStream stream = null;
            try {
                stream = file.startWrite();
                stream.write(root.toString().getBytes(StandardCharsets.UTF_8));
                file.finishWrite(stream);
            } catch (Exception error) {
                if (stream != null) file.failWrite(stream);
            }
        } catch (Exception error) { publish(null, true, error.getMessage()); }
    }
    private void publish(List<Entry> entries, boolean done, String error) {
        final List<Entry> copy = entries == null ? null
                : Collections.unmodifiableList(new ArrayList<Entry>(entries));
        main.post(() -> {
            if (copy != null) {
                if (snapshot.isEmpty()) Log.i("KeyLabApps", "firstInventoryMs="
                        + (SystemClock.elapsedRealtime() - requestedAt));
                snapshot = copy;
            }
            complete = done;
            if (done) { loading = false; loadedAt = SystemClock.elapsedRealtime(); }
            for (Listener listener : new ArrayList<Listener>(listeners)) listener.changed(snapshot, done, error);
        });
    }
    Bitmap cachedIcon(Entry entry) { return iconCache.get(entry.key()); }
    void icon(Entry entry, IconCallback callback) {
        Bitmap cached = cachedIcon(entry);
        if (cached != null) { callback.loaded(cached); return; }
        String key = entry.key();
        List<IconCallback> waiting = pendingIcons.get(key);
        if (waiting != null) { waiting.add(callback); return; }
        waiting = new ArrayList<IconCallback>();
        waiting.add(callback);
        pendingIcons.put(key, waiting);
        try {
            icons.execute(() -> {
                Bitmap bitmap = null;
                try {
                    Drawable drawable = entry.info.icon == 0 ? packages.getDefaultActivityIcon()
                            : packages.getResourcesForApplication(entry.info).getDrawable(entry.info.icon, null);
                    bitmap = renderIcon(drawable);
                } catch (Exception error) {
                    Log.w("KeyLabApps", "Using default icon " + entry.info.packageName, error);
                    try { bitmap = renderIcon(packages.getDefaultActivityIcon()); }
                    catch (RuntimeException fallbackError) {
                        Log.w("KeyLabApps", "Default icon failed", fallbackError);
                    }
                }
                if (bitmap != null) iconCache.put(key, bitmap);
                Bitmap result = bitmap;
                main.post(() -> {
                    List<IconCallback> callbacks = pendingIcons.remove(key);
                    if (callbacks != null) for (IconCallback item : callbacks) item.loaded(result);
                });
            });
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            List<IconCallback> rejected=pendingIcons.remove(key);
            if(rejected!=null)for(IconCallback item:rejected)item.loaded(null);
        }
    }
    private Bitmap renderIcon(Drawable drawable) {
        int size = Pages.dp(context, 44);
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        drawable.setBounds(0, 0, size, size);
        drawable.draw(canvas);
        return bitmap;
    }
    static final String[] SORT_NAMES = {"最新安装", "最早安装", "最近更新", "名称 A–Z", "名称 Z–A", "包名 A–Z"};
    static void sort(List<Entry> entries, int order) {
        Comparator<Entry> byName = Comparator.comparing((Entry entry) -> entry.label,
                String.CASE_INSENSITIVE_ORDER).thenComparing(entry -> entry.info.packageName);
        Comparator<Entry> comparator;
        switch (order) {
            case 1: comparator = Comparator.comparingLong((Entry entry) -> entry.installedAt); break;
            case 2: comparator = Comparator.comparingLong((Entry entry) -> entry.updatedAt).reversed(); break;
            case 3: comparator = byName; break;
            case 4: comparator = byName.reversed(); break;
            case 5: comparator = Comparator.comparing(entry -> entry.info.packageName); break;
            default: comparator = Comparator.comparingLong((Entry entry) -> entry.installedAt).reversed();
        }
        Collections.sort(entries, comparator.thenComparing(entry -> entry.info.packageName));
    }
    static List<Entry> filter(List<Entry> entries, String query, boolean includeSystem) {
        String text = query.trim().toLowerCase(Locale.ROOT);
        List<Entry> result = new ArrayList<Entry>();
        for (Entry entry : entries) {
            if ((!entry.system || includeSystem) && (text.isEmpty() || entry.searchText.contains(text))) {
                result.add(entry);
            }
        }
        return result;
    }
}
