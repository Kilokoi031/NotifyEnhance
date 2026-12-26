# NotifyEnhance · 通知增强

HyperOS 4 的 LSPosed 模块：**长文本通知自动展开、禁止折叠为历史通知、禁止将通知收纳为通知组**。

从 [HyperLight](https://github.com/)（LiquidGlass，v1.2.6 API-102）中把三个通知行为功能单独抽取出来做成的独立模块，只保留这三个开关，不含其他任何功能。

## 功能

| 开关 | HyperLight 原键名 | 行为 |
|---|---|---|
| 长文本通知自动展开 | `notification_long_text_auto_expand_enabled` | 长文本通知自动以展开状态显示 |
| 禁止折叠为历史通知 | `notification_disable_fold_history_enabled` | 通知不再折叠进历史通知 |
| 禁止将通知收纳为通知组 | `notification_group_disable_enabled` | 将通知组内的通知作为独立通知显示 |

- 设置页另有「隐藏桌面图标」「重启系统界面」两个通用项。

## 原理

- **长文本通知自动展开**：hook `ExpandableNotificationRow.isExpanded$1`，把返回值改为 `true`。
- **禁止折叠为历史通知**：hook `MiuiBaseNotifUtil.shouldSuppressFold` 返回 `true`；另外跳过 `FoldCoordinator.attach(int)`，让折叠协调器不接入。
- **禁止将通知收纳为通知组**（HyperOS 4 / SDK 37+）：让
  `GroupMemberManagerLegacy` 的 `isGroupSummary` 返回 `false`、`getGroupSummary` / `getChildren` 返回 `null`，
  `NotificationEntryAdapter.isGroupRoot` 返回 `false`；
  旧版 SystemUI 则走 `GroupMembershipManagerImpl` 的同名方法。

- 作用域只有 `com.android.systemui`。
- 每个开关实时生效，不需要重启。
- 类或方法对不上时只写 WARN 日志、不改原行为，不会导致 SystemUI 崩溃。

## 安装

1. 安装 APK，在 LSPosed 中启用「通知增强」模块，作用域只勾选 **系统界面** (`com.android.systemui`)。
2. 点「重启系统界面」（需要 root），或手动重启系统界面。

## 构建

```bash
# 需要 JDK 17、Android SDK platform android-37.2 / build-tools 37.0.0
./gradlew assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

## 许可

AGPL-3.0-only，见 `LICENSE` 与 `NOTICE`。
