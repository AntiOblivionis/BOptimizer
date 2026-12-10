package ltd.tgwgroup.boptimizer.hook;

import android.os.Debug;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.concurrent.atomic.AtomicBoolean;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public final class BiliBasicStateBlocker {
    private static final String LAUNCHER_CLASS = "kntr.base.basicstate.BasicStateManager_androidKt";
    private static final String LAUNCHER_METHOD = "launchBasicStateCollector";
    private static final String PLATFORM_NEURON_CLASS = "kntr.base.neuron.IPlatformNeuron";
    private static final String LAUNCHER_JOB_CLASS = LAUNCHER_CLASS + "$launchBasicStateCollector$1";
    private static final String TRIM_REPORT_JOB_CLASS =
            "kntr.base.basicstate.fairmemory.FairMemoryMonitor$reportSystemTrimMemory$1";
    private static final String SAMPLE_JOB_CLASS =
            "kntr.base.basicstate.monitors.CpuAndMemoryMonitor$start$1$sampleJob$1";
    private static final String KOTLIN_UNIT_CLASS = "kotlin.Unit";

    private static final AtomicBoolean DEBUG_HOOK_INSTALLED = new AtomicBoolean(false);

    private BiliBasicStateBlocker() {}

    public static void install(XC_LoadPackage.LoadPackageParam lpparam) {
        ClassLoader loader = lpparam.classLoader;
        String processName = lpparam.processName;
        if (loader != null) {
            boolean launcherHooked = hookLauncher(loader, processName);
            // Also stop the startup coroutine if ART inlines the launcher at its call site.
            boolean launcherJobHooked = hookCoroutine(loader, LAUNCHER_JOB_CLASS, processName);
            // Some versions schedule a trim-memory report independently of the launcher.
            hookCoroutine(loader, TRIM_REPORT_JOB_CLASS, processName);
            if (!launcherHooked && !launcherJobHooked) {
                HookLogger.i("BasicState startup hook unavailable in " + processName
                        + "; falling back to smaps blocking");
                hookCoroutine(loader, SAMPLE_JOB_CLASS, processName);
            }
        }
        // Preserve the smaps backstop for the separate, dynamically loaded APM bundle.
        installDebugMemoryInfoHook(lpparam.processName);
    }

    private static boolean hookLauncher(ClassLoader loader, String processName) {
        try {
            Class<?> facade = XposedHelpers.findClassIfExists(LAUNCHER_CLASS, loader);
            if (facade == null) {
                return false;
            }
            for (Method method : facade.getDeclaredMethods()) {
                if (!LAUNCHER_METHOD.equals(method.getName())
                        || !Modifier.isStatic(method.getModifiers())
                        || method.getReturnType() != void.class) {
                    continue;
                }
                Class<?>[] parameters = method.getParameterTypes();
                // The PV tracker type is obfuscated and can change across Bilibili releases.
                if (parameters.length != 2 || !PLATFORM_NEURON_CLASS.equals(parameters[0].getName())
                        || parameters[1].isPrimitive()) {
                    continue;
                }
                XposedBridge.hookMethod(method, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        param.setResult(null);
                        HookLogger.i("blocked BasicState launcher in " + processName);
                    }
                });
                HookLogger.i("installed BasicState launcher hook in " + processName);
                return true;
            }
        } catch (Throwable t) {
            HookLogger.e("failed to hook BasicState launcher in " + processName, t);
        }
        return false;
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
            DEBUG_HOOK_INSTALLED.set(false);
            HookLogger.e("failed to hook Debug#getMemoryInfo in " + processName, t);
        }
    }

    private static boolean hookCoroutine(ClassLoader loader, String className, String processName) {
        try {
            Class<?> jobClass = XposedHelpers.findClassIfExists(className, loader);
            if (jobClass == null) {
                return false;
            }
            Method method = jobClass.getDeclaredMethod("invokeSuspend", Object.class);
            if (method.getReturnType() != Object.class || Modifier.isStatic(method.getModifiers())) {
                return false;
            }
            Class<?> unitClass = XposedHelpers.findClass(KOTLIN_UNIT_CLASS, jobClass.getClassLoader());
            Object unitInstance = XposedHelpers.getStaticObjectField(unitClass, "INSTANCE");
            if (unitInstance == null) {
                return false;
            }

            XposedBridge.hookMethod(method, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    param.setResult(unitInstance);
                    HookLogger.i("blocked " + className + " in " + processName);
                }
            });
            HookLogger.i("installed " + className + " hook in " + processName);
            return true;
        } catch (Throwable t) {
            HookLogger.e("failed to hook " + className + " in " + processName, t);
            return false;
        }
    }
}
