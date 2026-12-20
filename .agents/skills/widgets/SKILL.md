---
name: widgets
description: >
  Home-screen widgets of Messages Minus (unread count, messages list): Glance,
  refresh paths, taps and testing. Read it before changing a widget.
---

# Widgets

Code: `app/src/main/java/com/redpantyhose/messages_minus/widget/` (Jetpack Glance: `UnreadWidget`, `MessagesListWidget`, shared `WidgetUi`, `WidgetContent`, `WidgetData`); provider info `res/xml/widget_*_info.xml`.

## Refresh

- A widget only changes when `WidgetRefresh.request(context)` runs. The repository calls it through `onChanged` after every `notifyChanged()`, so new data paths refresh by themselves as long as they call `notifyChanged()`.
- `WidgetRefresh` updates only the kinds that are placed (`installedKinds`): keep it that way, a refresh for a widget nobody placed is wasted work.
- Check the new state shows after: a new message, mark as read, delete, block or mark as spam (blocked senders never count as unread), a settings change, app update.

## Taps

- Taps go through `WidgetIntents` and `WidgetRoute` into `MainActivity`; a route whose conversation is gone falls back to the list.
- Tap targets at least 48 dp; every tappable image has a content description.

## Data

- `WidgetData` reads off the main thread. Blocked conversations and Trash never appear.
- Texts follow the 14-locale rule (`.agents/skills/translations`).

## Testing

- Pure parts (`installedKinds`, routes, data shaping) get JUnit tests in `app/src/test/.../widget/`.
- `WidgetPreviews.kt` keeps the layouts covered by `PreviewCoverageTest`.
