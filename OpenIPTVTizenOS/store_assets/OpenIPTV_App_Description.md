# OpenIPTV Description (KraftPlay)

## Revision History

| Version | Date | Description | Author |
|---|---|---|---|
| 1.0 | 2026-12-27 | Initial App Description for Samsung TizenOS TV submission (v6.4.0) | KraftPlay |

---

## Contents

1. UI Structure
2. Usage Scenario
3. Menu & Function Description
4. Key Policy
5. How to Change Languages

---

## 1. UI Structure (Depth Navigation)

| 1st Depth | 2nd Depth | 3rd Depth |
|---|---|---|
| **Main Screen** (Control Bar, Categories, Channel Grid/List) | **Fullscreen Player** (AVPlay / HTML5 + HUD) | **Quick Channel Drawer** / **Archive** |
| | **Settings** (8 sections) | Playlists & EPG, Appearance, Player, Remote, Categories, Navigation, Backup, About |
| | **Search Bar** (Live channel filtering) | Channel Results |
| | **Portals** (YouTube, RuTube, Browser, MSX) | External Samsung Browser / YouTube App |
| | **Context Menu** (Channel / Folder actions) | Favorites, Hide, Move, Archive |

---

## 2. Usage Scenario

1. **App Launch:** OpenIPTV starts cleanly on the **Main Screen** with no login required and no pre-loaded playlists.
2. **Add Playlist (BYO Content):**
   - Press **Blue** or navigate to the **Settings** button in the top control bar.
   - Select **Playlists and EPG** → **Add Playlist**.
   - Enter any legal public M3U/M3U8 URL (or import a local `.m3u` file) and save.
   - Optionally add an XMLTV / `.xml.gz` EPG URL.
3. **Browse & Play:**
   - Return to the **Main Screen**. Choose a category/folder and press **Enter / OK** on any channel.
   - The **Fullscreen Player** opens using hardware-accelerated **Samsung AVPlay** (with automatic HTML5 + HLS.js fallback).
4. **Controls in Player:**
   - Use **CH+ / CH-** or **Up / Down** to zap channels, **0–9** for direct channel number entry.
   - Press **Enter / OK** or **Info** to toggle the glass HUD (EPG, live/archive badge, aspect ratio, pause/play, favorites).
   - Press **Return (10009)** to hide HUD → close player → return to Main Screen.
5. **Multitasking:** Pressing **Home** triggers `visibilitychange`, pausing playback cleanly; returning resumes it.
6. **Exit:** Press **Exit (10182)** anytime, or press **Return** twice on the Main Screen (double-press-to-exit policy).

---

## 3. Menu & Function Description

### Main Screen
| No | Element | Description |
|---|---|---|
| 1 | **Control Bar** | Brand/Playlist selector, Search, Refresh, Portals (YouTube/RuTube/Browser/MSX), Clock, Settings |
| 2 | **Categories** | 5 display modes: Folders, Chips, Tabs, Dropdown, Sidebar |
| 3 | **Channel Grid / List** | Channel logo, name, number, current EPG program and progress bar |
| 4 | **Preview Pane** | Optional muted live preview when focusing a channel |

### Settings Screen (8 Sections)
1. **Playlists and EPG:** Add/edit/remove M3U/M3U8 playlists and XMLTV/GZIP EPG sources, CORS proxy.
2. **Appearance:** Language (`System` / `RU` / `EN`), theme presets, custom colors, Liquid Glass, fonts, list size, seasonal effects.
3. **Player:** Aspect ratio (`16:9`, `Fill`, `Fit`, `4:3`), buffering level, auto-fallback streams, HUD auto-hide timeout, sleep timer.
4. **Remote Control:** Reference table of Samsung TV remote key bindings.
5. **Categories:** Display mode, sorting, channel numbers, hidden categories/channels management.
6. **Navigation:** `Return` key behavior (`Double press to exit`, `Exit`, `Confirm`), MSX start URL.
7. **Backup & Security:** JSON export/import of settings, parental control PIN, clear cache.
8. **About:** App version (`6.4`), Samsung TV model & Tizen version diagnostics, reset data.

---

## 4. Key Policy

| Button | Key Code | Action | Remarks |
|---|---|---|---|
| **Arrow Keys (Up/Down/Left/Right)** | 38/40/37/39 | Spatial D-Pad navigation; Up/Down zaps channels when HUD is hidden | |
| **ENTER / OK** | 13 | Open selected item; toggle player HUD | |
| **CH+ / CH-** | 427 / 428 | Next / Previous channel in player | |
| **0–9** | 48–57 | Direct numeric channel input in player | |
| **Play/Pause** | 10252 / 415 / 19 | Pause / resume stream playback | |
| **Stop** | 413 | Stop playback and close player | |
| **Info** | 457 | Show player HUD and EPG details | |
| **Red** | 403 | Toggle channel search bar | |
| **Green** | 404 | Refresh active playlist and EPG | |
| **Yellow** | 405 | Context menu on focused channel / Archive in player | |
| **Blue** | 406 | Open Settings / Toggle favorite in player | |
| **RETURN** | 10009 | Close modal, hide HUD, go to previous screen, or exit on Main Screen | **Samsung Mandatory** |
| **EXIT** | 10182 | Immediately close the application | **Samsung Mandatory** |

---

## 5. How to Change Languages

| Items | Contents |
|---|---|
| **Supported Languages** | English (`en`) and Russian (`ru`) |
| **Automatic Detection** | By default (`System`), the app automatically follows the Samsung TV OSD language (`ru` → Russian, otherwise English). |
| **Manual Switch** | Go to **Settings** → **Appearance** → **App Language** and select **System**, **Русский**, or **English**. Changes apply immediately without restarting the app. |
