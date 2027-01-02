# Privacy policy (Kairos Music)

> This is the policy for **Kairos Music** (`com.skarif.kairos.online`, formerly Kairos Online). The offline Kairos app has its own policy in [Arif1221/kairos](https://github.com/Arif1221/kairos/blob/main/PRIVACY.md).

_Last updated: 2 January 2027_

Kairos Music is a music player made by SK Arif Hossain that plays music on your phone and streams from YouTube. This policy explains what the app does with your information.

## What Kairos collects

Nothing about you or your music. Kairos Music does not sell or share any personal data, and it contains no advertising or crash-reporting services. There is no account.

One thing is counted: how many people use Kairos on a day. Once a day, while the app is open, it opens one tiny page on Kairos's own website (kairos-music.vercel.app). The website is hosted by Vercel, whose Web Analytics counts that the page was opened. The app adds nothing to it: no name, no ID, no song. As with any web page, Vercel sees your IP address and the kind of device; it says it uses them to tell visits apart for a day and to name the country, sets no cookies, and does not keep the address in its statistics. The app tells you before the first time, and you can turn it off there or in Settings > Online. It never happens in Offline mode.

## Services the app talks to

To stream, the app connects directly from your phone to:

- **YouTube** (youtube.com, googlevideo.com, ytimg.com, googleusercontent.com): search, stream addresses, audio and cover images. YouTube receives your IP address and what you search for and play, as with any YouTube client. Google's privacy policy applies to that traffic.
- **Lyrics services**, when you fetch lyrics online (on by default; turn it off in Settings > Lyrics). You choose which ones are asked and in what order. All are on by default, word-by-word sources first; they are asked one after another only until one has word-timed lyrics, and a service you turn off is never contacted. Each one you turn on receives the title, artist, album and length of the song being looked up (lyrics.ovh gets just artist and title; NetEase and Kugou are searched with title and artist), plus your IP address, as with any web request:
  - **LRCLIB** (lrclib.net)
  - **NetEase Cloud Music** (music.163.com), which can have lyrics timed word by word
  - **Kugou** (lyrics.kugou.com), which can have lyrics timed word by word
  - **lyrics.ovh** (api.lyrics.ovh), plain text only
  - **lrc.red** (lrc.red), timed lyrics as TTML
  - **YouTube Music** (music.youtube.com), plain text: the song's YouTube id (or, for a song on your phone, its title and artist to find it)
- **Google Translate** (translate.googleapis.com), only if you turn on Translate lyrics in Settings: the words of the song being translated, and the language you picked, so the translation can come back. Each song is translated once and kept on your phone; nothing else about you is sent.
- **ListenBrainz** (listenbrainz.org), only if you paste your token and turn on Scrobbling in Settings: the artist, title, album, start time and length of each song you listen to, plus your token to say whose history it is. Songs you left out of your taste are never sent. Listens that cannot be sent wait in a small file on your phone until they can. The token is kept in the app's settings, is not included in backups, and Disconnect removes it. Nothing is sent in Offline mode.
- **Spotify** (open.spotify.com, spotify.link): only when you import a playlist or open a Spotify link in Kairos, its public page, to read the song names. No account, nothing about you.
- **Apple Music** (music.apple.com, itunes.apple.com): only when you import or open an Apple Music link, its public page or the song id in the link, to read the song names. No account, nothing about you.
- **Deezer** (api.deezer.com, link.deezer.com): only when you import or open a Deezer link, the id in the link, to read its song names. No account, nothing about you. Importing a YouTube Music playlist uses YouTube, listed above.
- **ntfy.sh** (ntfy.sh), only while a Listen together session is on: a free public relay that passes messages between the devices in the session. Each message (the song's YouTube id, title, artist, album, cover address, where and whether it is playing; a skip request; a guest's "I'm here" every 5 minutes; and the name, built-in picture and colour you chose in Your profile) is encrypted on the phone that sends it with a key that is only in the invite you share, so ntfy.sh cannot read it. Everyone with the invite can. ntfy.sh sees a random room name, encrypted messages, your IP address and when messages are sent. It keeps messages for up to about 12 hours.
- **Google's time server** (time.android.com, the one Android itself uses), while such a session is on: the exact time, so all devices measure "now" alike. Nothing about you or the music is sent.
- **Kairos's own website** (kairos-music.vercel.app), once a day, to count the day: see above.
- **Your own PC**, only if you pair it in My devices: while Kairos is open on both and they are on the same Wi-Fi, the phone and the PC talk straight to each other. They exchange the song and queue, where it is and the volume, and the phone's name. If you turn on "Same playlists and favourites", they also exchange your playlists and favourites (never files), and a playlist you send. Every message is encrypted with the key in the code you scanned, and nothing goes through the internet. Remove the PC in My devices to end it.
- **GitHub** (api.github.com): once per launch, to check for a newer Kairos Music release. Nothing about you is sent.

To build Explore (Quick picks and Your artists), the app searches YouTube for the titles and artists of the few songs you play most, including songs on your phone. Nothing else about your music library (files, folders, playlists, history) is sent anywhere.

## What stays on your phone

To work, Kairos keeps the following in its private storage on your device:

- the list of songs found on your phone (title, artist, album, duration, file location)
- your playlists, favourites and settings
- your listening history (which song, when, and for how long), used for statistics, auto playlists and Discover
- online songs you played, favourited or added to a playlist (title, artist, YouTube video id, cover address)
- the PCs you paired in My devices: their name and key, and when playlists and favourites last changed
- your name, picture and colour for Listen together, if you set them
- answers from YouTube to what you searched and opened, for up to a few weeks, so the same isn't asked twice
- a cache of streamed audio (up to 1 GB), so songs replay without a connection; Settings > Streaming can clear it
- the text of the last crash, if the app crashes, so you can choose to copy it into a bug report

This data never leaves your phone, except what My devices shares with a PC you paired. Uninstalling Kairos, or clearing its storage in Android settings, deletes all of it. If Android's own backup is turned on, Android may include this data in your device backup, under Google's backup terms.

## Permissions

| Permission | Why |
|---|---|
| Music and audio (`READ_MEDIA_AUDIO`, or storage on Android 12 and older) | To find and play the songs on your phone |
| Notifications | To show playback controls in the notification |
| Foreground service (media playback) | To keep playing when the app is in the background |
| Change audio settings | For bit-perfect USB output on Android 14+ |
| Camera | Only when you scan a code, for My devices or Listen together. Pictures are read on the phone and not kept |
| Devices on your network (Android 17+), and Wi-Fi multicast | Only for My devices, so your PC can find this phone |
| Internet, network state | To stream, and to know when you are offline |

Folder access for `.lrc` lyrics files is only requested when you choose a folder, and is only used to read lyrics.

## Children

Kairos Music does not knowingly collect data from anyone, including children.

## Changes

If this policy changes, the new version will be published in this file with a new date.

## Contact

Questions: open an issue at https://github.com/Arif1221/kairos-online/issues.
