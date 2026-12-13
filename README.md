# Now Playing - Cloudzz interactive Spotify UI + Cloudzz Community follow alert
Fabric mod for Minecraft 1.21.11 (Fabric Loader 0.18.4+, Fabric API 0.141.3+1.21.11, Java 21)

## Keys (all rebindable under Options > Controls > "Now Playing")
- K  connect Spotify (opens your browser once)
- J  settings popup + mouse mode. Press J again to close.
- H  mouse mode only (free cursor to click the player). Press H again to close.
- N  follow-alert edit mode (move / resize the follower alert). Press N or Esc to finish.

## Spotify player
Translucent card: album art, title, artist, progress, previous / play-pause / next.
In mouse mode:
- Drag the card anywhere; drag the bottom-right corner handle to resize (needs Edit mode on, Lock off).
- Arrow at the bottom-right of the card opens the dropdown:
  Queue tab = your real upcoming songs, Search tab = real Spotify search (type, press Enter).
  Click a song to play it. Shuffle / Repeat are in the dropdown header. Mouse wheel scrolls.
- Sliders icon at the top-right of the card opens the settings popup.
Settings popup: Hide/Show HUD, accent color (presets + rainbow slider), transparency, UI size,
edit mode, lock position, reset position, reset size. Saved to config/nowplaying_ui.json.

### Spotify limits
- Controls, queue and play-from-search need Spotify Premium and an active device
  (open Spotify and start any song once). Errors are shown in-game.
- Spotify's personal-tier apps need a Premium owner, allow at most 5 users and return max 10 search results.
- After updating from an older version, press K once to reconnect (one new permission).
- Clicking a queued song starts it directly (Spotify has no "jump to queue item"), so what follows may reorder.

### Spotify setup (unchanged)
developer.spotify.com/dashboard -> your app -> Redirect URI exactly: http://127.0.0.1:8888/callback
Client ID goes in .minecraft/config/nowplaying.json  {"clientId": "..."}

## Cloudzz Community follow alert (TikFinity)
Every new follower shows:  [USERNAME] / HAS JOINED THE / CLOUDZZ COMMUNITY
- Fades in, stays still, fades out. Opacity only - no slide, no zoom. Exactly 2 seconds in total.
- Several follows in a row queue up, one alert each. A repeat follow by the same user within 60 s shows once.
- Uses the player's accent color (change it in the J popup).
Setup:
1. Open the TikFinity DESKTOP app, sign in and connect it to your TikTok LIVE.
   Minecraft connects to its local Events API at ws://127.0.0.1:21213/ automatically,
   and keeps retrying every few seconds if TikFinity is closed or restarted.
2. Different port? Edit .minecraft/config/nowplaying_follow.json -> "port", restart Minecraft.
3. Press N to position it: drag to move, drag the corner to resize. The editor also shows
   whether TikFinity is connected. Outside edit mode the alert can't be clicked or moved.

## Build the JAR
Option A - GitHub (nothing to install):
1. Upload everything in this folder (including the hidden .github folder) to a GitHub repo.
2. Actions tab -> "Build mod" -> download artifact "nowplaying-jar" -> use nowplaying-1.0.0.jar (not -sources).
   The run also uploads "gradle-wrapper-files" (gradlew, gradlew.bat, gradle/wrapper) for local builds.
Option B - on your PC (Java 21 + Gradle 9.2+):
   gradle wrapper --gradle-version 9.2.1
   gradlew.bat build          (Mac/Linux: ./gradlew build)
   The jar is in build/libs/

## Install
Delete any old Now Playing jar, then put nowplaying-1.0.0.jar in .minecraft/mods next to Fabric API.
