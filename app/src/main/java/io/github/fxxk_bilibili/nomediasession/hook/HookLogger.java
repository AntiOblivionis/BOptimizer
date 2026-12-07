package io.github.fxxk_bilibili.nomediasession.hook;

import android.util.Log;

import de.robv.android.xposed.XposedBridge;
import io.github.fxxk_bilibili.nomediasession.BuildConfig;

public final class HookLogger {
    private static final String TAG = "BOptimizer";

    private HookLogger() {}

    public static void i(String message) {
        if (!BuildConfig.LOG_ENABLED) {
            return;
        }
        Log.i(TAG, message);
        XposedBridge.log(TAG + ": " + message);
    }

    public static void e(String message, Throwable tr) {
        if (!BuildConfig.LOG_ENABLED) {
            return;
        }
        Log.e(TAG, message, tr);
        XposedBridge.log(TAG + ": " + message);
        if (tr != null) {
            XposedBridge.log(tr);
        }
    }
}
