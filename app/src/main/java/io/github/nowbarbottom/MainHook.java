package io.github.nowbarbottom;

import android.content.res.Resources;
import android.view.View;
import android.view.ViewGroup;

import java.util.concurrent.ConcurrentHashMap;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class MainHook implements IXposedHookLoadPackage {

    private static final String TAG = "NowBarBottom";

    // Bottom margin as a fraction of the screen height. Smaller = lower.
    private static final float BOTTOM_MARGIN_RATIO = 0.035f;

    private static final String TARGET_VIEW_NAME = "nowbar_card_container";

    private static final ConcurrentHashMap<Long, String> NAME_CACHE = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, Boolean> LOGGED = new ConcurrentHashMap<>();

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        String pkg = lpparam.packageName;
        if (!"com.android.systemui".equals(pkg)
                && !"com.samsung.android.app.aodservice".equals(pkg)) {
            return;
        }
        try {
            XposedHelpers.findAndHookMethod(View.class, "setLayoutParams",
                    ViewGroup.LayoutParams.class, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                handle((View) param.thisObject, (ViewGroup.LayoutParams) param.args[0]);
                            } catch (Throwable t) {
                                XposedBridge.log(TAG + ": " + t);
                            }
                        }
                    });
            XposedBridge.log(TAG + ": hooked in " + pkg);
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": hook failed in " + pkg + ": " + t);
        }
    }

    private static void handle(View view, ViewGroup.LayoutParams lp) {
        if (!(lp instanceof ViewGroup.MarginLayoutParams)) return;
        int id = view.getId();
        if (id == View.NO_ID) return;

        Resources res = view.getResources();
        long key = ((long) System.identityHashCode(res) << 32) | (id & 0xffffffffL);
        String name = NAME_CACHE.get(key);
        if (name == null) {
            name = "";
            try {
                name = res.getResourceEntryName(id);
            } catch (Throwable ignored) {
            }
            NAME_CACHE.put(key, name);
        }
        if (name.isEmpty()) return;

        boolean exact = TARGET_VIEW_NAME.equals(name);
        if (!exact && !name.toLowerCase().contains("nowbar")) return;

        ViewGroup.MarginLayoutParams m = (ViewGroup.MarginLayoutParams) lp;
        int target = Math.round(res.getDisplayMetrics().heightPixels * BOTTOM_MARGIN_RATIO);
        int before = m.bottomMargin;
        boolean apply = exact && before > target;
        if (apply) {
            m.bottomMargin = target;
        }

        String logKey = name + ":" + before;
        if (LOGGED.size() < 300 && LOGGED.putIfAbsent(logKey, Boolean.TRUE) == null) {
            XposedBridge.log(TAG + ": view=" + name + " bottomMargin=" + before
                    + " target=" + target + (apply ? " APPLIED" : ""));
        }
    }
}
