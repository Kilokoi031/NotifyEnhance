// SPDX-License-Identifier: AGPL-3.0-only
//
// NotifyEnhance — standalone extraction of three HyperLight notification behaviour
// features:
//   1. notification_long_text_auto_expand_enabled  长文本通知自动展开
//   2. notification_disable_fold_history_enabled    禁止折叠为历史通知
//   3. notification_group_disable_enabled           禁止将通知收纳为通知组
//
// Hooks are installed once when the module loads into SystemUI; each hook reads the live
// remote preference, so flipping a switch takes effect immediately without a restart.
package com.kilokoi.notifyenhance;

import android.content.SharedPreferences;

import java.lang.reflect.Method;

import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam;

public class Main extends XposedModule {

    private static final String TAG = "[NotifyEnhance] ";
    private static final String SCOPE_PACKAGE = "com.android.systemui";
    private static final String PREFS_GROUP = "module";

    private static final String PREF_LONG_TEXT = "notification_long_text_auto_expand_enabled";
    private static final String PREF_FOLD_HISTORY = "notification_disable_fold_history_enabled";
    private static final String PREF_GROUP_DISABLE = "notification_group_disable_enabled";

    private static final String CLS_ROW =
            "com.android.systemui.statusbar.notification.row.ExpandableNotificationRow";
    private static final String CLS_NOTIF_UTIL =
            "com.miui.systemui.notification.MiuiBaseNotifUtil";
    private static final String CLS_FOLD_COORDINATOR =
            "com.android.systemui.statusbar.notification.collection.coordinator.FoldCoordinator";

    // SDK 37+ (HyperOS 4) group membership implementation.
    private static final String CLS_GROUP_MEMBER_LEGACY =
            "com.android.systemui.statusbar.notification.utils.GroupMemberManagerLegacy";
    private static final String CLS_ENTRY_ADAPTER =
            "com.android.systemui.statusbar.notification.collection.NotificationEntryAdapter";
    // Older SystemUI group membership implementation, kept as a fallback.
    private static final String CLS_GROUP_MEMBERSHIP =
            "com.android.systemui.statusbar.notification.collection.render.GroupMembershipManagerImpl";

    /** Live switches backed by the module's remote preferences. */
    private static volatile boolean sLongTextExpand = true;
    private static volatile boolean sDisableFoldHistory = true;
    private static volatile boolean sDisableGroup = true;
    /** Held so the preference listener is not collected. */
    private static SharedPreferences sPrefs;

    @Override
    public void onPackageLoaded(PackageLoadedParam param) {
        Xp.attach(this);
        if (!SCOPE_PACKAGE.equals(param.getPackageName())) return;

        readPrefs();
        ClassLoader cl = param.getDefaultClassLoader();
        installLongTextHooks(cl);
        installFoldHistoryHooks(cl);
        installGroupDisableHooks(cl);
        Xp.log(TAG + "loaded into SystemUI: longText=" + sLongTextExpand
                + " foldHistory=" + sDisableFoldHistory + " groupDisable=" + sDisableGroup);
    }

    private void readPrefs() {
        try {
            SharedPreferences prefs = getRemotePreferences(PREFS_GROUP);
            sPrefs = prefs;
            sLongTextExpand = prefs.getBoolean(PREF_LONG_TEXT, true);
            sDisableFoldHistory = prefs.getBoolean(PREF_FOLD_HISTORY, true);
            sDisableGroup = prefs.getBoolean(PREF_GROUP_DISABLE, true);
            prefs.registerOnSharedPreferenceChangeListener((shared, key) -> {
                if (key == null || PREF_LONG_TEXT.equals(key)) {
                    sLongTextExpand = shared.getBoolean(PREF_LONG_TEXT, true);
                }
                if (key == null || PREF_FOLD_HISTORY.equals(key)) {
                    sDisableFoldHistory = shared.getBoolean(PREF_FOLD_HISTORY, true);
                }
                if (key == null || PREF_GROUP_DISABLE.equals(key)) {
                    sDisableGroup = shared.getBoolean(PREF_GROUP_DISABLE, true);
                }
                Xp.log(TAG + "prefs changed: longText=" + sLongTextExpand
                        + " foldHistory=" + sDisableFoldHistory + " groupDisable=" + sDisableGroup);
            });
        } catch (Throwable t) {
            Xp.w(TAG + "preferences unavailable, defaulting to on: " + t);
        }
    }

    // ------------------------------------------------------------ 1. long text auto expand

    /**
     * HyperLight hooks ExpandableNotificationRow.isExpanded$1 (all overloads named so, via
     * getMethods) and forces its boolean result to true. The result of the original call is
     * kept for its side effects, then replaced by true while the switch is on.
     */
    private static void installLongTextHooks(ClassLoader cl) {
        Class<?> row = Xp.findClassOrNull(CLS_ROW, cl);
        if (row == null) {
            Xp.w(TAG + "class not found: " + CLS_ROW);
            return;
        }
        int hooked = 0;
        for (Method m : row.getDeclaredMethods()) {
            if (!"isExpanded$1".equals(m.getName())) continue;
            if (!isBoolean(m.getReturnType())) continue;
            try {
                Xp.hook(m, chain -> {
                    Object result = chain.proceed();
                    return sLongTextExpand ? Boolean.TRUE : result;
                });
                hooked++;
            } catch (Throwable t) {
                Xp.w(TAG + "hook failed: " + m + ": " + t);
            }
        }
        if (hooked == 0) {
            Xp.w(TAG + "ExpandableNotificationRow.isExpanded$1 not found");
        } else {
            Xp.log(TAG + "ExpandableNotificationRow.isExpanded$1 hooked (" + hooked + " overloads)");
        }
    }

    // ------------------------------------------------------------ 2. no fold into history

    /**
     * HyperLight's approach: MiuiBaseNotifUtil.shouldSuppressFold() forced to true.
     * Additionally FoldCoordinator.attach() is skipped entirely (same as HyperChanger's
     * "disable notification history folding"), so the fold coordinator is never wired up.
     */
    private static void installFoldHistoryHooks(ClassLoader cl) {
        Class<?> util = Xp.findClassOrNull(CLS_NOTIF_UTIL, cl);
        if (util == null) {
            Xp.w(TAG + "class not found: " + CLS_NOTIF_UTIL);
        } else {
            int hooked = 0;
            for (Method m : util.getDeclaredMethods()) {
                if (!"shouldSuppressFold".equals(m.getName())) continue;
                if (!isBoolean(m.getReturnType())) continue;
                try {
                    Xp.hook(m, chain -> {
                        Object result = chain.proceed();
                        return sDisableFoldHistory ? Boolean.TRUE : result;
                    });
                    hooked++;
                } catch (Throwable t) {
                    Xp.w(TAG + "hook failed: " + m + ": " + t);
                }
            }
            if (hooked == 0) {
                Xp.w(TAG + "MiuiBaseNotifUtil.shouldSuppressFold not found");
            } else {
                Xp.log(TAG + "MiuiBaseNotifUtil.shouldSuppressFold hooked (" + hooked + " overloads)");
            }
        }

        Class<?> fc = Xp.findClassOrNull(CLS_FOLD_COORDINATOR, cl);
        if (fc == null) {
            Xp.w(TAG + "class not found: " + CLS_FOLD_COORDINATOR);
            return;
        }
        int hooked = 0;
        for (Method m : fc.getDeclaredMethods()) {
            if (!"attach".equals(m.getName()) || m.getParameterCount() != 1) continue;
            if (m.getReturnType().isPrimitive() && m.getReturnType() != void.class) continue;
            try {
                Xp.hook(m, chain -> sDisableFoldHistory ? null : chain.proceed());
                hooked++;
            } catch (Throwable t) {
                Xp.w(TAG + "hook failed: " + m + ": " + t);
            }
        }
        if (hooked == 0) {
            Xp.w(TAG + "FoldCoordinator.attach(int) not found");
        } else {
            Xp.log(TAG + "FoldCoordinator.attach hooked (" + hooked + " overloads)");
        }
    }

    // ------------------------------------------------------------ 3. no notification groups

    /**
     * Mirrors HyperLight's hc1.f(): with the switch on, group-membership queries report
     * "not a group summary / no summary / no children" and isGroupRoot is false, so every
     * notification is laid out as an independent entry. The original methods are not called
     * while the replacement is active (HyperLight's return-value replacement does the same).
     */
    private static void installGroupDisableHooks(ClassLoader cl) {
        int total = 0;
        // SDK 37+ (HyperOS 4): GroupMemberManagerLegacy + NotificationEntryAdapter.
        total += hookReturnConstant(cl, CLS_GROUP_MEMBER_LEGACY,
                new String[]{"isGroupSummary"}, Boolean.FALSE);
        total += hookReturnConstant(cl, CLS_GROUP_MEMBER_LEGACY,
                new String[]{"getGroupSummary", "getChildren"}, null);
        total += hookReturnConstant(cl, CLS_ENTRY_ADAPTER,
                new String[]{"isGroupRoot"}, Boolean.FALSE);
        // Older SystemUI fallback: GroupMembershipManagerImpl.
        total += hookReturnConstant(cl, CLS_GROUP_MEMBERSHIP,
                new String[]{"isGroupSummary"}, Boolean.FALSE);
        total += hookReturnConstant(cl, CLS_GROUP_MEMBERSHIP,
                new String[]{"getGroupSummary", "getChildren"}, null);

        if (total <= 0) {
            Xp.w(TAG + "no group membership method hooked");
        } else {
            Xp.log(TAG + "group membership hooks installed (" + total + " methods)");
        }
    }

    /**
     * Replaces every method whose name is in {@code names} (and whose return type can carry
     * {@code value}) with {@code value} while sDisableGroup is on; otherwise the original runs.
     * Returns the number of methods hooked.
     */
    private static int hookReturnConstant(ClassLoader cl, String className,
                                          String[] names, Object value) {
        Class<?> cls = Xp.findClassOrNull(className, cl);
        if (cls == null) {
            Xp.log(TAG + "class not present: " + className);
            return 0;
        }
        int hooked = 0;
        for (Class<?> c = cls; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (!matches(m.getName(), names)) continue;
                if (!canCarry(m.getReturnType(), value)) continue;
                try {
                    Xp.hook(m, chain -> sDisableGroup ? value : chain.proceed());
                    hooked++;
                } catch (Throwable t) {
                    Xp.w(TAG + "hook failed: " + m + ": " + t);
                }
            }
        }
        if (hooked > 0) {
            Xp.log(TAG + className + " replaced (" + hooked + " methods)");
        } else {
            Xp.w(TAG + "no matching method in " + className);
        }
        return hooked;
    }

    private static boolean isBoolean(Class<?> type) {
        return type == boolean.class || type == Boolean.class;
    }

    private static boolean matches(String name, String[] names) {
        for (String n : names) if (n.equals(name)) return true;
        return false;
    }

    private static boolean canCarry(Class<?> returnType, Object value) {
        if (value == null) return !returnType.isPrimitive();
        if (value instanceof Boolean) return isBoolean(returnType);
        return returnType.isInstance(value);
    }
}
