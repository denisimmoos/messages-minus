<!--suppress CheckImageSize -->
<p align="center"><img src="docs/icon.png" width="128" alt="M⁻ app icon" /></p>
<p align="center"><em>"SMS, MMS, and it cleans up after itself."</em></p>

# M⁻

[![Latest release](https://img.shields.io/github/v/release/denisimmoos/messages-minus?sort=semver&label=release)](https://github.com/denisimmoos/messages-minus/releases/latest) [![Latest beta](https://img.shields.io/github/v/tag/denisimmoos/messages-minus?include_prereleases&sort=semver&label=beta)](https://github.com/denisimmoos/messages-minus/tags)

M⁻ is an SMS app that does the bare minimum, and does it well. The app has no internet permission.

It is a fork of [Messages](https://github.com/an1ndra/Messages) by [an1ndra](https://github.com/an1ndra).

> [!NOTE]
> **Why this fork:** I wanted an SMS app that does only what I need. I loved the original Messages app: an1ndra built a beautiful, private and careful app, and this fork stands entirely on that work. For me it had grown too big, and it was missing the cleanup features I wanted. So M⁻ takes things away and adds cleanup: per-sender auto-cleanup, Mark as spam and an Archive for cleaned-up messages.
>
> **About this project:** this fork is vibe coded: the changes were written with AI. I made it mainly for my own use and have little time for new features or bug fixes. New versions come at my own pace. For a complete messaging app, use the [original](https://github.com/an1ndra/Messages).

## 🚀 Quick start

1. Install the APK. Open M⁻.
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
| [Chats](#chats) | Pin, swipe, select, mute, share, schedule. |
| [Tap to copy](#tap-to-copy) | Copy codes, numbers and IBANs with one tap, or open your own links. |
| [Notifications](#notifications) | Copy a code, reply or mark read from the notification. |
| [Privacy](#privacy) | App lock, locked messages, no screenshots. |
| [Backup and import](#backup-and-import) | Keep your messages safe. Bring them from another app. |

### Auto-cleanup
A sender's old messages go away by themselves. Good for codes, bank alerts and delivery notices.

<img src="docs/screenshots/chat-actions.jpg" width="240" alt="Long-press sheet with Pin, Archive, Auto-cleanup, Delete and Mark as spam" /> <img src="docs/screenshots/auto-cleanup.jpg" width="240" alt="Auto-cleanup for one sender" />

<details>
<summary><code>Modes, destination and limits</code></summary>

**Long press a chat > Auto-cleanup**\
Opens the cleanup of that sender. It is off by default.

**Delete after**\
Cleans up each message once it is older than the days and minutes you set. At most 365 days.

**Keep last**\
Keeps only the newest messages, for example the last 15.

**Destination**\
**Archive** (default) keeps cleaned-up messages under **Archive > Messages**. **Trash** moves them to Trash. **Delete** removes them at once, with no way back.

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

**Settings > Chats > Spammers**\
Lists everyone you marked as spam. **Not spam** lets a sender through again.
</details>

### Archive and Trash
Nothing you put away is gone at once.

<details>
<summary><code>Archive, Trash and Auto-delete</code></summary>

**Archive**\
The box icon at the top of the list. **Chats** holds the chats you archived. **Messages** holds single messages you archived and the ones Auto-cleanup archived. Archive is always there.

**Trash and Spam**\
In **Settings > Trash and spam**. Trash holds chats and messages you deleted; Spam holds what spammers sent if you chose to keep it. Tapping a chat opens it read-only, with buttons to restore it or delete it for good.

**Settings > Advanced settings > Auto-delete**\
Empties Trash and Spam after a time you choose: 7, 30 (default), 90 or 365 days, set for each folder. It never touches the Archive.
</details>

### Chats
The things you do every day.

<img src="docs/screenshots/mute.jpg" width="240" alt="Mute a chat for 1 hour, 8 hours, 1 week or always" /> <img src="docs/screenshots/settings.jpg" width="240" alt="Settings › Chats" />

<details>
<summary><code>List, swipe, share and schedule</code></summary>

**Pin**\
Long press a chat, then **Pin**. Pinned chats stay at the top. The rest are newest first.

**Links**\
Links in a message are underlined. Tapping one asks before it opens.

**Two SIMs**\
With two SIMs in the phone, each message shows which SIM it went through. With one SIM it shows nothing.

**Swipe a chat**\
Swipe a chat left or right to archive, delete, pin, mark read or mark as spam. A group cannot be marked as spam. Choose the actions in **Settings > Chats > Swipe a chat**.

**Message gestures**\
Inside a chat, swipe a message left to archive it, right to move it to Trash, or double-tap it to share it. Pick other actions in **Settings > Chats > Message gestures**: Copy, Forward, Share, Archive, Trash, Lock / unlock, Details or nothing, for each gesture. Locked messages are never archived or trashed by a gesture.

**Share**\
Select messages and tap **Share** to send several at once. **Share chat** in the chat menu, or a double-tap on a chat in the list, shares the whole chat. Each message is headed by its sender and time, like "Anna (+15550101) · 21.12.26, 14:05". A very long chat goes out as a .txt file.

**Select**\
Tap the select button at the top. Delete, archive, mute or mark as read many chats at once. **Select all** and **Mark as read** marks everything read.

**Mute**\
Open a chat's details and tap **Mute**: 1 hour, 8 hours, 1 week or always. New texts still arrive and show in the notification shade, but without sound, vibration or pop-up.

**Schedule**\
Long press the send button. Pick a date and a time. Only text can be scheduled, not pictures. Deleting a chat cancels what is scheduled in it. **Settings > Scheduled messages** lists what is waiting. If exact alarms are off, the app warns you first, because Android may then send late.

**Sending**\
In **Settings > Chats > Sending**. **Delayed sending** gives you a few seconds to take a message back. **Delivery reports** tell you when an SMS arrived. **Location links** chooses the map a shared location opens in: OpenStreetMap (default), Google, Apple, Bing or your own link.
</details>

### Tap to copy
Codes, numbers and IBANs are underlined. One tap copies them. Your own patterns can open a link instead, like a ticket number in your ticket system.

<img src="docs/screenshots/tap-to-copy.jpg" width="240" alt="A one-time code underlined in a text" />

<details>
<summary><code>What can be copied</code></summary>

**Settings > Chats > Tap to copy**\
One-time codes, phone numbers, IBANs and tracking numbers are on by default; flight numbers are off. Long press an entry to see its patterns.

**Your own patterns**\
Add a regex to copy anything else. The part in brackets is what gets copied.

**Open as link**\
Give an own pattern a web address, and a tap opens the match in your browser instead of copying it. These matches are red, so you can tell they leave the app. `{match}` is the whole match, `{1}`, `{2}`… the part in that bracket:

| Pattern | Link | "INC123456" opens |
|---|---|---|
| `INC\d+` | `https://itsm.example.com/{match}` | `https://itsm.example.com/INC123456` |
| `INC(\d+)` | `https://itsm.example.com/ticket?id={1}` | `https://itsm.example.com/ticket?id=123456` |

Only `https://` and `http://` addresses, and the website's name is always yours: `{…}` only works after the first `/`. The match is URL-encoded. Your own patterns win over the built-in ones, so "123456" inside "INC123456" is never taken for a code; when two of your patterns overlap, the longer match wins. Works in every chat, old messages included.

**Copy automatically**\
Off by default. When on, the code or number of a new text goes straight to the clipboard, marked sensitive.
</details>

### Notifications
Most messages need no app at all.

<details>
<summary><code>Actions and sounds</code></summary>

**OTP, Copy, Reply, Mark as read**\
Buttons on the notification, at most three, in that order. **OTP** copies the code. Reply and Mark as read always show when there is room.

**Sounds**\
A sent message plays a short sound. The sound of a new message, or none, is set in Android: **Settings > Notifications > Manage in system settings**.
</details>

### Privacy
Your messages stay on the phone.

<details>
<summary><code>App lock, locked messages and privacy mode</code></summary>

**App lock**\
Asks for a fingerprint or PIN to open the app.

**Locked messages**\
Long press a message, then **Lock**. It opens only with your fingerprint or the PIN of your phone.

**Privacy mode**\
Hides the app from screenshots and screen recordings, and the text of messages from notifications. Backups are off while it is on.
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
Restores a M⁻ backup. **Add to my messages** keeps your current messages; **Replace all** replaces them.
</details>

## 🔒 Privacy and permissions

The app has no internet permission. Messages, contacts and backups never leave the phone unless you share them.

<details>
<summary><code>Permissions</code></summary>

| Permission | Only for |
|---|---|
| Default SMS app (SMS and MMS) | Sending, receiving and reading messages |
| Notifications | Showing new messages (Android 13+) |
| Alarms and reminders | Sending scheduled messages on time (Android 12+) |
| Full-screen pop-ups | Waking the screen for a new message (Android 14+) |
| Contacts | Names and pictures in your chats |
| Phone | Choosing the SIM card for a text |
| Location | Sending where you are, only when you attach it |

Attachments go through Android's picker, so the app asks for no photo or file permission.

**Settings > Permissions** shows each one, needed first, with a tap to allow or remove it. The first start walks through them once.
</details>

## 🐞 Common issues

<details>
<summary><code>Play Protect, no new messages, update won't install</code></summary>

| Problem | Fix |
|---|---|
| Play Protect blocks the install | Sideloaded SMS apps get flagged. Tap **More details > Install anyway**. |
| No new messages arrive | Make M⁻ the default SMS app in Android's **Default apps**. |
| An update won't install | The APK was signed with another key. Install releases from this repo only. |
| Messages from a sender vanish | Check **Auto-cleanup** of that chat, and **Settings > Chats > Spammers**. |
</details>

## 📥 Install

Download `messages-minus-v<version>.apk` from the [latest release](https://github.com/denisimmoos/messages-minus/releases/latest). Betas come first, under [Releases](https://github.com/denisimmoos/messages-minus/releases). Updates keep your messages. M⁻ installs next to the original Messages app and does not share data with it.

Needs Android 10 or newer.

## 📜 License

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)

M⁻ is licensed under the **GNU General Public License v3.0**, like the original Messages app. Any modified version must be released under the same license with its full source code. See [LICENSE](LICENSE).

## 🏅 Credits
* [Messages](https://github.com/an1ndra/Messages) by [an1ndra](https://github.com/an1ndra) and its contributors. Nearly everything here is their work: the design, the SMS and MMS engine, backups, widgets and the translations. Thank you!
* Fork, cleanup features and trimming by [denisimmoos](https://github.com/denisimmoos)

## 🛠️ Development

Build and test steps are in [docs/Developer.md](docs/Developer.md). Rules for changes, and for AI agents, are in [AGENTS.md](AGENTS.md).

---

[![Latest release](https://img.shields.io/github/v/release/denisimmoos/messages-minus?sort=semver&label=release)](https://github.com/denisimmoos/messages-minus/releases/latest) [![Latest beta](https://img.shields.io/github/v/tag/denisimmoos/messages-minus?include_prereleases&sort=semver&label=beta)](https://github.com/denisimmoos/messages-minus/tags) [![Tests on main](https://img.shields.io/github/actions/workflow/status/denisimmoos/messages-minus/tests.yml?branch=main&label=tests%20main)](https://github.com/denisimmoos/messages-minus/actions/workflows/tests.yml?query=branch%3Amain) [![Tests on development](https://img.shields.io/github/actions/workflow/status/denisimmoos/messages-minus/tests.yml?branch=development&label=tests%20beta)](https://github.com/denisimmoos/messages-minus/actions/workflows/tests.yml?query=branch%3Adevelopment) [![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE) [![Android 10+](https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white)](#-install) [![Downloads](https://img.shields.io/github/downloads/denisimmoos/messages-minus/total?label=downloads)](https://github.com/denisimmoos/messages-minus/releases) [![No internet permission](https://img.shields.io/badge/internet%20permission-none-brightgreen)](#-privacy-and-permissions) [![Vibe coded](https://img.shields.io/badge/vibe%20coded-with%20AI-blueviolet)](#m) [![Fork of an1ndra/Messages](https://img.shields.io/badge/fork%20of-an1ndra%2FMessages-lightgrey?logo=github)](https://github.com/an1ndra/Messages) [![Features: minus](https://img.shields.io/badge/features-minus-orange)](#m) [![OTP clutter: cleaned up](https://img.shields.io/badge/OTP%20clutter-cleaned%20up-brightgreen)](#auto-cleanup) [![Security scan](https://img.shields.io/github/actions/workflow/status/denisimmoos/messages-minus/security.yml?branch=development&label=security%20scan)](https://github.com/denisimmoos/messages-minus/actions/workflows/security.yml) [![Semgrep: code scan](https://img.shields.io/badge/Semgrep-code%20scan-blue)](.github/workflows/security.yml) [![Trivy: library scan](https://img.shields.io/badge/Trivy-library%20scan-blue?logo=trivy&logoColor=white)](.github/workflows/security.yml) [![Dependabot: weekly updates](https://img.shields.io/badge/Dependabot-weekly%20updates-blue?logo=dependabot&logoColor=white)](.github/dependabot.yml) [![Secret scanning: on](https://img.shields.io/badge/secret%20scanning-on-blue?logo=github)](https://docs.github.com/en/code-security/secret-scanning/introduction/about-secret-scanning)
