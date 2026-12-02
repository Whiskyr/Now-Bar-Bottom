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

    private static final ConcurrentHashMap<Long, Boolean> NAME_CACHE = new ConcurrentHashMap<>();
    private static volatile int lastLoggedMargin = Integer.MIN_VALUE;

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
        if (id == View.NO_ID || (id >>> 24) != 0x7f) return;

        Resources res = view.getResources();
        long key = ((long) System.identityHashCode(res) << 32) | (id & 0xffffffffL);
        Boolean hit = NAME_CACHE.get(key);
        if (hit == null) {
            boolean match = false;
            try {
                match = TARGET_VIEW_NAME.equals(res.getResourceEntryName(id));
            } catch (Throwable ignored) {
            }
            hit = match;
            NAME_CACHE.put(key, hit);
        }
        if (!hit) return;

        ViewGroup.MarginLayoutParams m = (ViewGroup.MarginLayoutParams) lp;
        int target = Math.round(res.getDisplayMetrics().heightPixels * BOTTOM_MARGIN_RATIO);
        if (m.bottomMargin > target) {
            if (lastLoggedMargin != m.bottomMargin) {
                lastLoggedMargin = m.bottomMargin;
                XposedBridge.log(TAG + ": bottomMargin " + m.bottomMargin + " -> " + target);
            }
            m.bottomMargin = target;
        }
    }
}
