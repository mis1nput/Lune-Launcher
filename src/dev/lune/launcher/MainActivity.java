package dev.lune.launcher;

import android.app.Activity;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.app.ActivityOptions;
import android.app.SearchManager;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final String PREFS = "lune";
    private static final String KEY_FAVS = "favorites";
    private static final String KEY_HIDDEN = "hidden";
    private static final String KEY_CLOCK_APP = "clock_app";
    private static final String KEY_DATE_APP = "date_app";
    private static final String KEY_WIDGETS = "widgets";
    private static final String KEY_THEME = "theme";
    private static final String KEY_KEYBOARD = "keyboard_on_open";
    private static final String KEY_CLOCK_SIZE = "clock_size", KEY_CLOCK_FONT = "clock_font",
            KEY_CLOCK_COLOR = "clock_color", KEY_CLOCK_ALIGN = "clock_align",
            KEY_CLOCK_FORMAT = "clock_format", KEY_CLOCK_SECONDS = "clock_seconds",
            KEY_DATE_STYLE = "date_style";
    private static final String KEY_ICON_STYLE = "icon_style", KEY_APP_FONT = "app_font",
            KEY_APP_SIZE = "app_size", KEY_DIVIDER = "divider";
    private static final String KEY_RENAMES = "renames", KEY_USAGE = "usage", KEY_RECENT = "recent",
            KEY_RECENTS_ON = "drawer_recents", KEY_DOUBLE_TAP = "double_tap_lock",
            KEY_SWIPE_LEFT_APP = "swipe_left_app", KEY_SWIPE_RIGHT_APP = "swipe_right_app";
    private static final int MAX_RECENT = 4;
    private static final String[] APP_SIZE_NAMES = {"Small", "Medium", "Large"};
    private static final int[] FAV_SIZES = {20, 24, 28}, DRAWER_SIZES = {16, 18, 20};

    private static final String[] SIZE_NAMES = {"Small", "Medium", "Large", "Huge"};
    private static final int[] SIZES = {48, 68, 88, 112};
    private static final String[] FONT_NAMES = {"Light", "Thin", "Regular", "Bold", "Condensed", "Serif", "Mono"};
    private static final String[] FONT_FAMILIES = {"sans-serif-light", "sans-serif-thin", "sans-serif",
            "sans-serif", "sans-serif-condensed", "serif", "monospace"};
    private static final String[] COLOR_NAMES = {"White", "Theme accent", "Soft white", "Blue", "Orange",
            "Green", "Pink", "Cyan"};
    private static final int[] COLORS = {0xFFFFFFFF, 0, 0xCCFFFFFF, 0xFFB4C6FF, 0xFFFFB074,
            0xFF8EE6B8, 0xFFFFA8C5, 0xFF7FD6FF};
    private static final String[] ALIGN_NAMES = {"Left", "Center", "Right"};
    private static final String[] FORMAT_NAMES = {"Phone setting", "12-hour", "12-hour with AM/PM", "24-hour"};
    private static final String[] DATE_PATTERNS = {"EEEE, MMMM d", "EEE, MMM d", "MMMM d", "MM/dd/yyyy",
            "EEEE", null};
    private static final int MAX_FAVS = 10;
    private static final int HOST_ID = 1024;
    private static final int REQ_BIND = 100, REQ_CONFIGURE = 101, REQ_EXPORT = 102, REQ_IMPORT = 103;

    private static final int M_FAV_ADD = 1, M_FAV_REMOVE = 2, M_INFO = 3, M_UNINSTALL = 4,
            M_HIDE = 5, M_UNHIDE = 6, M_UP = 7, M_DOWN = 8, M_RENAME = 9,
            M_WALLPAPER = 20, M_SETTINGS = 21, M_UNHIDE_ALL = 22,
            M_ADD_WIDGET = 23, M_LUNE_SETTINGS = 24,
            W_RESIZE = 30, W_UP = 31, W_DOWN = 32, W_REMOVE = 33;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService bg = Executors.newFixedThreadPool(2);
    private final LruCache<String, Drawable> icons = new LruCache<>(400);
    private int iconGen; // bumped when the icon style changes; stale results are dropped

    private PackageManager pm;
    private SharedPreferences prefs;

    private List<AppEntry> apps = new ArrayList<>();
    private final Map<String, AppEntry> byKey = new HashMap<>();
    private final List<AppEntry> shown = new ArrayList<>();
    private final List<String> favKeys = new ArrayList<>();
    private final Set<String> hidden = new HashSet<>();
    private final Map<String, String> renames = new HashMap<>();   // app key -> custom label
    private final Map<String, Integer> usage = new HashMap<>();    // app key -> times opened
    private final List<String> recentKeys = new ArrayList<>();     // most recent first
    private int recentCount;            // how many rows at the top of `shown` are recents
    private boolean recentsDirty;
    private LinearLayout noMatch;       // web / Play Store search when nothing matches
    private TextView webRow, playRow;

    private FrameLayout root;
    private LinearLayout home, favContainer, drawerContent;
    private FrameLayout drawer;
    private ListView list;
    private EditText search;
    private AlphabetScrubber scrubber;
    private TextView bubble;
    private AppAdapter adapter;

    private GestureDetector gestures;
    private boolean drawerOpen, flung, downOnScrubber, downOnWidget, moved;
    private float downX, downY;

    // Widgets: ids in display order, plus each one's height in dp.
    private AppWidgetManager widgetManager;
    private Widgets.Host widgetHost;
    private LinearLayout widgetContainer;
    private final List<Integer> widgetIds = new ArrayList<>();
    private final Map<Integer, Integer> widgetHeights = new HashMap<>();
    private int pendingWidgetId = -1;
    private final Map<Integer, Integer> widgetWidths = new HashMap<>(); // dp, 0 = full width
    private final Map<Integer, FrameLayout> widgetCells = new HashMap<>();
    private View spacer;
    private int resizingId = -1;
    private ResizeFrame resizeFrame;
    private LuneTheme theme;
    private TextClock clock, date;
    private GradientDrawable searchBg, bubbleBg;
    private IconProvider iconProvider;
    private View divider;

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            // An app update sends REMOVED (replacing) then ADDED. Skip the first half so a
            // pinned app isn't treated as uninstalled mid-update.
            if (Intent.ACTION_PACKAGE_REMOVED.equals(i.getAction())
                    && i.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return;
            iconGen++;
            icons.evictAll();
            reloadApps();
        }
    };

    // ------------------------------------------------------------------ lifecycle

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        pm = getPackageManager();
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        widgetManager = AppWidgetManager.getInstance(this);
        widgetHost = new Widgets.Host(this, HOST_ID);
        loadPrefs();
        theme = LuneTheme.get(prefs.getInt(KEY_THEME, 0));
        iconProvider = new IconProvider(this);
        iconProvider.configure(prefs.getString(KEY_ICON_STYLE, "system"), theme.accent, theme.card);
        buildUi();
        applyTheme();
        restoreWidgets();
        setContentView(root);
        root.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        try { // Android 10+: don't add a contrast scrim behind the gesture bar / status bar
            getWindow().getClass().getMethod("setNavigationBarContrastEnforced", boolean.class)
                    .invoke(getWindow(), false);
            getWindow().getClass().getMethod("setStatusBarContrastEnforced", boolean.class)
                    .invoke(getWindow(), false);
        } catch (Exception ignored) { }
        setupGestures();

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addAction(Intent.ACTION_PACKAGE_REPLACED);
        f.addDataScheme("package");
        registerReceiver(packageReceiver, f);

        reloadApps();
    }

    @Override
    protected void onDestroy() {
        try { unregisterReceiver(packageReceiver); } catch (Exception ignored) { }
        bg.shutdownNow();
        super.onDestroy();
    }

    @Override
    protected void onStart() {
        super.onStart();
        try { widgetHost.startListening(); } catch (Exception ignored) { }
    }

    @Override
    protected void onStop() {
        super.onStop();
        try { widgetHost.stopListening(); } catch (Exception ignored) { }
        // Coming back home should land on the home screen, not a half-used drawer.
        if (drawerOpen) closeDrawer(false);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Home button pressed while we're already in front.
        if (resizingId >= 0) endResize();
        if (drawerOpen) closeDrawer(true);
    }

    @Override
    public void onBackPressed() {
        if (resizingId >= 0) { endResize(); return; }
        if (drawerOpen) closeDrawer(true);
        // On the home screen, back does nothing (it's a launcher).
    }

    // ------------------------------------------------------------------ prefs

    private void loadPrefs() {
        favKeys.clear();
        String raw = prefs.getString(KEY_FAVS, "");
        if (!raw.isEmpty()) {
            for (String s : raw.split("\n")) if (!s.isEmpty()) favKeys.add(s);
        }
        hidden.clear();
        hidden.addAll(prefs.getStringSet(KEY_HIDDEN, new HashSet<String>()));
        renames.clear();
        for (String[] kv : pairs(prefs.getString(KEY_RENAMES, ""))) renames.put(kv[0], kv[1]);
        usage.clear();
        for (String[] kv : pairs(prefs.getString(KEY_USAGE, ""))) {
            try { usage.put(kv[0], Integer.parseInt(kv[1])); } catch (NumberFormatException ignored) { }
        }
        recentKeys.clear();
        for (String k : prefs.getString(KEY_RECENT, "").split("\n")) if (!k.isEmpty()) recentKeys.add(k);
    }

    /** Parses "key\tvalue" lines. */
    private static List<String[]> pairs(String raw) {
        List<String[]> out = new ArrayList<>();
        for (String line : raw.split("\n")) {
            String[] kv = line.split("\t", 2);
            if (kv.length == 2 && !kv[0].isEmpty()) out.add(kv);
        }
        return out;
    }

    private static String joinPairs(Map<String, ?> m) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, ?> e : m.entrySet()) sb.append(e.getKey()).append('\t').append(e.getValue()).append('\n');
        return sb.toString();
    }

    private void saveRenames() {
        prefs.edit().putString(KEY_RENAMES, joinPairs(renames)).apply();
    }

    private void saveFavs() {
        prefs.edit().putString(KEY_FAVS, TextUtils.join("\n", favKeys)).apply();
    }

    private void saveHidden() {
        prefs.edit().putStringSet(KEY_HIDDEN, new HashSet<>(hidden)).apply();
    }

    // ------------------------------------------------------------------ UI

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    private void shadow(TextView t) {
        t.setShadowLayer(dp(4), 0, dp(1), 0x99000000);
    }

    private void buildUi() {
        root = new FrameLayout(this);

        // ---- home screen
        home = new LinearLayout(this);
        home.setOrientation(LinearLayout.VERTICAL);
        home.setLongClickable(true);
        home.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                if (downOnWidget || resizingId >= 0 || moved || drawerOpen) return false;
                showHomeMenu(v); return true;
            }
        });

        clock = new TextClock(this);
        clock.setMaxLines(1);
        shadow(clock);
        clock.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!openChosenApp(KEY_CLOCK_APP, v)) safeStart(new Intent(AlarmClock.ACTION_SHOW_ALARMS), v);
            }
        });
        clock.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                if (moved) return false;
                showClockMenu(true); return true;
            }
        });

        date = new TextClock(this);
        date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        shadow(date);
        date.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!openChosenApp(KEY_DATE_APP, v)) safeStart(Intent.makeMainSelectorActivity(
                        Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR), v);
            }
        });
        date.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                if (moved) return false;
                showClockMenu(false); return true;
            }
        });

        home.addView(clock, wrap());
        home.addView(date, wrap());

        widgetContainer = new LinearLayout(this);
        widgetContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.topMargin = dp(16);
        home.addView(widgetContainer, wlp);

        spacer = new View(this);
        home.addView(spacer, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        divider = new View(this);
        LinearLayout.LayoutParams dvl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        dvl.bottomMargin = dp(10);
        home.addView(divider, dvl);

        favContainer = new LinearLayout(this);
        favContainer.setOrientation(LinearLayout.VERTICAL);
        home.addView(favContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView hint = new TextView(this);
        hint.setText("⌃");
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        hint.setTextColor(0x88FFFFFF);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, dp(18), 0, dp(4));
        hint.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openDrawer(); }
        });
        home.addView(hint, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(home, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // ---- app drawer
        drawer = new FrameLayout(this);
        drawer.setVisibility(View.GONE);

        drawerContent = new LinearLayout(this);
        drawerContent.setOrientation(LinearLayout.VERTICAL);

        search = new EditText(this);
        search.setHint("Search apps");
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        search.setSingleLine(true);
        search.setImeOptions(EditorInfo.IME_ACTION_GO | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        search.setInputType(EditorInfo.TYPE_CLASS_TEXT | EditorInfo.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        searchBg = new GradientDrawable();
        searchBg.setCornerRadius(dp(24));
        search.setBackground(searchBg);
        search.setPadding(dp(20), dp(12), dp(20), dp(12));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { refreshDrawer(); }
            @Override public void afterTextChanged(Editable s) { }
        });
        search.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int id, KeyEvent e) {
                // Hardware Enter fires down + up; only act once.
                if (e != null && e.getAction() != KeyEvent.ACTION_DOWN) return true;
                if (!shown.isEmpty()) launch(shown.get(0), null);
                else if (search.length() > 0) webSearch(search.getText().toString().trim());
                return true;
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMargins(dp(16), dp(12), dp(16), dp(8));
        drawerContent.addView(search, slp);

        FrameLayout listArea = new FrameLayout(this);
        list = new ListView(this);
        list.setDivider(null);
        list.setVerticalScrollBarEnabled(false);
        list.setSelector(new ColorDrawable(0x00000000));
        list.setPadding(0, 0, dp(32), dp(24));
        list.setClipToPadding(false);
        adapter = new AppAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                launch(shown.get(pos), v);
            }
        });
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                showAppMenu(shown.get(pos), v, false);
                return true;
            }
        });
        list.setOnScrollListener(new android.widget.AbsListView.OnScrollListener() {
            @Override public void onScrollStateChanged(android.widget.AbsListView v, int state) {
                if (state == SCROLL_STATE_TOUCH_SCROLL) hideKeyboard();
            }
            @Override public void onScroll(android.widget.AbsListView v, int a, int b, int c) { }
        });
        listArea.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        noMatch = new LinearLayout(this);
        noMatch.setOrientation(LinearLayout.VERTICAL);
        noMatch.setVisibility(View.GONE);
        webRow = fallbackRow(new View.OnClickListener() {
            @Override public void onClick(View v) { webSearch(search.getText().toString().trim()); }
        });
        playRow = fallbackRow(new View.OnClickListener() {
            @Override public void onClick(View v) { storeSearch(search.getText().toString().trim()); }
        });
        noMatch.addView(webRow);
        noMatch.addView(playRow);
        listArea.addView(noMatch, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));

        scrubber = new AlphabetScrubber(this);
        scrubber.setPadding(0, dp(8), 0, dp(24));
        scrubber.setListener(new AlphabetScrubber.Listener() {
            @Override public void onLetter(char letter) { jumpTo(letter); }
            @Override public void onRelease() { bubble.setVisibility(View.GONE); }
        });
        listArea.addView(scrubber, new FrameLayout.LayoutParams(dp(30),
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END));

        bubble = new TextView(this);
        bubble.setTextSize(TypedValue.COMPLEX_UNIT_SP, 44);
        bubble.setGravity(Gravity.CENTER);
        bubbleBg = new GradientDrawable();
        bubbleBg.setCornerRadius(dp(28));
        bubble.setBackground(bubbleBg);
        bubble.setVisibility(View.GONE);
        listArea.addView(bubble, new FrameLayout.LayoutParams(dp(88), dp(88), Gravity.CENTER));

        drawerContent.addView(listArea, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        drawer.addView(drawerContent, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(drawer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Keep content clear of the status bar / nav bar / keyboard.
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                int t = in.getSystemWindowInsetTop(), b = in.getSystemWindowInsetBottom();
                home.setPadding(dp(28), t + dp(36), dp(28), b + dp(8));
                drawerContent.setPadding(0, t, 0, b);
                return in.consumeSystemWindowInsets();
            }
        });
    }

    private TextView fallbackRow(View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setMinHeight(dp(58));
        t.setPadding(dp(24), 0, dp(24), 0);
        t.setBackground(selectableBg());
        t.setOnClickListener(l);
        t.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return t;
    }

    private LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    // ------------------------------------------------------------------ gestures

    private void setupGestures() {
        final int minDist = dp(60);
        gestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onScroll(MotionEvent e1, MotionEvent e2, float sx, float sy) {
                // A slow, deliberate swipe counts too, once it has travelled far enough.
                if (flung || e1 == null) return false;
                float dy = e2.getY() - e1.getY(), dx = e2.getX() - e1.getX();
                boolean vertical = Math.abs(dy) >= Math.abs(dx) * 1.5f && Math.abs(dy) >= minDist * 1.5f;
                boolean horizontal = Math.abs(dx) >= Math.abs(dy) * 1.5f && Math.abs(dx) >= minDist * 2f;
                if (!vertical && !horizontal) return false;
                return onFling(e1, e2, 0, 0);
            }

            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (flung || e1 == null) return false;
                float dy = e2.getY() - e1.getY(), dx = e2.getX() - e1.getX();
                if (!drawerOpen && Math.abs(dx) > Math.abs(dy) && Math.abs(dx) >= minDist) {
                    // Swipe left / right on home opens the app chosen in settings, if any.
                    String key = dx < 0 ? KEY_SWIPE_LEFT_APP : KEY_SWIPE_RIGHT_APP;
                    if (prefs.getString(key, null) == null) return false;
                    flung = true;
                    openChosenApp(key, null);
                    return true;
                }
                if (Math.abs(dy) < Math.abs(dx) || Math.abs(dy) < minDist) return false;
                if (!drawerOpen) {
                    if (dy < 0) openDrawer(); else expandNotifications();
                    flung = true;
                } else if (dy > 0 && !list.canScrollVertically(-1)) {
                    closeDrawer(true);
                    flung = true;
                }
                return flung;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                if (drawerOpen || resizingId >= 0 || !prefs.getBoolean(KEY_DOUBLE_TAP, false)) return false;
                // Only on empty space: not the clock, date, widgets or pinned apps.
                if (hit(clock, e) || hit(date, e) || hit(widgetContainer, e) || hit(favContainer, e)) return false;
                if (!LockService.lock()) {
                    Toast.makeText(MainActivity.this, android.os.Build.VERSION.SDK_INT < 28
                            ? "Double-tap to lock needs Android 9 or newer"
                            : "Turn on \"Lune: double-tap to lock\" in Accessibility", Toast.LENGTH_LONG).show();
                    if (android.os.Build.VERSION.SDK_INT >= 28) {
                        safeStart(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), null);
                    }
                }
                return true;
            }
        });
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (resizingId >= 0) {
            if (ev.getActionMasked() == MotionEvent.ACTION_DOWN && !hit(resizeFrame, ev)) {
                endResize();
                return true;
            }
            return super.dispatchTouchEvent(ev);
        }
        if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = ev.getRawX(); downY = ev.getRawY(); moved = false;
        } else if (ev.getActionMasked() == MotionEvent.ACTION_MOVE && !moved
                && Math.hypot(ev.getRawX() - downX, ev.getRawY() - downY)
                   > android.view.ViewConfiguration.get(this).getScaledTouchSlop() * 2) {
            // Android only cancels a long-press when the finger leaves the view,
            // so a slow swipe would pop a menu. Moving at all means it's not a long-press.
            moved = true;
            root.cancelLongPress();
        }
        if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
            flung = false;
            downOnScrubber = drawerOpen && hit(scrubber, ev);
            // Let widgets keep their own swipes (scrolling lists, etc).
            downOnWidget = !drawerOpen && hit(widgetContainer, ev);
        }
        if (!downOnScrubber && !downOnWidget) gestures.onTouchEvent(ev);
        if (flung) {
            // Cancel any press on a row so a swipe never launches an app.
            MotionEvent cancel = MotionEvent.obtain(ev);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel);
            cancel.recycle();
            return true;
        }
        return super.dispatchTouchEvent(ev);
    }

    private boolean hit(View v, MotionEvent ev) {
        if (v.getVisibility() != View.VISIBLE) return false;
        int[] loc = new int[2];
        v.getLocationOnScreen(loc);
        float x = ev.getRawX(), y = ev.getRawY();
        return x >= loc[0] && x <= loc[0] + v.getWidth() && y >= loc[1] && y <= loc[1] + v.getHeight();
    }

    private void expandNotifications() {
        try {
            Object sb = getSystemService("statusbar");
            Class.forName("android.app.StatusBarManager")
                    .getMethod("expandNotificationsPanel").invoke(sb);
        } catch (Exception ignored) { }
    }

    // ------------------------------------------------------------------ drawer

    private void openDrawer() {
        if (drawerOpen) return;
        drawerOpen = true;
        drawer.animate().cancel();
        drawer.setVisibility(View.VISIBLE);
        drawer.setAlpha(0f);
        drawer.setTranslationY(root.getHeight() * 0.12f);
        drawer.animate().alpha(1f).translationY(0f).setDuration(220)
                .setInterpolator(new DecelerateInterpolator()).setListener(null).start();
        home.animate().alpha(0f).setDuration(180).start();
        if (recentsDirty) refreshDrawer();
        list.setSelection(0);
        if (prefs.getBoolean(KEY_KEYBOARD, true)) {
            search.requestFocus();
            ui.postDelayed(new Runnable() {
                @Override public void run() {
                    if (!drawerOpen) return;
                    InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                    if (imm != null) imm.showSoftInput(search, 0);
                }
            }, 120);
        }
    }

    private void closeDrawer(boolean animate) {
        if (!drawerOpen) return;
        drawerOpen = false;
        hideKeyboard();
        if (search.length() > 0) search.setText("");
        search.clearFocus();
        drawer.animate().cancel();
        home.animate().cancel();
        if (animate) {
            drawer.animate().alpha(0f).translationY(root.getHeight() * 0.12f).setDuration(180)
                    .withEndAction(new Runnable() {
                        @Override public void run() { if (!drawerOpen) drawer.setVisibility(View.GONE); }
                    }).start();
            home.animate().alpha(1f).setDuration(220).start();
        } else {
            drawer.setVisibility(View.GONE);
            home.setAlpha(1f);
        }
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
    }

    private void jumpTo(char letter) {
        bubble.setText(String.valueOf(letter));
        bubble.setVisibility(View.VISIBLE);
        int target = -1;
        int want = AlphabetScrubber.LETTERS.indexOf(letter);
        for (int i = recentCount; i < shown.size(); i++) {
            if (AlphabetScrubber.LETTERS.indexOf(shown.get(i).letter) >= want) { target = i; break; }
        }
        if (target < 0) target = Math.max(0, shown.size() - 1);
        list.setSelectionFromTop(target, 0);
    }

    // ------------------------------------------------------------------ app data

    private void reloadApps() {
        final Map<String, String> names = new HashMap<>(renames); // read on the UI thread
        bg.execute(new Runnable() {
            @Override public void run() {
                Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                List<ResolveInfo> ris = pm.queryIntentActivities(i, 0);
                final List<AppEntry> result = new ArrayList<>();
                String me = getPackageName();
                for (ResolveInfo ri : ris) {
                    if (ri.activityInfo == null || me.equals(ri.activityInfo.packageName)) continue;
                    CharSequence l = ri.loadLabel(pm);
                    String label = l == null ? ri.activityInfo.packageName : l.toString().trim();
                    ComponentName cn = new ComponentName(ri.activityInfo.packageName, ri.activityInfo.name);
                    String custom = names.get(cn.flattenToString());
                    result.add(new AppEntry(custom != null ? custom : label, label, cn));
                }
                final Collator col = Collator.getInstance();
                col.setStrength(Collator.PRIMARY);
                Collections.sort(result, new Comparator<AppEntry>() {
                    @Override public int compare(AppEntry a, AppEntry b) {
                        // '#' entries first, then A–Z
                        if (a.letter == '#' && b.letter != '#') return -1;
                        if (b.letter == '#' && a.letter != '#') return 1;
                        return col.compare(a.label, b.label);
                    }
                });
                ui.post(new Runnable() {
                    @Override public void run() {
                        apps = result;
                        byKey.clear();
                        for (AppEntry a : apps) byKey.put(a.key, a);
                        // Forget pinned apps that were uninstalled, so they don't count toward the limit.
                        if (!apps.isEmpty() && favKeys.retainAll(byKey.keySet())) saveFavs();
                        refreshDrawer();
                        renderFavorites();
                    }
                });
            }
        });
    }

    private void refreshDrawer() {
        shown.clear();
        recentCount = 0;
        recentsDirty = false;
        String q = search.getText().toString().trim();
        if (q.isEmpty()) {
            if (prefs.getBoolean(KEY_RECENTS_ON, true)) {
                for (String k : recentKeys) {
                    AppEntry a = byKey.get(k);
                    if (a == null || hidden.contains(k)) continue;
                    shown.add(a);
                    if (++recentCount == MAX_RECENT) break;
                }
            }
            Set<Character> letters = new HashSet<>();
            for (AppEntry a : apps) {
                if (hidden.contains(a.key)) continue;
                shown.add(a);
                letters.add(a.letter);
            }
            scrubber.setAvailable(letters);
            scrubber.setVisibility(View.VISIBLE);
            noMatch.setVisibility(View.GONE);
        } else {
            // Search also finds hidden apps, and renamed apps by their original name.
            shown.addAll(Search.rank(apps, q, usage));
            scrubber.setVisibility(View.GONE);
            if (shown.isEmpty()) {
                webRow.setText("Search the web for \u201c" + q + "\u201d");
                playRow.setText("Search Play Store for \u201c" + q + "\u201d");
                noMatch.setVisibility(View.VISIBLE);
            } else {
                noMatch.setVisibility(View.GONE);
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void webSearch(String q) {
        if (q.isEmpty()) return;
        hideKeyboard();
        Intent i = new Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, q);
        if (!tryStart(i)) {
            safeStart(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://duckduckgo.com/?q=" + Uri.encode(q))), null);
        }
    }

    private void storeSearch(String q) {
        if (q.isEmpty()) return;
        hideKeyboard();
        if (!tryStart(new Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=" + Uri.encode(q) + "&c=apps")))) {
            safeStart(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/search?c=apps&q=" + Uri.encode(q))), null);
        }
    }

    /** Starts an activity, returning false (without a toast) if nothing handles it. */
    private boolean tryStart(Intent i) {
        try {
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (ActivityNotFoundException e) {
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    // ------------------------------------------------------------------ favorites

    private void renderFavorites() {
        favContainer.removeAllViews();
        int count = 0;
        for (final String k : favKeys) {
            final AppEntry a = byKey.get(k);
            if (a == null) continue;
            count++;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(9), 0, dp(9));
            row.setBackground(selectableBg());

            ImageView iv = new ImageView(this);
            row.addView(iv, new LinearLayout.LayoutParams(dp(34), dp(34)));
            loadIcon(a, iv);

            TextView tv = new TextView(this);
            tv.setText(a.label);
            styleLabel(tv, FAV_SIZES);
            tv.setTextColor(0xFFFFFFFF);
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            shadow(tv);
            LinearLayout.LayoutParams tlp = wrap();
            tlp.leftMargin = iconProvider.showIcons() ? dp(16) : 0;
            row.addView(tv, tlp);

            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { launch(a, v); }
            });
            row.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) { showAppMenu(a, v, true); return true; }
            });
            favContainer.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        if (count == 0) {
            TextView empty = new TextView(this);
            empty.setText("Swipe up for your apps.\nLong-press one to pin it here.");
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            empty.setTextColor(0xAAFFFFFF);
            empty.setLineSpacing(0, 1.3f);
            shadow(empty);
            favContainer.addView(empty, wrap());
        }
    }

    private Drawable selectableBg() {
        TypedValue tv = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
        return getDrawable(tv.resourceId);
    }

    // ------------------------------------------------------------------ menus

    private void showAppMenu(final AppEntry a, View anchor, final boolean fromHome) {
        if (moved) return;
        anchor.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        final List<Integer> ids = new ArrayList<>();
        final List<String> names = new ArrayList<>();
        int idx = favKeys.indexOf(a.key);
        if (idx >= 0) {
            if (fromHome && idx > 0) { ids.add(M_UP); names.add("Move up"); }
            if (fromHome && idx < favKeys.size() - 1) { ids.add(M_DOWN); names.add("Move down"); }
            ids.add(M_FAV_REMOVE); names.add("Remove from home");
        } else {
            ids.add(M_FAV_ADD); names.add("Add to home");
        }
        if (!fromHome) {
            if (hidden.contains(a.key)) { ids.add(M_UNHIDE); names.add("Unhide"); }
            else { ids.add(M_HIDE); names.add("Hide from list"); }
        }
        ids.add(M_RENAME); names.add("Rename");
        ids.add(M_INFO); names.add("App info");
        ids.add(M_UNINSTALL); names.add("Uninstall");
        menu(a.label, names, -1, new LuneDialog.Pick() {
            @Override public void pick(int which) { handleAppAction(a, ids.get(which)); }
        });
    }

    private void handleAppAction(AppEntry a, int id) {
        int idx = favKeys.indexOf(a.key);
        switch (id) {
            case M_FAV_ADD:
                if (favKeys.size() >= MAX_FAVS) {
                    Toast.makeText(this, "Home is full (" + MAX_FAVS + " apps)", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (freeHomeSpace() < favRowHeight()) {
                    Toast.makeText(this, "No room on home. Make a widget smaller to fit more apps.",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                favKeys.add(a.key);
                saveFavs(); renderFavorites();
                Toast.makeText(this, a.label + " added to home", Toast.LENGTH_SHORT).show();
                break;
            case M_FAV_REMOVE:
                favKeys.remove(a.key);
                saveFavs(); renderFavorites();
                break;
            case M_UP:
                if (idx > 0) { Collections.swap(favKeys, idx, idx - 1); saveFavs(); renderFavorites(); }
                break;
            case M_DOWN:
                if (idx >= 0 && idx < favKeys.size() - 1) {
                    Collections.swap(favKeys, idx, idx + 1); saveFavs(); renderFavorites();
                }
                break;
            case M_HIDE:
                hidden.add(a.key); saveHidden(); refreshDrawer();
                Toast.makeText(this, "Hidden. Search still finds it.", Toast.LENGTH_SHORT).show();
                break;
            case M_UNHIDE:
                hidden.remove(a.key); saveHidden(); refreshDrawer();
                break;
            case M_RENAME:
                promptRename(a);
                break;
            case M_INFO:
                safeStart(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", a.component.getPackageName(), null)), null);
                break;
            case M_UNINSTALL:
                safeStart(new Intent(Intent.ACTION_DELETE,
                        Uri.fromParts("package", a.component.getPackageName(), null)), null);
                break;
        }
    }

    private void promptRename(final AppEntry a) {
        LuneDialog.prompt(this, theme, "Rename", a.label, a.original,
                a.renamed() ? "Reset" : null, new LuneDialog.Text() {
            @Override public void done(String text) {
                String t = text == null ? "" : text.replaceAll("[\\t\\n\\r]+", " ").trim();
                if (t.isEmpty() || t.equals(a.original)) renames.remove(a.key);
                else renames.put(a.key, t);
                saveRenames();
                reloadApps();
            }
        });
    }

    private void showHomeMenu(View anchor) {
        anchor.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        final List<Integer> ids = new ArrayList<>();
        final List<String> names = new ArrayList<>();
        ids.add(M_ADD_WIDGET); names.add("Add widget");
        ids.add(M_LUNE_SETTINGS); names.add("Lune settings");
        ids.add(M_WALLPAPER); names.add("Change wallpaper");
        if (!hidden.isEmpty()) { ids.add(M_UNHIDE_ALL); names.add("Unhide all apps"); }
        ids.add(M_SETTINGS); names.add("Phone settings");
        menu(null, names, -1, new LuneDialog.Pick() {
            @Override public void pick(int which) {
                switch (ids.get(which)) {
                    case M_WALLPAPER:
                        safeStart(Intent.createChooser(new Intent(Intent.ACTION_SET_WALLPAPER),
                                "Set wallpaper"), null);
                        break;
                    case M_ADD_WIDGET: pickWidget(); break;
                    case M_LUNE_SETTINGS: showSettings(); break;
                    case M_UNHIDE_ALL:
                        hidden.clear(); saveHidden(); refreshDrawer();
                        break;
                    case M_SETTINGS:
                        safeStart(new Intent(Settings.ACTION_SETTINGS), null);
                        break;
                }
            }
        });
    }

    // ------------------------------------------------------------------ settings

    private void menu(String title, List<String> items, int checked, LuneDialog.Pick cb) {
        LuneDialog.show(this, theme, title, items.toArray(new String[0]), checked, cb);
    }

    private void menu(String title, String[] items, int checked, LuneDialog.Pick cb) {
        LuneDialog.show(this, theme, title, items, checked, cb);
    }

    private String tapAppName(String key, String fallback) {
        String k = prefs.getString(key, null);
        AppEntry a = k == null ? null : byKey.get(k);
        return a == null ? fallback : a.label;
    }

    private void showSettings() {
        final boolean kb = prefs.getBoolean(KEY_KEYBOARD, true);
        final boolean dv = prefs.getBoolean(KEY_DIVIDER, true);
        String[] items = {
                "Theme\t" + theme.name,
                "App icons\t" + iconStyleName(),
                "App name font\t" + FONT_NAMES[clampOpt(prefs.getInt(KEY_APP_FONT, 2), FONT_NAMES.length)],
                "App name size\t" + APP_SIZE_NAMES[clampOpt(prefs.getInt(KEY_APP_SIZE, 1), 3)],
                "Divider line\t" + (dv ? "On" : "Off"),
                "Clock style",
                "Keyboard on swipe up\t" + (kb ? "On" : "Off"),
                "Clock tap opens\t" + tapAppName(KEY_CLOCK_APP, "Alarms"),
                "Date tap opens\t" + tapAppName(KEY_DATE_APP, "Calendar"),
                "Recent apps in drawer\t" + (prefs.getBoolean(KEY_RECENTS_ON, true) ? "On" : "Off"),
                "Double-tap to lock\t" + (prefs.getBoolean(KEY_DOUBLE_TAP, false) ? "On" : "Off"),
                "Swipe left opens\t" + tapAppName(KEY_SWIPE_LEFT_APP, "Nothing"),
                "Swipe right opens\t" + tapAppName(KEY_SWIPE_RIGHT_APP, "Nothing"),
                "Back up settings",
                "Restore settings",
        };
        menu("Lune settings", items, -1, new LuneDialog.Pick() {
            @Override public void pick(int which) {
                switch (which) {
                    case 0: pickTheme(); break;
                    case 1: pickIconStyle(); break;
                    case 2: pickOption("App name font", FONT_NAMES, KEY_APP_FONT, 2); break;
                    case 3: pickOption("App name size", APP_SIZE_NAMES, KEY_APP_SIZE, 1); break;
                    case 4:
                        prefs.edit().putBoolean(KEY_DIVIDER, !dv).apply();
                        updateDivider();
                        showSettings();
                        break;
                    case 5: showClockStyle(); break;
                    case 6:
                        prefs.edit().putBoolean(KEY_KEYBOARD, !kb).apply();
                        showSettings();
                        break;
                    case 7: pickTapApp(KEY_CLOCK_APP, "alarms"); break;
                    case 8: pickTapApp(KEY_DATE_APP, "calendar"); break;
                    case 9:
                        prefs.edit().putBoolean(KEY_RECENTS_ON, !prefs.getBoolean(KEY_RECENTS_ON, true)).apply();
                        refreshDrawer();
                        showSettings();
                        break;
                    case 10: toggleDoubleTap(); break;
                    case 11: pickTapApp(KEY_SWIPE_LEFT_APP, "nothing"); break;
                    case 12: pickTapApp(KEY_SWIPE_RIGHT_APP, "nothing"); break;
                    case 13: startBackup(); break;
                    case 14: startRestore(); break;
                }
            }
        });
    }

    private String iconStyleName() {
        // Read the saved choice: the icon provider switches over on a background thread.
        String st = prefs.getString(KEY_ICON_STYLE, "system");
        int i = IconProvider.styleIds().indexOf(st);
        if (i >= 0) return IconProvider.STYLE_NAMES[i];
        if (st.startsWith("pack:")) {
            String label = iconProvider.listPacks().get(st.substring(5));
            return label != null ? label : "Icon pack";
        }
        return "System";
    }

    private void pickIconStyle() {
        final List<String> ids = new ArrayList<>(IconProvider.styleIds());
        final List<String> names = new ArrayList<>();
        for (String n : IconProvider.STYLE_NAMES) names.add(n);
        for (Map.Entry<String, String> e : iconProvider.listPacks().entrySet()) {
            ids.add("pack:" + e.getKey());
            names.add(e.getValue() + "\ticon pack");
        }
        menu("App icons", names, ids.indexOf(prefs.getString(KEY_ICON_STYLE, "system")), new LuneDialog.Pick() {
            @Override public void pick(int which) {
                prefs.edit().putString(KEY_ICON_STYLE, ids.get(which)).apply();
                refreshIcons();
                showSettings();
            }
        });
    }

    private void pickOption(String title, String[] options, final String key, int def) {
        menu(title, options, clampOpt(prefs.getInt(key, def), options.length), new LuneDialog.Pick() {
            @Override public void pick(int which) {
                prefs.edit().putInt(key, which).apply();
                renderFavorites();
                adapter.notifyDataSetChanged();
                showSettings();
            }
        });
    }

    private void refreshIcons() {
        final String st = prefs.getString(KEY_ICON_STYLE, "system");
        final int acc = theme.accent, card = theme.card;
        bg.execute(new Runnable() {
            @Override public void run() {
                iconProvider.configure(st, acc, card); // may parse an icon pack: keep off the UI thread
                ui.post(new Runnable() {
                    @Override public void run() {
                        iconGen++;
                        icons.evictAll();
                        renderFavorites();
                        adapter.notifyDataSetChanged();
                    }
                });
            }
        });
    }

    private void styleLabel(TextView tv, int[] sizes) {
        int f = clampOpt(prefs.getInt(KEY_APP_FONT, 2), FONT_FAMILIES.length);
        tv.setTypeface(Typeface.create(FONT_FAMILIES[f], f == 3 ? Typeface.BOLD : Typeface.NORMAL));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizes[clampOpt(prefs.getInt(KEY_APP_SIZE, 1), sizes.length)]);
    }

    /** Thin line marking where the pinned apps start. Brighter while a widget is being resized. */
    private void updateDivider() {
        boolean resizing = resizingId >= 0;
        boolean on = resizing || prefs.getBoolean(KEY_DIVIDER, true);
        divider.setVisibility(on ? View.VISIBLE : View.INVISIBLE);
        divider.setBackgroundColor(resizing ? theme.accent : 0x40FFFFFF);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) divider.getLayoutParams();
        int h = resizing ? dp(2) : dp(1);
        if (lp.height != h) { lp.height = h; divider.setLayoutParams(lp); }
    }

    private void pickTheme() {
        String[] names = new String[LuneTheme.ALL.length];
        for (int i = 0; i < names.length; i++) names[i] = LuneTheme.ALL[i].name;
        menu("Theme", names, prefs.getInt(KEY_THEME, 0), new LuneDialog.Pick() {
            @Override public void pick(int which) {
                prefs.edit().putInt(KEY_THEME, which).apply();
                theme = LuneTheme.get(which);
                applyTheme();
                showSettings();
            }
        });
    }

    /** Long-press on the clock or date. */
    private void showClockMenu(final boolean isClock) {
        String[] items = {"Clock style",
                (isClock ? "Tap opens\t" + tapAppName(KEY_CLOCK_APP, "Alarms")
                         : "Tap opens\t" + tapAppName(KEY_DATE_APP, "Calendar"))};
        menu(isClock ? "Clock" : "Date", items, -1, new LuneDialog.Pick() {
            @Override public void pick(int which) {
                if (which == 0) showClockStyle();
                else if (isClock) pickTapApp(KEY_CLOCK_APP, "alarms");
                else pickTapApp(KEY_DATE_APP, "calendar");
            }
        });
    }

    private String[] dateNames() {
        String[] n = new String[DATE_PATTERNS.length];
        long now = System.currentTimeMillis();
        for (int i = 0; i < n.length; i++) {
            n[i] = DATE_PATTERNS[i] == null ? "Hidden"
                    : android.text.format.DateFormat.format(DATE_PATTERNS[i], now).toString();
        }
        return n;
    }

    private void showClockStyle() {
        final String[][] options = {SIZE_NAMES, FONT_NAMES, COLOR_NAMES, ALIGN_NAMES, FORMAT_NAMES,
                {"Off", "On"}, dateNames()};
        final String[] keys = {KEY_CLOCK_SIZE, KEY_CLOCK_FONT, KEY_CLOCK_COLOR, KEY_CLOCK_ALIGN,
                KEY_CLOCK_FORMAT, KEY_CLOCK_SECONDS, KEY_DATE_STYLE};
        final String[] labels = {"Size", "Font", "Color", "Position", "Format", "Seconds", "Date"};
        final int[] defaults = {1, 0, 0, 0, 0, 0, 0};
        String[] items = new String[labels.length];
        for (int i = 0; i < labels.length; i++) {
            int v = clampOpt(prefs.getInt(keys[i], defaults[i]), options[i].length);
            items[i] = labels[i] + "\t" + options[i][v];
        }
        menu("Clock style", items, -1, new LuneDialog.Pick() {
            @Override public void pick(final int row) {
                int cur = clampOpt(prefs.getInt(keys[row], defaults[row]), options[row].length);
                menu(labels[row], options[row], cur, new LuneDialog.Pick() {
                    @Override public void pick(int which) {
                        prefs.edit().putInt(keys[row], which).apply();
                        applyClockStyle();
                        showClockStyle();
                    }
                });
            }
        });
    }

    private static int clampOpt(int v, int n) { return (v >= 0 && v < n) ? v : 0; }

    private void applyClockStyle() {
        int size = SIZES[clampOpt(prefs.getInt(KEY_CLOCK_SIZE, 1), SIZES.length)];
        int font = clampOpt(prefs.getInt(KEY_CLOCK_FONT, 0), FONT_FAMILIES.length);
        int colorIdx = clampOpt(prefs.getInt(KEY_CLOCK_COLOR, 0), COLORS.length);
        int align = clampOpt(prefs.getInt(KEY_CLOCK_ALIGN, 0), 3);
        int format = clampOpt(prefs.getInt(KEY_CLOCK_FORMAT, 0), FORMAT_NAMES.length);
        boolean secs = prefs.getInt(KEY_CLOCK_SECONDS, 0) == 1;
        String datePattern = DATE_PATTERNS[clampOpt(prefs.getInt(KEY_DATE_STYLE, 0), DATE_PATTERNS.length)];

        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, secs && size > 88 ? 88 : size);
        clock.setTypeface(Typeface.create(FONT_FAMILIES[font], font == 3 ? Typeface.BOLD : Typeface.NORMAL));
        int color = colorIdx == 1 ? theme.accent : COLORS[colorIdx];
        clock.setTextColor(color);
        date.setTextColor(LuneTheme.alpha(color, Math.min(0xDD, Color.alpha(color))));

        String s = secs ? ":ss" : "";
        switch (format) {
            case 1: clock.setFormat12Hour("h:mm" + s); clock.setFormat24Hour("h:mm" + s); break;
            case 2: clock.setFormat12Hour("h:mm" + s + " a"); clock.setFormat24Hour("h:mm" + s + " a"); break;
            case 3: clock.setFormat12Hour("HH:mm" + s); clock.setFormat24Hour("HH:mm" + s); break;
            default: clock.setFormat12Hour("h:mm" + s); clock.setFormat24Hour("HH:mm" + s); break;
        }

        if (datePattern == null) {
            date.setVisibility(View.GONE);
        } else {
            date.setVisibility(View.VISIBLE);
            date.setFormat12Hour(datePattern);
            date.setFormat24Hour(datePattern);
        }

        int g = align == 1 ? Gravity.CENTER_HORIZONTAL : align == 2 ? Gravity.END : Gravity.START;
        for (View v : new View[]{clock, date}) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) v.getLayoutParams();
            lp.gravity = g;
            v.setLayoutParams(lp);
        }
    }

    private void applyTheme() {
        drawer.setBackgroundColor(LuneTheme.alpha(theme.surface, 0xF2));
        search.setTextColor(theme.text);
        search.setHintTextColor(LuneTheme.alpha(theme.text, 0x88));
        searchBg.setColor(LuneTheme.alpha(theme.text, 0x1F));
        bubbleBg.setColor(theme.accent);
        bubble.setTextColor(theme.onAccent);
        scrubber.setColors(theme.accent, theme.text);
        webRow.setTextColor(theme.text);
        playRow.setTextColor(theme.text);
        updateDivider();
        if ("themed".equals(iconProvider.style())) refreshIcons();
        adapter.notifyDataSetChanged();
        applyClockStyle();
    }

    // ------------------------------------------------------------------ launching

    private void launch(AppEntry a, View from) {
        hideKeyboard();
        noteLaunch(a.key);
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.addCategory(Intent.CATEGORY_LAUNCHER);
        i.setComponent(a.component);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        safeStart(i, from);
    }

    /** Remembers what was opened, for the drawer's recent apps and search ranking. */
    private void noteLaunch(String key) {
        Integer n = usage.get(key);
        usage.put(key, n == null ? 1 : n + 1);
        recentKeys.remove(key);
        recentKeys.add(0, key);
        while (recentKeys.size() > 12) recentKeys.remove(recentKeys.size() - 1);
        prefs.edit().putString(KEY_USAGE, joinPairs(usage))
                .putString(KEY_RECENT, TextUtils.join("\n", recentKeys)).apply();
        recentsDirty = true; // rebuilt next time the drawer opens, not under the user's finger
    }

    private void safeStart(Intent i, View from) {
        Bundle opts = null;
        if (from != null) {
            int[] loc = new int[2];
            from.getLocationOnScreen(loc);
            i.setSourceBounds(new Rect(loc[0], loc[1], loc[0] + from.getWidth(), loc[1] + from.getHeight()));
            opts = ActivityOptions.makeClipRevealAnimation(from, 0, 0,
                    from.getWidth(), from.getHeight()).toBundle();
        }
        if ((i.getFlags() & Intent.FLAG_ACTIVITY_NEW_TASK) == 0) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i, opts);
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't open that", Toast.LENGTH_SHORT).show();
        }
    }

    // ------------------------------------------------------------------ clock/date app

    /** Opens the app chosen for this slot. Returns false if none is set (or it's gone). */
    private boolean openChosenApp(String prefKey, View from) {
        String k = prefs.getString(prefKey, null);
        if (k == null) return false;
        AppEntry a = byKey.get(k);
        if (a == null) return false;
        launch(a, from);
        return true;
    }

    private void pickTapApp(final String prefKey, String defaultName) {
        final List<AppEntry> choices = new ArrayList<>(apps);
        String[] labels = new String[choices.size() + 1];
        labels[0] = "Default (" + defaultName + ")";
        String current = prefs.getString(prefKey, null);
        int checked = 0;
        for (int i = 0; i < choices.size(); i++) {
            labels[i + 1] = choices.get(i).label;
            if (choices.get(i).key.equals(current)) checked = i + 1;
        }
        String title = KEY_CLOCK_APP.equals(prefKey) ? "Tapping the clock opens"
                : KEY_DATE_APP.equals(prefKey) ? "Tapping the date opens"
                : KEY_SWIPE_LEFT_APP.equals(prefKey) ? "Swiping left opens" : "Swiping right opens";
        if (!KEY_CLOCK_APP.equals(prefKey) && !KEY_DATE_APP.equals(prefKey)) labels[0] = "Nothing";
        menu(title, labels, checked, new LuneDialog.Pick() {
            @Override public void pick(int which) {
                if (which == 0) prefs.edit().remove(prefKey).apply();
                else prefs.edit().putString(prefKey, choices.get(which - 1).key).apply();
            }
        });
    }

    // ------------------------------------------------------------------ double-tap to lock

    private void toggleDoubleTap() {
        boolean on = !prefs.getBoolean(KEY_DOUBLE_TAP, false);
        if (on && android.os.Build.VERSION.SDK_INT < 28) {
            Toast.makeText(this, "Double-tap to lock needs Android 9 or newer", Toast.LENGTH_LONG).show();
            return;
        }
        prefs.edit().putBoolean(KEY_DOUBLE_TAP, on).apply();
        if (on && !LockService.isRunning()) {
            Toast.makeText(this, "Last step: turn on \"Lune: double-tap to lock\" here",
                    Toast.LENGTH_LONG).show();
            safeStart(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), null);
        } else {
            showSettings();
        }
    }

    // ------------------------------------------------------------------ backup / restore

    // Widgets aren't backed up: their ids belong to this install and can't be moved.

    private void startBackup() {
        String day = android.text.format.DateFormat.format("yyyy-MM-dd", System.currentTimeMillis()).toString();
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/json")
                .putExtra(Intent.EXTRA_TITLE, "lune-backup-" + day + ".json");
        try { startActivityForResult(i, REQ_EXPORT); }
        catch (Exception e) { Toast.makeText(this, "No file picker found", Toast.LENGTH_SHORT).show(); }
    }

    private void startRestore() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*")
                .putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain",
                        "application/octet-stream"});
        try { startActivityForResult(i, REQ_IMPORT); }
        catch (Exception e) { Toast.makeText(this, "No file picker found", Toast.LENGTH_SHORT).show(); }
    }

    private void writeBackup(Uri uri) {
        try {
            JSONObject values = new JSONObject();
            for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
                if (KEY_WIDGETS.equals(e.getKey())) continue;
                Object v = e.getValue();
                JSONObject item = new JSONObject();
                if (v instanceof Set) {
                    JSONArray arr = new JSONArray();
                    for (Object o : (Set<?>) v) arr.put(String.valueOf(o));
                    item.put("type", "set").put("value", arr);
                } else if (v instanceof Boolean) item.put("type", "bool").put("value", v);
                else if (v instanceof Integer) item.put("type", "int").put("value", v);
                else if (v instanceof Long) item.put("type", "long").put("value", v);
                else if (v instanceof Float) item.put("type", "float").put("value", ((Float) v).doubleValue());
                else if (v instanceof String) item.put("type", "string").put("value", v);
                else continue;
                values.put(e.getKey(), item);
            }
            JSONObject root = new JSONObject().put("lune_backup", 1).put("prefs", values);
            OutputStream out = getContentResolver().openOutputStream(uri, "wt");
            if (out == null) throw new java.io.IOException("can't open file");
            try { out.write(root.toString(2).getBytes("UTF-8")); } finally { out.close(); }
            Toast.makeText(this, "Settings backed up", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Backup failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void readBackup(Uri uri) {
        JSONObject values;
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) throw new java.io.IOException("can't open file");
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            try {
                byte[] b = new byte[8192];
                int n;
                while ((n = in.read(b)) > 0) {
                    buf.write(b, 0, n);
                    if (buf.size() > 2 * 1024 * 1024) throw new java.io.IOException("file is too big");
                }
            } finally { in.close(); }
            JSONObject root = new JSONObject(buf.toString("UTF-8"));
            if (root.optInt("lune_backup", 0) != 1) throw new Exception("not a Lune backup");
            values = root.getJSONObject("prefs");
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't restore: " + e.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }
        // Keep this phone's widgets; replace everything else.
        SharedPreferences.Editor ed = prefs.edit();
        for (String k : prefs.getAll().keySet()) if (!KEY_WIDGETS.equals(k)) ed.remove(k);
        java.util.Iterator<String> it = values.keys();
        while (it.hasNext()) {
            String k = it.next();
            if (KEY_WIDGETS.equals(k)) continue;
            JSONObject item = values.optJSONObject(k);
            if (item == null) continue;
            String type = item.optString("type");
            try {
                switch (type) {
                    case "set": {
                        JSONArray arr = item.getJSONArray("value");
                        Set<String> set = new HashSet<>();
                        for (int i = 0; i < arr.length(); i++) set.add(arr.getString(i));
                        ed.putStringSet(k, set);
                        break;
                    }
                    case "bool": ed.putBoolean(k, item.getBoolean("value")); break;
                    case "int": ed.putInt(k, item.getInt("value")); break;
                    case "long": ed.putLong(k, item.getLong("value")); break;
                    case "float": ed.putFloat(k, (float) item.getDouble("value")); break;
                    case "string": ed.putString(k, item.getString("value")); break;
                }
            } catch (Exception ignored) { } // skip a bad entry, keep the rest
        }
        ed.commit();
        Toast.makeText(this, "Settings restored", Toast.LENGTH_SHORT).show();
        recreate(); // simplest way to rebuild every view from the new settings
    }

    // ------------------------------------------------------------------ widgets

    private void pickWidget() {
        List<AppWidgetProviderInfo> raw = widgetManager.getInstalledProviders();
        final List<AppWidgetProviderInfo> infos = new ArrayList<>();
        final List<String> labels = new ArrayList<>();
        for (AppWidgetProviderInfo info : raw) {
            String app;
            try {
                app = pm.getApplicationLabel(pm.getApplicationInfo(info.provider.getPackageName(), 0)).toString();
            } catch (Exception e) { app = info.provider.getPackageName(); }
            String w = info.loadLabel(pm);
            infos.add(info);
            labels.add(w == null || w.equals(app) ? app : app + " — " + w);
        }
        // Sort by label, keeping infos aligned.
        final Collator col = Collator.getInstance();
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < infos.size(); i++) order.add(i);
        Collections.sort(order, new Comparator<Integer>() {
            @Override public int compare(Integer a, Integer b) { return col.compare(labels.get(a), labels.get(b)); }
        });
        final AppWidgetProviderInfo[] sorted = new AppWidgetProviderInfo[order.size()];
        String[] names = new String[order.size()];
        for (int i = 0; i < order.size(); i++) {
            sorted[i] = infos.get(order.get(i));
            names[i] = labels.get(order.get(i));
        }
        if (names.length == 0) {
            Toast.makeText(this, "No widgets installed", Toast.LENGTH_SHORT).show();
            return;
        }
        menu("Add widget", names, -1, new LuneDialog.Pick() {
            @Override public void pick(int which) { bindWidget(sorted[which]); }
        });
    }

    private void bindWidget(AppWidgetProviderInfo info) {
        int id = widgetHost.allocateAppWidgetId();
        if (widgetManager.bindAppWidgetIdIfAllowed(id, info.provider)) {
            configureOrAdd(id);
        } else {
            // First time: Android asks you to allow Lune to create widgets.
            pendingWidgetId = id;
            Intent i = new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND);
            i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
            i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider);
            try { startActivityForResult(i, REQ_BIND); }
            catch (Exception e) { widgetHost.deleteAppWidgetId(id); pendingWidgetId = -1; }
        }
    }

    private void configureOrAdd(int id) {
        AppWidgetProviderInfo info = widgetManager.getAppWidgetInfo(id);
        if (info != null && info.configure != null) {
            pendingWidgetId = id;
            try {
                widgetHost.startAppWidgetConfigureActivityForResult(this, id, 0, REQ_CONFIGURE, null);
                return;
            } catch (Exception ignored) { /* fall through and just add it */ }
        }
        addWidget(id, defaultHeightDp(info));
    }

    @Override
    protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req == REQ_EXPORT || req == REQ_IMPORT) {
            if (result == RESULT_OK && data != null && data.getData() != null) {
                if (req == REQ_EXPORT) writeBackup(data.getData()); else readBackup(data.getData());
            }
            return;
        }
        if (req != REQ_BIND && req != REQ_CONFIGURE) return;
        int id = pendingWidgetId;
        if (data != null) id = data.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        pendingWidgetId = -1;
        if (id < 0) return;
        if (result != RESULT_OK) { widgetHost.deleteAppWidgetId(id); return; }
        if (req == REQ_BIND) configureOrAdd(id);
        else addWidget(id, defaultHeightDp(widgetManager.getAppWidgetInfo(id)));
    }

    private int defaultHeightDp(AppWidgetProviderInfo info) {
        if (info == null) return 120;
        float density = getResources().getDisplayMetrics().density;
        int h = (int) (info.minHeight / density);
        return Math.max(80, Math.min(h, 400));
    }

    private void addWidget(int id, int heightDp) {
        // Don't let a new widget push pinned apps off the screen.
        int room = (int) (Math.max(0, freeHomeSpace() - dp(12)) / getResources().getDisplayMetrics().density);
        if (room < 48) {
            widgetHost.deleteAppWidgetId(id);
            Toast.makeText(this, "No room for a widget. Unpin an app or shrink another widget.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        widgetIds.add(id);
        widgetHeights.put(id, Math.min(heightDp, room));
        widgetWidths.put(id, 0);
        saveWidgets();
        renderWidgets();
    }

    private void restoreWidgets() {
        widgetIds.clear();
        widgetHeights.clear();
        widgetWidths.clear();
        String raw = prefs.getString(KEY_WIDGETS, "");
        for (String line : raw.split("\n")) {
            String[] p = line.split(":");
            if (p.length < 2) continue;
            try {
                int id = Integer.parseInt(p[0]);
                if (widgetManager.getAppWidgetInfo(id) == null) { // provider uninstalled
                    widgetHost.deleteAppWidgetId(id);
                    continue;
                }
                widgetIds.add(id);
                widgetHeights.put(id, Integer.parseInt(p[1]));
                widgetWidths.put(id, p.length > 2 ? Integer.parseInt(p[2]) : 0);
            } catch (NumberFormatException ignored) { }
        }
        // Release any widget slot Android still holds for us but we don't show
        // (e.g. Lune was closed while a widget was being added). API 26+.
        try {
            int[] held = (int[]) android.appwidget.AppWidgetHost.class
                    .getMethod("getAppWidgetIds").invoke(widgetHost);
            for (int id : held) if (!widgetIds.contains(id)) widgetHost.deleteAppWidgetId(id);
        } catch (Exception ignored) { }
        saveWidgets();
        renderWidgets();
    }

    private void saveWidgets() {
        StringBuilder sb = new StringBuilder();
        for (int id : widgetIds) {
            sb.append(id).append(':').append(widgetHeights.get(id)).append(':')
              .append(widgetWidths.containsKey(id) ? widgetWidths.get(id) : 0).append('\n');
        }
        prefs.edit().putString(KEY_WIDGETS, sb.toString()).apply();
    }

    private int fullWidthDp() {
        float d = getResources().getDisplayMetrics().density;
        return (int) (getResources().getDisplayMetrics().widthPixels / d) - 56;
    }

    private void renderWidgets() {
        widgetContainer.removeAllViews();
        widgetCells.clear();
        for (final int id : widgetIds) {
            AppWidgetProviderInfo info = widgetManager.getAppWidgetInfo(id);
            if (info == null) continue;
            AppWidgetHostView v = widgetHost.createView(getApplicationContext(), id, info);
            int h = widgetHeights.get(id);
            int w = widgetWidths.containsKey(id) ? widgetWidths.get(id) : 0;
            int wdp = w == 0 ? fullWidthDp() : w;
            v.updateAppWidgetSize(null, wdp, h, wdp, h);
            if (v instanceof Widgets.LongPressView) {
                ((Widgets.LongPressView) v).setLongPress(new View.OnLongClickListener() {
                    @Override public boolean onLongClick(View view) { showWidgetMenu(id, view); return true; }
                });
            }
            FrameLayout cell = new FrameLayout(this);
            cell.addView(v, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    w == 0 ? ViewGroup.LayoutParams.MATCH_PARENT : dp(w), dp(h));
            lp.bottomMargin = dp(12);
            widgetContainer.addView(cell, lp);
            widgetCells.put(id, cell);
        }
    }

    // ---- room on the home screen

    /** Pixels left over on home after clock, date, widgets and pinned apps. */
    private int freeHomeSpace() {
        if (home.getHeight() == 0) return Integer.MAX_VALUE;
        int avail = home.getHeight() - home.getPaddingTop() - home.getPaddingBottom();
        int w = home.getWidth() - home.getPaddingLeft() - home.getPaddingRight();
        int used = 0;
        for (int i = 0; i < home.getChildCount(); i++) {
            View c = home.getChildAt(i);
            if (c == spacer || c.getVisibility() == View.GONE) continue;
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) c.getLayoutParams();
            used += lp.topMargin + lp.bottomMargin;
            if (c == widgetContainer) {
                for (int j = 0; j < widgetContainer.getChildCount(); j++) {
                    LinearLayout.LayoutParams cl =
                            (LinearLayout.LayoutParams) widgetContainer.getChildAt(j).getLayoutParams();
                    used += cl.height + cl.topMargin + cl.bottomMargin;
                }
            } else if (c == favContainer && favKeys.isEmpty()) {
                // Nothing pinned: the container only holds the "swipe up" hint, which
                // disappears as soon as an app is pinned, so it isn't counted.
            } else {
                c.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                used += c.getMeasuredHeight();
            }
        }
        home.requestLayout();
        return avail - used;
    }

    private int favRowHeight() {
        for (int i = 0; i < favContainer.getChildCount(); i++) {
            View r = favContainer.getChildAt(i);
            if (r instanceof LinearLayout && r.getHeight() > 0) return r.getHeight();
        }
        return dp(54);
    }

    // ---- drag to resize

    private void startResize(int id) {
        endResize();
        FrameLayout cell = widgetCells.get(id);
        if (cell == null) return;
        resizingId = id;
        resizeFrame = new ResizeFrame(cell);
        cell.addView(resizeFrame, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        updateDivider();
        Toast.makeText(this, "Drag to resize, up to the line. Tap outside when done.", Toast.LENGTH_SHORT).show();
    }

    private void endResize() {
        if (resizingId < 0) return;
        FrameLayout cell = widgetCells.get(resizingId);
        if (cell != null && resizeFrame != null) {
            cell.removeView(resizeFrame);
            float d = getResources().getDisplayMetrics().density;
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) cell.getLayoutParams();
            int h = Math.round(lp.height / d);
            int w = lp.width == ViewGroup.LayoutParams.MATCH_PARENT ? 0 : Math.round(lp.width / d);
            if (w >= fullWidthDp() - 4) w = 0;
            widgetHeights.put(resizingId, h);
            widgetWidths.put(resizingId, w);
            saveWidgets();
            int wdp = w == 0 ? fullWidthDp() : w;
            View v = cell.getChildAt(0);
            if (v instanceof AppWidgetHostView) ((AppWidgetHostView) v).updateAppWidgetSize(null, wdp, h, wdp, h);
        }
        resizingId = -1;
        resizeFrame = null;
        updateDivider();
    }

    /** Outline with handles drawn over a widget; dragging anywhere on it resizes. */
    private final class ResizeFrame extends View {
        private final FrameLayout cell;
        private final android.graphics.Paint line = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint dot = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint shade = new android.graphics.Paint();
        private float downX, downY;
        private int startW, startH, maxH, maxW;

        ResizeFrame(FrameLayout cell) {
            super(MainActivity.this);
            this.cell = cell;
            line.setStyle(android.graphics.Paint.Style.STROKE);
            line.setStrokeWidth(dp(2));
            line.setColor(theme.accent);
            dot.setColor(theme.accent);
            shade.setColor(LuneTheme.alpha(theme.accent, 0x33));
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            float w = getWidth(), h = getHeight(), r = dp(7), in = dp(2);
            c.drawRect(0, 0, w, h, shade);
            c.drawRoundRect(in, in, w - in, h - in, dp(12), dp(12), line);
            c.drawCircle(w / 2f, h - in, r, dot);   // bottom
            c.drawCircle(w - in, h / 2f, r, dot);   // right
            c.drawCircle(w - in, h - in, r * 1.3f, dot); // corner
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) cell.getLayoutParams();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    getParent().requestDisallowInterceptTouchEvent(true);
                    downX = e.getRawX(); downY = e.getRawY();
                    startW = cell.getWidth(); startH = cell.getHeight();
                    maxW = widgetContainer.getWidth();
                    maxH = startH + Math.max(0, freeHomeSpace());
                    return true;
                case MotionEvent.ACTION_MOVE:
                    int nh = (int) (startH + (e.getRawY() - downY));
                    int nw = (int) (startW + (e.getRawX() - downX));
                    lp.height = Math.max(dp(48), Math.min(maxH, nh));
                    int cw = Math.max(dp(100), Math.min(maxW, nw));
                    lp.width = cw >= maxW - dp(4) ? ViewGroup.LayoutParams.MATCH_PARENT : cw;
                    cell.setLayoutParams(lp);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    return true;
            }
            return true;
        }
    }

    private void showWidgetMenu(final int id, View anchor) {
        final int idx = widgetIds.indexOf(id);
        final List<Integer> ids = new ArrayList<>();
        final List<String> names = new ArrayList<>();
        ids.add(W_RESIZE); names.add("Resize");
        if (idx > 0) { ids.add(W_UP); names.add("Move up"); }
        if (idx >= 0 && idx < widgetIds.size() - 1) { ids.add(W_DOWN); names.add("Move down"); }
        ids.add(W_REMOVE); names.add("Remove widget");
        menu("Widget", names, -1, new LuneDialog.Pick() {
            @Override public void pick(int which) {
                int i = widgetIds.indexOf(id);
                switch (ids.get(which)) {
                    case W_RESIZE: startResize(id); return;
                    case W_UP: if (i > 0) Collections.swap(widgetIds, i, i - 1); break;
                    case W_DOWN: if (i >= 0 && i < widgetIds.size() - 1) Collections.swap(widgetIds, i, i + 1); break;
                    case W_REMOVE:
                        widgetIds.remove(Integer.valueOf(id));
                        widgetHeights.remove(id);
                        widgetWidths.remove(id);
                        widgetHost.deleteAppWidgetId(id);
                        break;
                }
                saveWidgets();
                renderWidgets();
            }
        });
    }

    // ------------------------------------------------------------------ icons

    private void loadIcon(final AppEntry a, final ImageView iv) {
        iv.setTag(a.key);
        if (!iconProvider.showIcons()) { iv.setVisibility(View.GONE); return; }
        iv.setVisibility(View.VISIBLE);
        Drawable cached = icons.get(a.key);
        if (cached != null) { iv.setImageDrawable(copy(cached)); return; }
        iv.setImageDrawable(null);
        final int gen = iconGen;
        bg.execute(new Runnable() {
            @Override public void run() {
                final Drawable fd = iconProvider.get(a.component);
                if (fd == null) return;
                ui.post(new Runnable() {
                    @Override public void run() {
                        if (gen != iconGen) return; // style changed while this was loading
                        icons.put(a.key, fd);
                        if (a.key.equals(iv.getTag())) iv.setImageDrawable(copy(fd));
                    }
                });
            }
        });
    }

    /** Each ImageView gets its own Drawable instance so bounds don't fight. */
    private Drawable copy(Drawable d) {
        Drawable.ConstantState cs = d.getConstantState();
        return cs != null ? cs.newDrawable(getResources()).mutate() : d;
    }

    // ------------------------------------------------------------------ adapter

    private final class AppAdapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int p) { return shown.get(p); }
        @Override public long getItemId(int p) { return p; }

        @Override
        public View getView(int pos, View convert, ViewGroup parent) {
            LinearLayout cell, row;
            ImageView iv;
            TextView tv, section;
            if (convert == null) {
                cell = new LinearLayout(MainActivity.this);
                cell.setOrientation(LinearLayout.VERTICAL);
                section = new TextView(MainActivity.this);
                section.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                section.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                section.setPadding(dp(24), dp(12), dp(24), dp(4));
                section.setClickable(true); // a label, not part of the app row below it
                cell.addView(section);
                row = new LinearLayout(MainActivity.this);
                row.setDuplicateParentStateEnabled(true); // show the press ripple on the app row
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(24), 0, dp(8), 0);
                row.setMinimumHeight(dp(58));
                row.setBackground(selectableBg());
                iv = new ImageView(MainActivity.this);
                row.addView(iv, new LinearLayout.LayoutParams(dp(40), dp(40)));
                tv = new TextView(MainActivity.this);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
                tv.setTextColor(0xFFFFFFFF);
                tv.setSingleLine(true);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                lp.leftMargin = dp(18);
                row.addView(tv, lp);
                cell.addView(row, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                cell.setLayoutParams(new ListView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            } else {
                cell = (LinearLayout) convert;
                section = (TextView) cell.getChildAt(0);
                row = (LinearLayout) cell.getChildAt(1);
                iv = (ImageView) row.getChildAt(0);
                tv = (TextView) row.getChildAt(1);
            }
            String head = recentCount == 0 ? null : pos == 0 ? "Recent" : pos == recentCount ? "All apps" : null;
            section.setVisibility(head == null ? View.GONE : View.VISIBLE);
            section.setText(head);
            section.setTextColor(theme.accent);
            AppEntry a = shown.get(pos);
            styleLabel(tv, DRAWER_SIZES);
            ((LinearLayout.LayoutParams) tv.getLayoutParams()).leftMargin =
                    iconProvider.showIcons() ? dp(18) : 0;
            tv.setTextColor(theme.text);
            tv.setText(a.label);
            tv.setAlpha(hidden.contains(a.key) ? 0.5f : 1f);
            loadIcon(a, iv);
            return cell;
        }
    }
}
