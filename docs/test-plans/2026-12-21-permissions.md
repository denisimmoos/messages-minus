# Permissions page, first-start setup and scheduling warning (#28): messages-minus-debug-d0ecb15.apk

Install the APK. It is the debug app ("Messages⁻ Debug", orange icon) with its own data, next to the real app; it installs over the last debug build and keeps its data. Play Protect may block it: **More details > Install anyway**.

1. **First start:** open the app. The "Set up Messages⁻" page shows once, with Needed (Default SMS app, Notifications, Alarms & reminders, Full-screen pop-ups) and Optional (Contacts, Phone, Location). Each off needed row has an Allow button. Tap **Later**: the chat list opens. Close and reopen the app: the page does not come back.
2. **Settings > Permissions:** it is the first row under Privacy, and its subtitle says "All needed are allowed" or how many are off. Search for "Permissions" in Settings: it is found.
3. **Allow and remove:** on the Permissions page, tap a row (for example Alarms & reminders). The matching Android page opens. Change it there and go back: the row shows Allowed or the Allow button straight away, and the red banner appears whenever a needed one is off.
4. **Scheduling warning:** turn Alarms & reminders off. In a chat, long-press Send. A dialog says the message may go out late. **Allow** opens the Android page; **Schedule anyway** opens the date picker as before. With alarms allowed, long-press Send goes straight to the picker.
5. **Diagnostics:** About > Diagnostics shows "Exact alarms: allowed" or "not allowed", and "Full-screen intent: granted/denied" matches the Full-screen pop-ups row.
6. **Languages:** switch the phone to German (or another language) and open Settings > Permissions: every text is translated.
