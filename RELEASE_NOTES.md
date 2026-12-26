# NotifyEnhance v1.0.0

首个版本：从 HyperLight（LiquidGlass v1.2.6 API-102）抽取的通知行为三合一独立 LSPosed 模块。

## 功能
- 长文本通知自动展开（`notification_long_text_auto_expand_enabled`）
- 禁止折叠为历史通知（`notification_disable_fold_history_enabled`）
- 禁止将通知收纳为通知组（`notification_group_disable_enabled`）
- miuix 设置页：三个功能开关、隐藏桌面图标、重启系统界面
- 作用域仅 `com.android.systemui`，开关实时生效

## 实现
- 长文本自动展开：`ExpandableNotificationRow.isExpanded$1` 返回值改为 `true`
- 禁止折叠为历史通知：`MiuiBaseNotifUtil.shouldSuppressFold` 返回 `true`；`FoldCoordinator.attach(int)` 返回 `null` 跳过
- 禁止收纳为通知组：`GroupMemberManagerLegacy.isGroupSummary` → `false`、`getGroupSummary`/`getChildren` → `null`、
  `NotificationEntryAdapter.isGroupRoot` → `false`（旧版走 `GroupMembershipManagerImpl`）

## 说明
- 需要 HyperOS 4 + LSPosed (API 102)
- 尚未真机实测；如日志出现 `class not found` / `not found` / `no matching method`，请把 SystemUI 版本告知以适配
