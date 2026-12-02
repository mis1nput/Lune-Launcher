package dev.lune.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Produces app icons in the chosen style:
 *   system, circle, squircle, square, themed (monochrome), none, or "pack:<package>"
 * Icon packs use the common ADW / Nova format (appfilter.xml).
 */
final class IconProvider {

    static final String[] STYLE_IDS = {"system", "circle", "squircle", "square", "themed", "none"};
    static final String[] STYLE_NAMES = {"System", "Circle", "Squircle", "Rounded square", "Themed", "No icons"};

    private static final String[] PACK_ACTIONS = {
            "org.adw.launcher.THEMES", "com.novalauncher.THEME", "com.teslacoilsw.launcher.THEME"};

    private final Context ctx;
    private final PackageManager pm;
    private final int sizePx;
    private String style = "system";
    private int accent = 0xFFB4C6FF, surface = 0xFF1A1B24;

    // icon pack state
    private String packPkg;
    private Resources packRes;
    private Map<String, String> packMap;

    IconProvider(Context c) {
        ctx = c;
        pm = c.getPackageManager();
        sizePx = (int) (48 * c.getResources().getDisplayMetrics().density);
    }

    synchronized void configure(String style, int accent, int surface) {
        this.style = style == null ? "system" : style;
        this.accent = accent;
        this.surface = surface;
        if (this.style.startsWith("pack:")) {
            String p = this.style.substring(5);
            if (!p.equals(packPkg)) loadPack(p);
        } else {
            packPkg = null; packRes = null; packMap = null;
        }
    }

    synchronized String style() { return style; }

    boolean showIcons() { return !"none".equals(style); }

    /** Installed icon packs: package -> label. */
    Map<String, String> listPacks() {
        Map<String, String> out = new LinkedHashMap<>();
        for (String action : PACK_ACTIONS) {
            List<ResolveInfo> ris = pm.queryIntentActivities(new Intent(action), 0);
            for (ResolveInfo ri : ris) {
                String p = ri.activityInfo.packageName;
                if (!out.containsKey(p)) out.put(p, String.valueOf(ri.loadLabel(pm)));
            }
        }
        return out;
    }

    /** Called on a background thread. */
    synchronized Drawable get(ComponentName cn) {
        Drawable base;
        try { base = pm.getActivityIcon(cn); }
        catch (Exception e) { base = pm.getDefaultActivityIcon(); }

        switch (style) {
            case "system": return base;
            case "circle": case "squircle": case "square": return shaped(base, style);
            case "themed": return themed(base);
            case "none": return null;
        }
        if (packMap != null) {
            Drawable d = fromPack(cn);
            if (d != null) return d;
        }
        return base;
    }

    // ------------------------------------------------------------------ shapes

    private Path shape(String s, float n) {
        Path p = new Path();
        if ("circle".equals(s) || "themed".equals(s)) {
            p.addCircle(n / 2f, n / 2f, n / 2f, Path.Direction.CW);
        } else if ("squircle".equals(s)) {
            // Superellipse-ish: four cubic corners.
            float k = n * 0.08f;
            p.moveTo(n / 2f, 0);
            p.cubicTo(n - k, 0, n, k, n, n / 2f);
            p.cubicTo(n, n - k, n - k, n, n / 2f, n);
            p.cubicTo(k, n, 0, n - k, 0, n / 2f);
            p.cubicTo(0, k, k, 0, n / 2f, 0);
            p.close();
        } else {
            float r = n * 0.22f;
            p.addRoundRect(0, 0, n, n, r, r, Path.Direction.CW);
        }
        return p;
    }

    private static Object call(Drawable d, String method) {
        try {
            Method m = d.getClass().getMethod(method);
            return m.invoke(d);
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean isAdaptive(Drawable d) {
        try {
            return Class.forName("android.graphics.drawable.AdaptiveIconDrawable").isInstance(d);
        } catch (Exception e) {
            return false;
        }
    }

    /** Draws an adaptive icon's layers full-bleed, or a legacy icon on a light plate. */
    private Drawable shaped(Drawable base, String s) {
        int n = sizePx;
        Bitmap bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.clipPath(shape(s, n));
        if (isAdaptive(base)) {
            int inset = n / 4; // layers are 108dp with a 72dp safe zone
            Object bg = call(base, "getBackground"), fg = call(base, "getForeground");
            for (Object o : new Object[]{bg, fg}) {
                if (o instanceof Drawable) {
                    Drawable d = (Drawable) o;
                    d.setBounds(-inset, -inset, n + inset, n + inset);
                    d.draw(c);
                }
            }
        } else {
            c.drawColor(0xFFF4F4F6);
            int pad = (int) (n * 0.14f);
            base.setBounds(pad, pad, n - pad, n - pad);
            base.draw(c);
        }
        return new BitmapDrawable(ctx.getResources(), bmp);
    }

    /** Android 13 style: the app's monochrome layer in the accent color on a dark disc. */
    private Drawable themed(Drawable base) {
        int n = sizePx;
        Bitmap bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.clipPath(shape("circle", n));
        c.drawColor(surface);
        Object mono = isAdaptive(base) ? call(base, "getMonochrome") : null;
        if (mono instanceof Drawable) {
            Drawable m = ((Drawable) mono).mutate();
            int inset = n / 4;
            m.setBounds(-inset, -inset, n + inset, n + inset);
            m.setColorFilter(new PorterDuffColorFilter(accent, PorterDuff.Mode.SRC_IN));
            m.draw(c);
        } else {
            // No monochrome layer. Adaptive icons: use the foreground's outline as a silhouette.
            // Legacy icons: a small greyscale copy, tinted, so it still sits in the set.
            Object fg = isAdaptive(base) ? call(base, "getForeground") : null;
            if (fg instanceof Drawable) {
                Drawable f = ((Drawable) fg).mutate();
                int inset = n / 4;
                f.setBounds(-inset, -inset, n + inset, n + inset);
                f.setColorFilter(new PorterDuffColorFilter(accent, PorterDuff.Mode.SRC_IN));
                f.draw(c);
            } else {
                Drawable d = base.getConstantState() != null
                        ? base.getConstantState().newDrawable().mutate() : base;
                ColorMatrix cm = new ColorMatrix();
                cm.setSaturation(0);
                d.setColorFilter(new ColorMatrixColorFilter(cm));
                int pad = (int) (n * 0.24f);
                d.setBounds(pad, pad, n - pad, n - pad);
                c.saveLayer(0, 0, n, n, new Paint());
                d.draw(c);
                Paint tint = new Paint();
                tint.setColor(accent);
                tint.setAlpha(140);
                tint.setXfermode(new android.graphics.PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
                c.drawRect(0, 0, n, n, tint);
                c.restore();
            }
        }
        return new BitmapDrawable(ctx.getResources(), bmp);
    }

    // ------------------------------------------------------------------ icon packs

    private void loadPack(String pkg) {
        packPkg = pkg;
        packRes = null;
        packMap = null;
        try {
            Resources res = pm.getResourcesForApplication(pkg);
            Map<String, String> map = new HashMap<>();
            XmlPullParser xp = null;
            InputStream in = null;
            int id = res.getIdentifier("appfilter", "xml", pkg);
            if (id != 0) {
                xp = res.getXml(id);
            } else {
                in = ctx.createPackageContext(pkg, 0).getAssets().open("appfilter.xml");
                xp = XmlPullParserFactory.newInstance().newPullParser();
                xp.setInput(in, "utf-8");
            }
            for (int ev = xp.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = xp.next()) {
                if (ev == XmlPullParser.START_TAG && "item".equals(xp.getName())) {
                    String comp = xp.getAttributeValue(null, "component");
                    String draw = xp.getAttributeValue(null, "drawable");
                    if (comp == null || draw == null) continue;
                    int a = comp.indexOf('{'), b = comp.lastIndexOf('}');
                    if (a >= 0 && b > a) comp = comp.substring(a + 1, b);
                    if (!map.containsKey(comp)) map.put(comp, draw);
                }
            }
            if (in != null) in.close();
            packRes = res;
            packMap = map;
        } catch (Exception e) {
            packMap = null;
        }
    }

    private Drawable fromPack(ComponentName cn) {
        String key = cn.getPackageName() + "/" + cn.getClassName();
        String name = packMap.get(key);
        if (name == null) return null;
        int id = packRes.getIdentifier(name, "drawable", packPkg);
        if (id == 0) id = packRes.getIdentifier(name, "mipmap", packPkg);
        if (id == 0) return null;
        try {
            return packRes.getDrawable(id, null);
        } catch (Exception e) {
            return null;
        }
    }

    static List<String> styleIds() {
        List<String> l = new ArrayList<>();
        for (String s : STYLE_IDS) l.add(s);
        return l;
    }
}
