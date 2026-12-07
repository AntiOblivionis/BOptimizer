package io.github.fxxk_bilibili.nomediasession.hook;

import android.app.Notification;
import android.media.session.MediaSession;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import io.github.fxxk_bilibili.nomediasession.HookPrefs;

public class BiliMediaSessionBlocker implements IXposedHookLoadPackage {
    private static final Set<String> TARGET_PACKAGES = new HashSet<>(Arrays.asList(
            "tv.danmaku.bili",
            "tv.danmaku.bilibilihd",
            "com.bilibili.app.in"
    ));

    private static final String[] COMPAT_SESSION_CLASSES = {
            "androidx.media.session.MediaSessionCompat",
            "android.support.v4.media.session.MediaSessionCompat"
    };

    private static final String[] COMPAT_TOKEN_CLASSES = {
            "androidx.media.session.MediaSessionCompat$Token",
            "android.support.v4.media.session.MediaSessionCompat$Token"
    };

    private static final String[] COMPAT_MEDIA_STYLE_CLASSES = {
            "androidx.media.app.NotificationCompat$MediaStyle",
            "android.support.v4.media.app.NotificationCompat$MediaStyle"
    };

    private static final AtomicBoolean FRAMEWORK_HOOKS_INSTALLED = new AtomicBoolean(false);
    private static final Map<Object, Boolean> FRAMEWORK_ACTIVE_SHADOW =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Object, Boolean> COMPAT_ACTIVE_SHADOW =
            Collections.synchronizedMap(new WeakHashMap<>());

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (lpparam == null || !isTargetPackage(lpparam.packageName)) {
            return;
        }

        boolean blockMediaSession = true;
        boolean blockSmapsMonitor = true;
        try {
            XSharedPreferences prefs = new XSharedPreferences(HookPrefs.MODULE_PACKAGE, HookPrefs.PREFS_NAME);
            prefs.reload();
            blockMediaSession = prefs.getBoolean(HookPrefs.KEY_BLOCK_MEDIA_SESSION, true);
            blockSmapsMonitor = prefs.getBoolean(HookPrefs.KEY_BLOCK_SMAPS_MONITOR, true);
        } catch (Throwable t) {
            HookLogger.e("failed to load XSharedPreferences, using defaults (true/true)", t);
        }

        HookLogger.i("loaded in package=" + lpparam.packageName
                + ", process=" + lpparam.processName
                + ", blockMediaSession=" + blockMediaSession
                + ", blockSmapsMonitor=" + blockSmapsMonitor);

        if (blockMediaSession) {
            installFrameworkHooks();
            installCompatHooks(lpparam.classLoader, lpparam.packageName, lpparam.processName);
            installCompatMediaStyleHooks(lpparam.classLoader, lpparam.packageName, lpparam.processName);
        }

        if (blockSmapsMonitor) {
            BiliSmapsMonitorBlocker.install(lpparam);
        }
    }

    private static boolean isTargetPackage(String packageName) {
        if (packageName == null) {
            return false;
        }
        return TARGET_PACKAGES.contains(packageName) || packageName.startsWith("com.bilibili.");
    }

    private static void installFrameworkHooks() {
        if (!FRAMEWORK_HOOKS_INSTALLED.compareAndSet(false, true)) {
            return;
        }

        try {
            XposedBridge.hookAllConstructors(MediaSession.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    HookLogger.i("created framework MediaSession tag=" + extractTag(param.args));
                }
            });

            XposedHelpers.findAndHookMethod(
                    MediaSession.class,
                    "setActive",
                    boolean.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            boolean requested = Boolean.TRUE.equals(param.args[0]);
                            if (param.thisObject != null) {
                                FRAMEWORK_ACTIVE_SHADOW.put(param.thisObject, requested);
                            }
                            if (requested) {
                                param.args[0] = Boolean.FALSE;
                                HookLogger.i("blocked framework MediaSession#setActive(true)");
                            }
                        }
                    }
            );

            XposedHelpers.findAndHookMethod(
                    MediaSession.class,
                    "isActive",
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            Boolean shadow = param.thisObject != null
                                    ? FRAMEWORK_ACTIVE_SHADOW.get(param.thisObject)
                                    : null;
                            if (shadow != null) {
                                param.setResult(shadow);
                            }
                        }
                    }
            );

            tryHookReleaseLikeMethod(MediaSession.class, "release", FRAMEWORK_ACTIVE_SHADOW);

            XposedHelpers.findAndHookMethod(
                    Notification.MediaStyle.class,
                    "setMediaSession",
                    MediaSession.Token.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (param.args[0] != null) {
                                param.args[0] = null;
                                HookLogger.i("blocked Notification.MediaStyle#setMediaSession(...)");
                            }
                        }
                    }
            );
        } catch (Throwable t) {
            HookLogger.e("failed to install framework MediaSession hooks", t);
        }
    }

    private static void installCompatHooks(ClassLoader classLoader, String pkg, String proc) {
        if (classLoader == null) {
            return;
        }
        for (String name : COMPAT_SESSION_CLASSES) {
            Class<?> clazz = XposedHelpers.findClassIfExists(name, classLoader);
            if (clazz != null) {
                HookLogger.i("found compat MediaSession class=" + name + " in " + proc);
                hookCompatMediaSessionClass(clazz, pkg, proc);
            }
        }
    }

    private static void hookCompatMediaSessionClass(final Class<?> clazz, String pkg, String proc) {
        try {
            XposedBridge.hookAllConstructors(clazz, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    HookLogger.i("created compat MediaSession class=" + clazz.getName() + " tag=" + extractTag(param.args));
                }
            });

            XposedHelpers.findAndHookMethod(
                    clazz,
                    "setActive",
                    boolean.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            boolean requested = Boolean.TRUE.equals(param.args[0]);
                            if (param.thisObject != null) {
                                COMPAT_ACTIVE_SHADOW.put(param.thisObject, requested);
                            }
                            if (requested) {
                                param.args[0] = Boolean.FALSE;
                                HookLogger.i("blocked compat MediaSession#setActive(true), class=" + clazz.getName());
                            }
                        }
                    }
            );

            tryHookCompatIsActive(clazz);
            tryHookReleaseLikeMethod(clazz, "release", COMPAT_ACTIVE_SHADOW);
        } catch (Throwable t) {
            HookLogger.e("failed to hook compat MediaSession " + clazz.getName() + " in " + pkg + "/" + proc, t);
        }
    }

    private static void tryHookCompatIsActive(Class<?> clazz) {
        try {
            XposedHelpers.findAndHookMethod(clazz, "isActive", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    Boolean shadow = param.thisObject != null
                            ? COMPAT_ACTIVE_SHADOW.get(param.thisObject)
                            : null;
                    if (shadow != null) {
                        param.setResult(shadow);
                    }
                }
            });
        } catch (Throwable ignored) {
        }
    }

    private static void installCompatMediaStyleHooks(ClassLoader classLoader, String pkg, String proc) {
        if (classLoader == null) {
            return;
        }
        Class<?> tokenClass = resolveCompatTokenClass(classLoader);
        for (String name : COMPAT_MEDIA_STYLE_CLASSES) {
            Class<?> clazz = XposedHelpers.findClassIfExists(name, classLoader);
            if (clazz != null) {
                if (tokenClass == null) {
                    HookLogger.i("skip MediaStyle hook because compat token class was not found for " + name);
                    continue;
                }
                HookLogger.i("found compat MediaStyle class=" + name + " in " + proc);
                hookCompatMediaStyleClass(clazz, tokenClass, pkg, proc);
            }
        }
    }

    private static Class<?> resolveCompatTokenClass(ClassLoader classLoader) {
        for (String name : COMPAT_TOKEN_CLASSES) {
            Class<?> clazz = XposedHelpers.findClassIfExists(name, classLoader);
            if (clazz != null) {
                return clazz;
            }
        }
        return null;
    }

    private static void hookCompatMediaStyleClass(final Class<?> styleClass, Class<?> tokenClass, String pkg, String proc) {
        try {
            XposedHelpers.findAndHookMethod(
                    styleClass,
                    "setMediaSession",
                    tokenClass,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (param.args[0] != null) {
                                param.args[0] = null;
                                HookLogger.i("blocked compat MediaStyle#setMediaSession(...), class=" + styleClass.getName());
                            }
                        }
                    }
            );
        } catch (Throwable t) {
            HookLogger.e("failed to hook compat MediaStyle " + styleClass.getName() + " in " + pkg + "/" + proc, t);
        }
    }

    private static void tryHookReleaseLikeMethod(Class<?> clazz, String methodName, final Map<Object, Boolean> shadowMap) {
        try {
            XposedHelpers.findAndHookMethod(clazz, methodName, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (param.thisObject != null) {
                        shadowMap.remove(param.thisObject);
                    }
                }
            });
        } catch (Throwable ignored) {
        }
    }

    private static String extractTag(Object[] args) {
        if (args == null) {
            return "<none>";
        }
        for (Object arg : args) {
            if (arg instanceof String) {
                return (String) arg;
            }
        }
        return "<none>";
    }
}
