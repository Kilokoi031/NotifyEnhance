// SPDX-License-Identifier: AGPL-3.0-only
// Reflection helpers adapted from FodAfterFace's Xp.java (AGPL-3.0-only).
package com.kilokoi.notifyenhance;

import android.util.Log;

import java.lang.reflect.Executable;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import io.github.libxposed.api.XposedInterface;

/**
 * A small subset of the classic XposedHelpers, implemented on plain reflection for the
 * modern Xposed API (io.github.libxposed, API 102).
 */
final class Xp {

    private Xp() {
    }

    private static volatile XposedInterface sApi;

    static void attach(XposedInterface api) {
        sApi = api;
    }

    static XposedInterface api() {
        XposedInterface api = sApi;
        if (api == null) throw new IllegalStateException("Xposed framework not attached yet");
        return api;
    }

    // ---------------------------------------------------------------- logging

    static void log(String msg) {
        write(Log.INFO, msg);
    }

    static void w(String msg) {
        write(Log.WARN, msg);
    }

    private static void write(int priority, String msg) {
        XposedInterface api = sApi;
        if (api != null) api.log(priority, "NotifyEnhance", msg);
        else Log.println(priority, "NotifyEnhance", msg);
    }

    // ---------------------------------------------------------------- lookup

    static Class<?> findClassOrNull(String name, ClassLoader loader) {
        try {
            return Class.forName(name, false, loader);
        } catch (Throwable t) {
            return null;
        }
    }

    // ---------------------------------------------------------------- hooking

    /** Make sure an already AOT-compiled method goes through the interpreter so hooks apply. */
    static void deoptimize(Method m) {
        try {
            api().deoptimize(m);
        } catch (Throwable ignored) {
            // deoptimize is best-effort; hooking still works for non-AOT methods.
        }
    }

    /**
     * Hook one method in protective mode: if the hooker throws, the framework falls back to the
     * original method instead of crashing the target process.
     */
    static XposedInterface.HookHandle hook(Method m, XposedInterface.Hooker hooker) {
        deoptimize(m);
        return api().hook(m)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept(hooker);
    }

    /** Every overload of a name, the way XposedBridge.hookAllMethods worked. */
    static List<XposedInterface.HookHandle> hookAll(Class<?> cls, String name,
                                                    XposedInterface.Hooker hooker) {
        List<XposedInterface.HookHandle> handles = new ArrayList<>();
        for (Method m : cls.getDeclaredMethods()) {
            if (m.getName().equals(name)) handles.add(hook(m, hooker));
        }
        return handles;
    }

    // ---------------------------------------------------------------- fields

    private static final ClassValue<java.util.concurrent.ConcurrentHashMap<String, Field>>
            DECLARED_FIELDS =
            new ClassValue<java.util.concurrent.ConcurrentHashMap<String, Field>>() {
                @Override
                protected java.util.concurrent.ConcurrentHashMap<String, Field> computeValue(
                        Class<?> type) {
                    java.util.concurrent.ConcurrentHashMap<String, Field> byName =
                            new java.util.concurrent.ConcurrentHashMap<>();
                    for (Field f : type.getDeclaredFields()) {
                        try {
                            f.setAccessible(true);
                        } catch (Throwable ignored) {
                        }
                        byName.put(f.getName(), f);
                    }
                    return byName;
                }
            };

    private static Field field(Object obj, String name) {
        for (Class<?> c = obj.getClass(); c != null; c = c.getSuperclass()) {
            Field f = DECLARED_FIELDS.get(c).get(name);
            if (f != null) return f;
        }
        throw new IllegalArgumentException("no field " + obj.getClass().getName() + "." + name);
    }

    static Object getObjectField(Object obj, String name) {
        try {
            return field(obj, name).get(obj);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    static void setBooleanField(Object obj, String name, boolean value) {
        try {
            field(obj, name).setBoolean(obj, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }
}
