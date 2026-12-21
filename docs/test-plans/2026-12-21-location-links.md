# Location links and precise location (#30): messages-minus-debug-APK.apk

Installs as "Messages⁻ Debug" next to the real app, over the last debug build, and keeps its data. Messages⁻ Debug must be the default SMS app to send.

1. **Settings › Chats › Sending › Location links**: the row says *OpenStreetMap*. Tap it: OpenStreetMap, Google Maps, Apple Maps, Bing Maps and *Your own link* are listed, with OpenStreetMap selected.
2. Open a chat with a second phone and tap **+ › Location**. Android asks for location with a *Precise / Approximate* choice: pick **Approximate**. The dialog says "A map link (OpenStreetMap)…" and shows a red note that Precise is off, with **Turn on**.
3. Tap **Turn on**, switch on **Use precise location** for Messages⁻ Debug, and go back. The note is gone and a fresh fix arrives. **Settings › Permissions › Location** says *Allowed* (while only approximate, it says *Approximate*).
4. Tap **Send**: an `https://www.openstreetmap.org/?mlat=…` link is sent, and on the other phone it is tappable and opens the map at your position.
5. Pick **Google Maps**, **Apple Maps** and **Bing Maps** in turn and send a location after each. Each sends that provider's link, and the dialog names it.
6. Pick **Your own link**: **OK** stays off until the link has both `{lat}` and `{lon}` and no spaces. Enter `https://www.openstreetmap.org/?mlat={lat}&mlon={lon}`, tap OK, then send a location: both values are filled in with 5 decimals.
