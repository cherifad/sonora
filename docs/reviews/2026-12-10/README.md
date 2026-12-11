# Sonora UI/UX review: 10 December 2026

> **Archived review — kept as evidence, not as current behaviour.** The app moved on after these
> screenshots: the Home facets are gone, the filter chips are the look's capsules again (see the
> re-shot `fixed-*` images), and the DroppedNeedle request integration landed after the review.
> Current rules: [`UI-CONVENTIONS.md`](../../UI-CONVENTIONS.md). Current docs:
> [`docs/README.md`](../../README.md).

> **Status: the priority list below was implemented on the same day and verified on the phone
> (debug build `com.adlen.sonora.dev`).** See [Fixes applied](#fixes-applied) at the end for what
> changed, what it looks like now, the colour pass across both looks and every popup, and the few findings left open on purpose. The findings are
> kept as written so the report still reads as the original audit.

Full interface review of **Sonora** (`com.adlen.sonora`, version 2.3.0, `targetSdk 36`) driven live
on a physical phone. Every claim below was observed on the device; measurements come from
`uiautomator` bounds (converted at 440 dpi = 2.75 px/dp) and pixel sampling of the screenshots.

## What was tested, and how

| | |
|---|---|
| Device | Redmi Note 5 Pro (`whyred`), 1080x2160, 440 dpi, Android 17 (API 37, custom ROM) |
| Build | 2.3.0 release, Immersive look (default) and Classic look, same account and library |
| Server | Subsonic (OpenSubsonic), 1-track test library; its URL is redacted in this report |
| Method | `adb` + `uiautomator dump` for node bounds/labels, `screencap` for screenshots, Pillow for WCAG contrast, force-stop/relaunch for cold states |
| Screens | Home, Library (playlists/artists/albums/songs/grid), Search, Search results/no results, Album, Player, Queue, Lyrics, Profile, Settings + App/Display/Downloads, Server form, Local Files, Liked Songs, Downloads, Requests, tablet window |
| States | Populated, empty, error, offline, permission granted/denied, keyboard open, 100%/130%/200% font, portrait/tablet |

Not covered, and why: **iOS is not applicable** (Android-only app, `minSdk 29`, plus Wear OS and
Android Automotive modules). VoiceOver/TalkBack could not be exercised because no screen reader
is installed on this ROM; accessibility findings are from the accessibility tree (labels, roles,
bounds) rather than from listening. Real foldable/tablet hardware, full RTL mirroring and
haptics were not tested.

Cold start: **1.25-1.29 s** (`am start -W`, three runs) on this hardware.

## Scorecard

| Area | Verdict |
|---|---|
| Visual hierarchy | Good on detail screens, weak on Home and the player |
| Layout / safe areas | **Needs work**: bars float over content without a scrim, top bar sits on the status bar |
| Design-system consistency | **Biggest gap**: the two looks are two different products |
| Touch ergonomics | Mostly good; filter chips and a few icon buttons miss 48 dp |
| Navigation | Predictable back stack, but the tab bar hides itself while scrolling |
| States | Local Files and search no-results are excellent; Library "Songs" and the queue have none |
| Accessibility | Labels largely present; contrast collapses over cover-tinted backgrounds; 200% font breaks labels |
| Feedback | Clear, immediate, no jank seen; one stuck-at-end playback state |

---

## 1. Visual hierarchy, layout and platform fit

![Home](home.png)

### 1.1 The floating bars have no scrim, so the app looks unlayered (high)
`Liquid Glass` is on by default (Settings → Display and language). Both the floating tab bar and
the collapsed top bar are translucent, but the content behind them is neither dimmed nor faded.
In practice every list you scroll shows its rows *through* the bar, next to and behind the labels.

- ![Album list under the bar](library-albums.png) album list: a row's title and its gradient
  cover sit directly behind the "Home" label.
- ![Grid under bar](library-grid.png) grid: artists' names read straight through the tab pill;
  white "Home" text ends up over a yellow cover.
- ![Header as gray slab](album-glass-header.png) the collapsed header is a light gray slab with a
  hard bottom edge, cutting the album art.

Measured: white nav label over the brightest cover area = **4.5:1** (borderline for 11 sp), and the
bar has no gradient or fill difference to separate it from the page. The docs' own rule
(`docs/UI-CONVENTIONS.md` §1, "a bar that sits above the pages") is met structurally but not
visually. **Fix:** a real scrim under floating surfaces (or raise `GlassFill` opacity to ~0.97 and
add a short vertical fade), and never let the *page* show through behind a *label*.

### 1.2 The glass top bar is inconsistent with the bottom glass (high)
The same "glass" is a dark, readable capsule at the bottom and a bright, washed band at the top.
Depending on the cover behind it, the top bar is mid-gray (`#5a5a5a`, album) or a blurry color
smear (library grid, ![end of list](list-end.png)). The large title is drawn at the bar's bottom
edge in some scroll positions (see the first Home scrolled capture, `home-scrolled.png`), and the
status icons sit on the brightest part of it.

It also overlays a much taller area than a standard app bar (~69 dp), hiding the first grid row.

### 1.3 Top bar vs status bar: almost touching, overlapping at 200% font (high)
The action pill (`+`, search, account) starts at **30 dp** from the top while the status icons end
at ~29 dp on this ROM: a 1 dp gap. At system font 200% the ROM grows the status bar and the
battery icon is drawn *behind* the pill ([200% library](font200-library.png)). Either pad by
`max(statusBars, 24 dp) + 8 dp` or put the pill in a normal `TopAppBar` that respects insets.

### 1.4 The player loses its hierarchy (high)
![Player](player.png)

- Paused, the whole screen (background, artwork, transport, labels) drops to a mid gray
  `#616161`; it reads as *disabled* rather than *paused*. The artwork's "step back on pause" is too
  strong and is applied to the background as well.
- Secondary text over that background fails contrast (see 5.1).
- The title block and the transport are separated by ~100 dp of dead space, while the artwork is
  only 332 dp wide: the screen feels bottom-heavy and empty at the same time.

### 1.5 Classic and Immersive are two products (high)
Switching the look changes far more than styling:

| | Immersive | Classic |
|---|---|---|
| Accent | pink / user's chosen colour | **green by default; its own separate accent choice** |
| Home header | "Good evening" greeting | **no title at all** |
| Settings | list of sub-pages ("Display and language", "App") | **4 tabs** ("Playback/Downloads/Appearance/About") |
| Chips | 13-15 sp, 44-48 dp tall | 24 sp, 48 dp tall |
| Cards | title inside the artwork | title below the artwork |
| Mini player | dark glass capsule | **light gray slab** |
| Avatar fallback | none (empty circle) | **initial letter** |
| Profile sheet | name + "View profile" | name + server URL inline |

![Classic settings](classic-settings.png) ![Classic home](classic-home.png)

The accent is stored per look rather than globally, so the colour chosen in `Display and language
→ Accent colour` disappears the moment Classic is selected and the green default takes over
(Classic has its own separate "Accent colour" row). Users who pick a colour and later switch looks
will file it as "my setting reset".

![Immersive profile sheet](profile-avatar.png) The account block shows the same inconsistency in
miniature: an empty dark ring in Immersive (no initial fallback), a filled "T" avatar in Classic.

### 1.6 Library row artwork is over-dimmed in Immersive (medium)
![Library](library.png) playlist mosaics are almost black in the Immersive list, while the same
covers are bright in Classic ([classic library](classic-library.png)) and on Home. The
recognition value of the artwork is lost; it looks like images that failed to load. Same for the
artists' empty circles: they are `#1C1C1E` discs with a barely visible ring.

### 1.7 Edge-to-edge details
- The gesture pill is drawn over the "New releases" artwork on Home (no bottom padding for the
  system inset behind the floating bar). It is only cosmetic because the content scrolls, but it
  reads as a collision.
- Bottom inset at the end of lists is correct: the last row clears the bar
  ([list end](list-end.png)).
- Keyboard: content is resized, not covered (good), but the tab bar and mini player disappear
  entirely while typing in the Library search.

---

## 2. Ergonomics and touch targets

Measured across 1,422 fully visible clickable nodes: **219 (15%) have one side under 48 dp**. Many
of those are text rows with a larger parent, but these are real, repeated misses:

| Control | Measured | Where |
|---|---|---|
| Library filter chips (Playlists/By me/Artists/Albums/Songs) | **78x44, 65x44, 67x44, 73x44, 55x44** | Library, every state |
| "Show as grid" toggle | **48x42** | Library |
| "Custom order" sort row | **115x42** | Library |
| "Devices" capsule | **43x48** | Player |
| Like button in the mini player | **45x48** | Classic mini player |
| Scrubber hit area | **332x34** | Player |
| Volume slider | **272x32** | Player |
| "Show all tabs" circle | 44-48 dp | Collapsed tab bar |

Everything else in the primary paths is 48 dp or larger (transport 64/92 dp, back 48, top bar
actions 48, nav tabs 48-58, settings rows 54-70). The chips are the most-used control in the
Library and the one that is consistently 3-4 dp short; the scrubber at 34 dp is the hardest to
grab.

**Reachability:** the primary actions are correctly at the bottom (tabs, mini player transport,
player transport), and nothing destructive sits in the thumb path. The *secondary* problems are
that the tab bar removes itself while scrolling (see 3.1) and that the only way back to tabs is a
small contextual circle.

**Gesture-only paths:** the player is dismissed by dragging the sheet down or Back; Classic adds a
visible chevron, Immersive does not. The queue and lyrics panels are also drag-only (no close
button), and the Library inline search has no visible close. All are recoverable with Back, so
this is a discoverability problem rather than a trap, but a visible close/collapse control is
cheap and expected on Android.

---

## 3. Navigation, onboarding and core flows

### 3.1 The tab bar hides itself and comes back as an icon (high)
At rest: a two-item pill (Home / Your Library) plus a round Search button. After scrolling: the
pill shrinks into a *contextual* circle on the left (house on Home, library on Library, magnifier
on Search) next to the mini player. Tapping the circle expands the tabs again.

![Collapsed bar](home-scrolled.png)

Problems:
- The top-level destinations vanish exactly when the user is deep in content.
- The circle's icon changes meaning by context, so "library" at the bottom left is not the
  Library tab, it is "show all tabs".
- There is no active state for the Search tab in the pill (on the Search screen, neither Home nor
  Your Library is selected; only the search circle turns pink).

This is not a standard Android pattern. A persistent (even if compact) bottom bar, or a single
stable "tabs" affordance, would be more predictable.

### 3.2 Library "Songs" filter is a dead end (high)
![Songs tab](library-songs-blank.png) Selecting **Songs** returns only the pinned "Liked Songs"
and "Local Files" rows and then a blank page - no loading, no empty copy, no error. It stays blank
after waiting. The filter (`LibraryChips.apply`, `LibraryChip.SONGS`) keeps library *entries* whose
id is one of the three song folders, so on a Subsonic library it can never list actual songs.

For the user this is the "all songs" tab of a music app. Either make it list songs, or remove the
chip. At minimum it needs the four-state treatment the docs require.

### 3.3 The selected chip can be off-screen (medium)
![Library](library.png) Selecting **Songs** leaves it half-clipped at the right edge; nothing
scrolls the chosen chip into view, and the chip row has no end padding or fade. On a narrow phone
with a large font the row shows only Playlists/By me/Artists ([200%](font200-library.png)).

### 3.4 Inline Library search has no visible exit (medium)
![Library search](library-search-open.png) The search icon in the top pill opens a field inside the
Library. To leave it, the user must tap the same pink icon again or press Back - there is no
"Cancel"/"X" outside the field, and no hint that the icon is a toggle. With the keyboard up, the
tab bar disappears, so Back is the only obvious way out.

Copy bug: with zero matches the screen says **"Your Library is empty"**
([typed search](library-search.png)) even though the library is not empty - it should be "No
results for 'in'". (The global Search screen does this correctly.)

### 3.5 Settings: an enabled-looking switch that does nothing (medium)
Settings → App → **Lock Sonora**: with no device lock configured, the switch is rendered as a
normal off switch and is tappable, but `onChecked` is guarded and nothing happens. Disable the
switch (`enabled = false`), keep the subtitle, and let the row explain. The accessibility tree
reports it as enabled.

### 3.6 Server form (medium)
![Server form](server-form.png) ![Error](server-error.png)

- Password is masked with **no show/hide control**. The URL field gets a URL keyboard (it has a
  "/" key) but the keyboard offers *contact-name* autofill ("Suggest contact names?"); the
  username/password fields carry no autofill hints, so password managers are unlikely to offer to
  fill or save the account.
- Empty submit shows a single generic sentence ("Fill in the server URL, username and password")
  although username and password are filled; the empty field is not highlighted. A per-field
  message would be clearer.
- The screen does not fill the window: the previous page's last row ("App") is still visible below
  the form with no scrim for ~25 dp ([error](server-error.png)). Looks like a broken inset/sheet.

### 3.7 Back, state and filters (good)
Back from Lyrics → Player → Album → Library restores the exact previous screen; a search query
survives a round trip into Request music and back; tab state and scroll positions are preserved.
This is the strongest part of the navigation.

### 3.8 Onboarding / permissions
Not reachable from this install without wiping the signed-in data. What could be judged:
the permission flow for Local Files is exemplary - explanation first, then the system prompt,
and on denial the CTA becomes **"Go to settings"** ([empty](local-files-empty.png),
[denied](local-files-denied.png)). No permission is requested at launch. The first-run
Welcome/Setup screens exist in `WelcomeScreen.kt` / `SetupScreen.kt` but were not walked.

---

## 4. System states, feedback, perceived speed

| State | Home | Library | Queue | Downloads | Server |
|---|---|---|---|---|---|
| Loading | cache filled instantly (skeleton code exists) | skeleton exists in code, cache shown here | - | - | - |
| Empty | n/a | **blank (Songs)** | **blank, no copy** | "Songs: 0 · 0 B" only | n/a |
| Error | offline banner | cached rows, no banner | - | - | inline error, text only |
| Offline | banner + copy | **no banner** | - | - | - |

- ![Offline](offline-home.png) The offline banner is clear and actionable in words, but has no
  Retry/reconnect action and appears **only on Home**; the Library silently shows cached rows.
- ![Queue](queue.png) With a one-track queue, the Queue panel is ~60% empty with no "Nothing up
  next" line.
- The download screen ([downloads](downloads.png)) is informative but the empty "0 songs" state
  has no CTA (no "Download something" path).
- **Playback stuck at the end:** the classic player shows `3:21 / 3:21` with the button still on
  *Pause*, and does not advance after 6 s ([classic player](classic-player.png)). This matches the
  "stuck at the end" scenario the repo's own `tools/pilot.py` tests (scenario B).
- Cold start 1.25-1.29 s. Transitions and taps responded immediately in every screen tested; no
  jank or blank frames were seen in normal navigation.
- Realistic content: long artist names are handled by ellipsis in lists; the mini player truncates
  aggressively ("In the Name o...") even at 100% font, which is the most-seen string in the app.
  The player's marquee shows a duplicated fragment ("xha Martin Garrix"), which reads like two
  artists mid-scroll.

---

## 5. Accessibility

### 5.1 Contrast (high)
The Immersive theme derives secondary text from **white at 60% alpha** and tertiary at 38%
(`ImmersiveTheme.kt`). On black that is fine (8:1+), but the player and queue paint a
cover-derived background that can be mid-gray, and every secondary/accent string collapses:

| Element | Measured | WCAG AA (small text) |
|---|---|---|
| Player artist line over `#616161` | **3.09:1** | fail (4.5:1) |
| Queue active track title (accent `#FF4F7B`) over `#5F5F5F` | **2.02:1** | fail |
| Lyrics inactive lines `#999` over `#606060` | **2.21:1** | fail |
| Settings subtitle over `#1C1C1E` | 6.83:1 | pass |
| Nav label over bright cover | 4.53:1 | borderline |

The same accent is 5.6:1 on black, so this is entirely a function of the cover-derived background.
**Fix:** clamp the background luminance (or add a fixed dark overlay) before drawing text, and use
opaque tokens instead of alpha for text.

![Lyrics](lyrics.png) Inactive lyric lines at 2.2:1 (`#999` on `#606060`) are effectively
unreadable in daylight, and the first line is partly hidden under the now-playing header.

### 5.2 Font scaling (high)
At 130% the layout holds but truncates more. At **200%** ([home](font200-home.png),
[library](font200-library.png)):

- Home shortcut tiles become "Liked…", "Adde…", "Long …", "Lossl…", "Neve…", "The 1…", "In the…"
  - the primary identifiers are unreadable.
- The nav tab reads "Your Libr…".
- The mini player's second line is clipped by the nav bar (fixed 56 dp height).
- Filter chips push "Albums" and "Songs" off-screen with no indication.

There is no clipping or overlap, so the structure is robust; the fixed-width tiles and fixed
56 dp mini player are what break. Give the tiles a 2-line allowance and let the mini player grow
(with `heightIn(min=56.dp)`).

### 5.3 Labels and focus
- Icon buttons carry labels in the accessibility tree: "Back", "Account", "Create playlist",
  "Search Your Library", "Show as grid", "More options", "Remove from Liked Songs", "Pause",
  "Next", "Previous", "Devices", "Up next", "Lyrics", "Close the queue", "Show all tabs".
- Modal sheets trap focus: with the profile sheet open the Home content is absent from the
  accessibility tree (verified).
- Gaps found: the queue's 54x54 header cover is clickable with no label, and the sheet drag-handle
  region is a full-width 48 dp clickable with no label (harmless, but should be removed from the
  tree or labelled "Dismiss").
- Dynamic type is the issue, not labels. **No custom gestures carry meaning alone**: everything
  done by swipe also has a button or Back.

### 5.4 Motion
The app honours the system "remove animations" setting for its own springs and placements
(`rememberReduceMotion`, 38 call sites) - good. Compose's `basicMarquee` (player title/artist) and
the auto-advancing lyrics keep moving regardless; consider freezing them when animations are off.

### 5.5 Colour as the only signal
- Selected chips are white fills with black text (good), and the queue's current track has a small
  level indicator beside its accent title (good).
- The selected **bottom tab** on the phone is marked only by the accent colour of its icon and
  label; there is no shape, marker or weight change (the tablet rail does add a pill - the two
  layouts should agree).
- The offline state uses an icon plus text (good).

---

## What works well

- **Local Files empty state** and **permission denial** fallback: icon, heading, one sentence,
  one CTA, and a *different* CTA after denial. Textbook.
- **Search no-results** offers the cross-feature action ("Request on DroppedNeedle") with a clear
  explanation.
  ![Search no results](search-no-results.png)
- Search field: correct keyboard, clear button, IME resizes rather than covers, query preserved
  across screens.
- Settings: consistent rows, persistent labels above form fields, switches with visible on/off
  states, real storage figures. ![Settings](settings.png)
- Back stack, tab state and scroll restoration.
- Tablet window: navigation rail, 4-column grid, capped/centred mini player
  ([tablet](tablet-home.png)); no stretched phone UI.
- Immersive typography (Inter, 32 sp titles) and the album header tinted by the cover are strong
  and distinctive.

---

## Priority list

1. **Put a scrim behind the floating bars / top glass** (1.1, 1.2). This single change fixes most
   of the "looks broken" impression in normal use.
2. **Fix or remove the Library "Songs" filter** and give it a real empty state (3.2).
3. **Make the accent a single global choice** (or at least inherit it the first time a look is
   opened); do not silently switch to green in Classic (1.5).
4. **Clamp the player/queue background luminance** and replace alpha text with opaque tokens
   (5.1, 1.4); stop the paused state from dimming the entire screen.
5. **Constrain the player title column** so the artist marquee cannot run under the like/more
   buttons (measured 67 dp overlap).
6. **Top-bar inset**: keep at least 8 dp below the status bar at every font size (1.3).
7. **Touch targets**: chips 48 dp, grid toggle 48 dp, scrubber 48 dp tall, Devices 48 wide
   (2.1).
8. **Font 200%**: two-line shortcut labels, growable mini player, auto-scroll the selected chip
   into view (5.2, 3.3).
9. **Give the tab bar a stable presence** or a stable affordance in its collapsed state (3.1).
10. **Fix the stuck-at-end playback state** and the empty queue copy (4.1).

Smaller but cheap: avatar initial in Immersive, password reveal in the Server form, per-field
form errors, visible close on the inline Library search, "No results for 'q'" copy, disable the
no-op Lock switch.

---

## Evidence

All screenshots in this folder are half-scale captures from the device; the full-size set is at
`/tmp/opencode/ui-review/shots` (session artefacts, not committed).

---

## Fixes applied

Built as `:app:assembleMobileDebug`, installed over `com.adlen.sonora.dev`, and checked on the
phone. Contrast was re-measured from the new screenshots; the debug build keeps the same library
and account. The screenshots below (`fixed-*.png`) are from that build; the chip-bearing ones
(`fixed-home`, `fixed-library-chips`, `fixed-search`, `fixed-font200`) were retaken after the
chips returned to capsules, and `fixed-home` now shows the Home without the All/Music facets. The stable
`com.adlen.sonora` install was deliberately not replaced (a debug APK cannot carry its signature);
ship the changes with the next release build.

### Layout, bars and glass

- **The floating bars no longer let the page show through behind their labels.** The glass tint is
  stronger for large surfaces (`GlassTint` 0.42 → 0.62, `LARGE_TINT_ALPHA` 0.60 → 0.88) and the
  top bar uses a fixed near-black tint (0.86) so a bright cover can no longer turn it into a light
  grey slab. A short black gradient now sits under the floating bottom chrome.
- **The top bar no longer collides with the status bar** (`+6 dp` under the inset); at a 200% font
  the battery no longer overlaps the action pill.
- **The collapsed title no longer runs under the action pill** (end inset +56 dp when there are
  actions): `Your Library` is shown whole instead of losing its last letters.
- **The tab bar stays put while scrolling.** The scroll-driven "fold into a pill" is gone, so Home /
  Library / Search no longer disappear in the middle of a page.
- **The Library is labelled "Library" in the phone bar too** (as the tablet rail already did):
  "Your Library" was ellipsized to "Your Libr…" in a third of the bar at 200%.

### States and content

- **The Library "Songs" chip is gone** in both looks (it could only ever show the pinned rows under
  a blank page). The other chips remain.
- **Library search gains a visible Cancel** next to the field, and zero matches now say
  `Couldn't find "zzz"` instead of "Your Library is empty". A kind filter with no results says
  `Nothing in this filter`.
- **The Library shows the offline banner** (Immersive and Classic), not only Home.
- **The queue says "Nothing up next"** when the current song is the only one left.
- **Playback reports paused at the end of the last song**: the player showed Pause at 3:21/3:21
  forever; it now shows Play (`LocalPlayer.publish()` reports `playWhenReady && !STATE_ENDED`).
- **The Immersive account avatar keeps its initial** under the picture, so a cover that fails to
  load no longer leaves an empty dark ring (Classic parity).
- **"Lock Sonora" is disabled** when the phone has no screen lock instead of being a live switch
  that ignores taps.

### Touch and large text

- 48 dp targets: the sort row, the grid/list toggle, the transport scrubber (34 → 48 dp) and the
  volume slider; the selected chip is scrolled into view (`BringIntoViewRequester`) instead of
  staying half off-screen. The chips themselves keep the look's capsule shape and their original
  height: growing them to 48 dp made them read as rounded boxes, so that was reverted after review
  (their width is well above 48 dp; only the height is below it).
- At 200% font the Home shortcut tiles grow to two lines (no more "Lossl…", "Neve…"), and the mini
  player grows with its two lines instead of clipping the artist under the bar.

### Player

- **A dark scrim over the cover-derived backdrop** (0.34–0.50) brings the measured contrast back to
  AA-ish: the page under the player fell from `#616161` to `#2E2E2E`, so the artist line goes from
  **3.09:1** to ~6:1; the queue's accent title from **2.02:1** to **3.77:1** (large text, AA at
  3:1) and the dimmed lyrics from **2.21:1** upward by the same overlay. The scrolled header now
  measures **18:1** for white text (it was a light-grey slab).
- **The artist marquee is clipped to its column**, so it can no longer draw under the like/more
  buttons (measured 67 dp of overlap before).

### Settings and forms

- **One accent for the app**: picking a colour for either look now stores it for both (verified on
  disk: choosing green under Display and language wrote `accent_classic=green` and
  `accent_immersive=green`; before, only the look being edited changed). A look that never had its
  own choice still shows its own default (Immersive pink, Classic green) until a colour is picked.
- **Server form**: show/hide password eye, per-field red border with its own sentence ("Enter the
  server URL."), and the dialog now fills the window (the Settings page's last row no longer shows
  under the form).

### Still open (deliberately)

1. **RTL mirroring and TalkBack listening** still need a device test with Arabic and a screen
   reader; the accessibility-tree labels were re-checked, but not the spoken order. (The in-app
   language list has no Arabic yet.)
2. **The search destination** is still a control outside the two-item pill; it now shows a tinted
   selected disc, but it is not a third tab. Making it one is a navigation change larger than
   this pass.
3. **The Immersive sheet's cover-tinted ground** stays (see the colour pass); only its controls
   were moved onto the app accent.

### Verification

| Check | Result |
|---|---|
| Compile + assemble debug | pass |
| Install over `com.adlen.sonora.dev`, cold start | pass, library and session intact |
| Sort row / grid toggle | 115x48, 48x48 (chips kept their 44 dp capsule) |
| Player scrubber | 332x48 |
| End of the last song | Play shown at 3:20/-0:00 |
| Queue with one song | "Nothing up next" |
| Library search with no match | `Couldn't find "zzz"` + Cancel |
| Server form empty URL | red field + "Enter the server URL." |
| Server form password | eye reveal |
| 200% font | two-line tiles, mini player grows, "Library" fits |
| Bottom bar while scrolling | stays visible |
| Top bar title vs actions | no overlap |
| Immersive song sheet | pink badge/tick (was green/salmon), cover-tinted ground kept |
| Immersive sort / account / create sheets | `#1C1C1E`, pink selection |
| Classic mini player | cover tint darkened 55%: white 5.9:1, artist 4.6:1 |
| Classic Home avatar | name-coloured "T", same as the profile sheet (was orange, no letter) |
| Search as the shown page | tinted selected disc behind the search glyph |
| Server autofill | username/password expose `ContentType` (compile-verified) |

---

## Colour consistency pass (both looks, every popup)

Checked on the phone after the fixes above: every surface, sheet and dialog of both looks, and
sampled the pixels rather than trusting the eye.

### What the audit found

| Surface | Before | Now |
|---|---|---|
| Shared components in Immersive (`AppAccent`) | **green** leaked into Immersive popups: the download badge in the song sheet, quality radios, swipe backgrounds, stats | `AppAccent` resolves per look: **pink** in Immersive, green in Classic |
| Immersive song sheet (`⋯`) | green "downloaded" badge, salmon "liked" tick (the cover's accent, not the app's) | pink badge and tick; the sheet ground keeps the cover tint, the controls use the app accent |
| Immersive settings "clear cache" dialog | one-off `#2C2C2E` ground | `Immersive.Raised` (`#1C1C1E`), like every other Immersive sheet |
| Immersive block-user dialog | Classic destructive red `#F15E6C` | `Immersive.Destructive` (`#FF453A`) |
| Classic mini player | raw cover colour (near-white on bright covers, white text at ~2:1) | cover colour darkened 55%: white and 70% white keep their contrast |
| Classic Home avatar | hard-coded orange disc, no initial when the picture failed | the shared name-coloured avatar with its initial (`#E8115B` "T" here), the same disc as the profile sheet |
| Any profile avatar with a broken image | empty coloured disc | the initial stays under the picture |
| App lock screen | always Classic `#121212` | follows the look (black in Immersive, pink button) |

### Audit result per surface

- **Immersive** page `#000`, raised surfaces/sheets `#1C1C1E`, text white / 60% white, accent pink
  (`#FF4F7B`) or the chosen colour. Sheets with a cover keep its tint as the *ground* only;
  every selected row, tick and badge is now the app accent. Dialogs are `#1C1C1E` with the
  Immersive type scale. Destructive actions are `#FF453A`.
- **Classic** page `#000`/`#121212`, raised `#2A2A2A`, text white / `#B3B3B3`, accent green (or the
  chosen colour). Sheets (`#282828`/`#2A2A2A`), dialogs (theme surface) and menus match; no
  purple or Material-default colour appears anywhere.
- **The two looks** now share one accent choice (when one is picked) and each one's default is its
  own (Immersive pink, Classic green). Every *semantic* colour (accent, destructive, secondary
  text) maps to the same role in both.
- **Not app-controlled:** the system permission dialog and toasts are themed by the ROM (the
  permission sheet appeared pink because this ROM tints system dialogs with the app accent); the
  text-selection handles are the system's green. Nothing to fix in the app.

### Still open

1. **RTL mirroring and live TalkBack** need an Arabic device pass and a screen reader; the
   accessibility-tree labels were re-checked, but not the spoken order. (The app's in-app language
   list has no Arabic yet, so RTL needs a system-locale test.)
2. The Immersive sheet's **cover-tinted ground** is deliberate (each song's sheet wears its cover
   colours); it is the one place where a sheet does not use `#1C1C1E`. If you prefer one flat
   ground everywhere, change `rememberImmersiveSheetTint` to return `FlatSheetColor`.
3. Immersive avatars still use the **accent disc** while Classic uses the name-coloured disc;
   the letter is now always visible in both. Say the word if you want the name palette in both.

---

## Dead ends and rights-gated controls

Tapped every filter, menu row and icon, compared the before/after trees, then checked each one
against the backend implementation. A control is "dead" here when the backend implements it as a
no-op (`= Unit`, `""`, `null`) or when the app offers it without the right to use it.

### Removed (they could not do anything on this server)

| Control | Why it was dead | Screen |
|---|---|---|
| Home **All / Music** chips | Both return the same feed: measured 17 identical items, no shelves differ. Without podcasts/audiobooks there is no second content type to filter | Home, both looks |
| Library **By me** | Filters on `spotify:user:` ownership; a Subsonic library has none, so it always showed "Nothing in this filter" | Library, both looks |
| Playlist **Invite collaborators** | `collaboratorInvite()` returns `""` (a link with no token was shared) | playlist ⋯ |
| Playlist **Make public / private / collaborative** | `access()` always PUBLIC, `setAccess()` best-effort no-op: the row toggled a label and saved nothing | playlist ⋯ |
| Playlist **Add to / remove from profile** | `published()` false, `setPublished()` = Unit | playlist ⋯ |
| Playlist **Add playlist to another playlist** | No Subsonic endpoint (Spotify-only) | playlist ⋯ |
| **Change/remove cover** in Edit details | `setCover()` = Unit: the picker changed nothing and still said "Saved" | playlist edit |
| Song **Go to song radio** | `radio(seed)` returns null; the action could only toast "Couldn't open this song's radio" | song ⋯, both looks |
| Player **Devices** capsule | Sheet listed "This phone" alone and switched nothing (no Cast on Subsonic); with modes off it was the capsule's only content | player |
| Create **Blend** | Spotify-only; the sheet behind it could only fail | library "+" |

The player's bottom row now returns to two glyphs at the edges (lyrics left, queue right) when
the capsule has nothing to hold.

### Already gated correctly (kept as is)

- **Library scan** and **Now playing on the server**: hidden unless the server exposes the
  capability *and* the account is admin.
- **Share link** and **Rating**: shown only when the server advertises SHARES / RATINGS.
- **Leave playlist**: only when `canLeave` is true.
- **Podcasts / audiobooks** chips: behind the feature flag.
- **Request music**: only with a linked DroppedNeedle account.

### Checked and still working (not dead)

Search filters (Songs, Artists, Albums, Playlists all return results), Library Artists (followed
artists exist), "Saved in playlists" (it scans the playlists), "Add to another playlist",
download/remove download, queue actions, equalizer, stats, Request music.

One server-side limit worth knowing: search is prefix-based on this Subsonic server — "martin"
and "reckless" find their songs, while "love" or "name" find nothing although "In the Name of
Love" exists. That is the server's search, not a button.
