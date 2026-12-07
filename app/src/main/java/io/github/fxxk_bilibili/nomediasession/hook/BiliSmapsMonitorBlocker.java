package io.github.fxxk_bilibili.nomediasession.hook;

import android.os.Debug;

import java.util.concurrent.atomic.AtomicBoolean;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Blocks Bilibili's periodic /proc/<pid>/smaps kernel scan that causes ~600ms CPU spikes
 * and ~0.5s frame drops every 10 seconds during playback.
 *
 * Two-layer defense:
 * 1. Short-circuits kntr.base.basicstate.monitors.CpuAndMemoryMonitor$start$1$sampleJob$1#invokeSuspend
 *    so the 10-second polling coroutine exits cleanly on entry without timers, /proc reads, or DB writes.
 * 2. Neutralizes android.os.Debug#getMemoryInfo(Debug.MemoryInfo) inside Bilibili processes as an
 *    obfuscation-proof fallback covering future Bilibili updates and dynamically loaded APM bundles.
 */
public final class BiliSmapsMonitorBlocker {
    private static final String SAMPLE_JOB_CLASS =
            "kntr.base.basicstate.monitors.CpuAndMemoryMonitor$start$1$sampleJob$1";
    private static final String KOTLIN_UNIT_CLASS = "kotlin.Unit";

    private static final AtomicBoolean DEBUG_HOOK_INSTALLED = new AtomicBoolean(false);

    private BiliSmapsMonitorBlocker() {}

    public static void install(XC_LoadPackage.LoadPackageParam lpparam) {
        installDebugMemoryInfoHook(lpparam.processName);
        installCpuAndMemorySampleJobHook(lpparam.classLoader, lpparam.processName);
    }

    private static void installDebugMemoryInfoHook(final String processName) {
        if (!DEBUG_HOOK_INSTALLED.compareAndSet(false, true)) {
            return;
        }
        try {
            XposedHelpers.findAndHookMethod(
                    Debug.class,
                    "getMemoryInfo",
                    Debug.MemoryInfo.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            HookLogger.i("blocked Debug#getMemoryInfo in " + processName);
                            param.setResult(null);
                        }
                    }
            );
            HookLogger.i("installed Debug#getMemoryInfo hook in " + processName);
        } catch (Throwable t) {
            HookLogger.e("failed to hook Debug#getMemoryInfo in " + processName, t);
        }
    }

    private static void installCpuAndMemorySampleJobHook(ClassLoader classLoader, final String processName) {
        if (classLoader == null) {
            return;
        }
        try {
            Class<?> sampleJobClass = XposedHelpers.findClassIfExists(SAMPLE_JOB_CLASS, classLoader);
            if (sampleJobClass == null) {
                HookLogger.i("CpuAndMemoryMonitor sampleJob not found in " + processName + " (relying on Debug#getMemoryInfo hook)");
                return;
            }
            Class<?> unitClass = XposedHelpers.findClassIfExists(KOTLIN_UNIT_CLASS, classLoader);
            if (unitClass == null) {
                HookLogger.i("kotlin.Unit not found in " + processName + " (relying on Debug#getMemoryInfo hook)");
                return;
            }
            final Object unitInstance = XposedHelpers.getStaticObjectField(unitClass, "INSTANCE");
            if (unitInstance == null) {
                return;
            }

            XposedHelpers.findAndHookMethod(
                    sampleJobClass,
                    "invokeSuspend",
                    Object.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            HookLogger.i("short-circuited CpuAndMemoryMonitor sampleJob in " + processName);
                            param.setResult(unitInstance);
                        }
                    }
            );
            HookLogger.i("installed CpuAndMemoryMonitor sampleJob hook in " + processName);
        } catch (Throwable t) {
            HookLogger.e("failed to hook CpuAndMemoryMonitor sampleJob in " + processName, t);
        }
    }
}
