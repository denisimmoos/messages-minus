<!--suppress CheckImageSize -->
# Messages⁻

[![Latest release](https://img.shields.io/github/v/release/denisimmoos/messages-minus?sort=semver&label=release)](https://github.com/denisimmoos/messages-minus/releases/latest) [![Latest beta](https://img.shields.io/github/v/tag/denisimmoos/messages-minus?include_prereleases&sort=semver&label=beta)](https://github.com/denisimmoos/messages-minus/tags)

Messages⁻ is an SMS app that does the bare minimum, and does it well. It sends and receives SMS and MMS, and it cleans up after itself. The app has no internet permission.

It is a fork of [Messages](https://github.com/an1ndra/Messages) by [an1ndra](https://github.com/an1ndra).

> [!NOTE]
> **Why this fork:** I wanted an SMS app that does only what I need. I loved the original Messages app: an1ndra built a beautiful, private and careful app, and this fork stands entirely on that work. For me it had grown too big, and it was missing the cleanup features I wanted. So Messages⁻ takes things away and adds cleanup: per-sender auto-cleanup, Mark as spam and an Archive for cleaned-up messages.
>
> **About this project:** this fork is vibe coded: the changes were written with AI. I made it mainly for my own use and have little time for new features or bug fixes. New versions come at my own pace. For a complete messaging app, use the [original](https://github.com/an1ndra/Messages).

## 🚀 Quick start

1. Install the APK. Open Messages⁻.
2. Make it the default SMS app when it asks. Only the default SMS app receives messages.
3. Long press a chat. Tap **Auto-cleanup** to keep that sender's inbox short.

<img src="docs/screenshots/chats.jpg" width="240" alt="Conversation list" /> <img src="docs/screenshots/replying.jpg" width="240" alt="A chat while typing a reply" />

## Contents

Tap a feature to open it.

| Feature | In one line |
|---|---|
| [Auto-cleanup](#auto-cleanup) | Old messages of a sender clean themselves up. |
| [Mark as spam](#mark-as-spam) | Stop a sender for good. |
| [Archive and Trash](#archive-and-trash) | Where chats and cleaned-up messages go. |
| [Chats](#chats) | Pin, swipe, select, schedule. |
| [Notifications](#notifications) | Reply, mark read or delete from the notification. |
| [Privacy](#privacy) | App lock, locked messages, no screenshots. |
| [Backup and import](#backup-and-import) | Keep your messages safe. Bring them from another app. |

### Auto-cleanup
A sender's old messages go away by themselves. Good for codes, bank alerts and delivery notices.

<details>
<summary><code>Modes, destination and limits</code></summary>

**Long press a chat > Auto-cleanup**\
Opens the cleanup of that sender. It is off by default.

**Delete after**\
Cleans up each message once it is older than the days and minutes you set. At most 365 days.

**Keep last**\
Keeps only the newest messages, for example the last 15.

**Destination**\
**Archive** (default) keeps cleaned-up messages under **Archive > Cleaned up**. **Trash** moves them to Trash. **Delete** removes them at once, with no way back.

**Which chats**\
Only chats with one sender. Groups have no Auto-cleanup. Sent, received and locked messages are cleaned up alike.
</details>

### Mark as spam
One step stops a sender and deals with what they already sent.

<details>
<summary><code>The dialog and the Spammers list</code></summary>

**Mark as spam**\
In the long press menu of a chat, in the chat menu, on the contact page and as a swipe action. All of them open the same dialog.

**Delete as they arrive** (default)\
New messages from the sender are dropped. **Keep in the Spam folder** keeps them there instead, silently. Auto-delete empties that folder.

**Move this chat to Trash**\
Also moves what the sender already sent to Trash.

**Settings > Inbox settings > Spammers**\
Lists everyone you marked as spam. **Unblock** lets a sender through again.
</details>

### Archive and Trash
Nothing you put away is gone at once.

<details>
<summary><code>Archive, Trash and Auto-delete</code></summary>

**Archive**\
The box icon at the top of the list. **Chats** holds the chats you archived. **Cleaned up** holds the messages Auto-cleanup archived. Archive is always there.

**Trash**\
In **Settings > Trash**. Holds chats and messages you deleted. Tapping one restores it.

**Settings > Advanced settings > Auto-delete**\
Empties Trash and Spam after a time you choose, 30 days by default. It never touches the Archive.
</details>

### Chats
The things you do every day.

<details>
<summary><code>List, swipe and schedule</code></summary>

**Pin**\
Long press a chat, then **Pin**. Pinned chats stay at the top.

**Swipe**\
Swipe a chat left or right to archive, delete, mark read or mark as spam. Choose the actions in **Settings > Inbox settings**.

**Select**\
Tap the select button at the top. Delete, archive or mark as read many chats at once. **Select all** and **Mark as read** marks everything read.

**Schedule**\
Long press the send button. Pick a date and a time. **Settings > Scheduled messages** lists what is waiting. If exact alarms are off, the app warns you first, because Android may then send late.

**Delayed sending**\
In **Settings > Inbox settings**. Gives you a few seconds to take a message back.

**Codes**\
One-time passwords are highlighted, so you find them at a glance.
</details>

### Notifications
Most messages need no app at all.

<details>
<summary><code>Actions and sounds</code></summary>

**Copy code, Copy, Reply, Mark as read**\
Buttons on the notification, at most three, in that order. Switch Reply and Mark as read on or off in **Settings > Advanced settings > Notifications**.

**Suggested replies**\
One-tap answers above the message box and on the notification.
</details>

### Privacy
Your messages stay on the phone.

<details>
<summary><code>App lock, locked messages and privacy mode</code></summary>

**App lock**\
Asks for a fingerprint or PIN to open the app.

**Locked messages**\
Long press a message, then **Lock**. It opens only with your fingerprint.

**Privacy mode**\
Hides the app from screenshots and screen recordings.
</details>

### Backup and import
One encrypted file holds all your messages.

<details>
<summary><code>Backup, periodic backup and import</code></summary>

**Settings > Backup messages**\
Saves everything in a file, encrypted with a PIN of 6 to 16 digits, in a folder of your choice. An SD card works too.

**Periodic backup**\
Backs up by itself, daily or weekly, encrypted with the same PIN. The newest three are kept.

**Settings > Import messages**\
Restores a Messages⁻ backup. Merge keeps your current messages; Restore replaces them.
</details>

## 🔒 Privacy and permissions

The app has no internet permission. Messages, contacts and backups never leave the phone unless you share them.

<details>
<summary><code>Permissions</code></summary>

| Permission | Only for |
|---|---|
| SMS and MMS | Sending, receiving and reading messages |
| Contacts | Names and photos |
| Notifications | New messages (Android 13+) |
| Phone state | Choosing a SIM on dual-SIM phones |
| Photos and media | Attachments |
| Location | Sharing your location in a chat |
| Alarms and reminders | Sending scheduled messages on time |
| Full-screen notifications | Showing a new message over the lock screen (Android 14+) |

**Settings > Permissions** shows each one, needed first, with a tap to allow or remove it. The first start walks through them once.
</details>

## 🐞 Common issues

<details>
<summary><code>Play Protect, no new messages, update won't install</code></summary>

| Problem | Fix |
|---|---|
| Play Protect blocks the install | Sideloaded SMS apps get flagged. Tap **More details > Install anyway**. |
| No new messages arrive | Make Messages⁻ the default SMS app in Android's **Default apps**. |
| An update won't install | The APK was signed with another key. Install releases from this repo only. |
| Messages from a sender vanish | Check **Auto-cleanup** of that chat, and **Settings > Inbox settings > Spammers**. |
</details>

## 📥 Install

Download `messages-minus-<version>.apk` from the [latest release](https://github.com/denisimmoos/messages-minus/releases/latest). Betas come first, under [Releases](https://github.com/denisimmoos/messages-minus/releases). Updates keep your messages. Messages⁻ installs next to the original Messages app and does not share data with it.

Needs Android 10 or newer.

## 📜 License

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)

Messages⁻ is licensed under the **GNU General Public License v3.0**, like the original Messages app. Any modified version must be released under the same license with its full source code. See [LICENSE](LICENSE).

## 🏅 Credits
* [Messages](https://github.com/an1ndra/Messages) by [an1ndra](https://github.com/an1ndra) and its contributors. Nearly everything here is their work: the design, the SMS and MMS engine, backups, widgets and the translations. Thank you!
* Fork, cleanup features and trimming by [denisimmoos](https://github.com/denisimmoos)

## 🛠️ Development

Build and test steps are in [docs/Developer.md](docs/Developer.md). Rules for changes, and for AI agents, are in [AGENTS.md](AGENTS.md).

---

[![Latest release](https://img.shields.io/github/v/release/denisimmoos/messages-minus?sort=semver&label=release)](https://github.com/denisimmoos/messages-minus/releases/latest) [![Latest beta](https://img.shields.io/github/v/tag/denisimmoos/messages-minus?include_prereleases&sort=semver&label=beta)](https://github.com/denisimmoos/messages-minus/tags) [![Tests](https://img.shields.io/github/actions/workflow/status/denisimmoos/messages-minus/tests.yml?branch=development&label=tests)](https://github.com/denisimmoos/messages-minus/actions/workflows/tests.yml) [![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE) [![Android 10+](https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white)](#-install) [![Downloads](https://img.shields.io/github/downloads/denisimmoos/messages-minus/total?label=downloads)](https://github.com/denisimmoos/messages-minus/releases) [![No internet permission](https://img.shields.io/badge/internet%20permission-none-brightgreen)](#-privacy-and-permissions) [![Vibe coded](https://img.shields.io/badge/vibe%20coded-with%20AI-blueviolet)](#messages) [![Fork of an1ndra/Messages](https://img.shields.io/badge/fork%20of-an1ndra%2FMessages-lightgrey?logo=github)](https://github.com/an1ndra/Messages) [![Features: minus](https://img.shields.io/badge/features-minus-orange)](#messages) [![OTP clutter: cleaned up](https://img.shields.io/badge/OTP%20clutter-cleaned%20up-brightgreen)](#auto-cleanup)
