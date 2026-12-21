# Location links (#30): messages-minus-debug-5ca4f66.apk

Installs as "Messages⁻ Debug" next to the real app, over the last debug build, and keeps its data. Messages⁻ Debug must be the default SMS app to send.

1. **Settings › Chats › Sending › Location links**: the row says *OpenStreetMap*. Tap it: OpenStreetMap, Google Maps, Apple Maps, Bing Maps and *Your own link* are listed, with OpenStreetMap selected.
2. Open a chat with a second phone, tap **+ › Location**, wait for a fix, tap **Send**. The text is an `https://www.openstreetmap.org/?mlat=…` link. On the other phone it is tappable and opens the map at your position.
3. Pick **Google Maps**, then **Apple Maps**, then **Bing Maps** in Location links, and send a location after each. Each sends that provider's https link, and each opens on the other phone. The row's subtitle follows your choice.
4. Pick **Your own link**: a field appears, and **OK** stays off until the link has both `{lat}` and `{lon}` and no spaces. Enter `https://www.openstreetmap.org/?mlat={lat}&mlon={lon}` and tap OK. The row shows your link.
5. Send a location again: `{lat}` and `{lon}` are replaced by your coordinates, with 5 decimals.
6. Settings search: type "Location links" and it finds the row.
