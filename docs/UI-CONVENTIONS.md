# UI conventions

Sonora has **two looks** — Classic and Immersive — and each owns its colours, type, shapes and
spacing. A screen must be built from the look it is drawn in. Mixing Material defaults into the
Immersive look (or raw padding values into either) is the most common source of "it looks
broken" reports. These rules exist because it happened.

Read this before touching a screen, and run the checklist at the bottom before calling the work
done.

## 1. Build from the look's own parts

| Need | Immersive | Classic |
|---|---|---|
| Page scaffold | `ImmersivePage` (large title, glass bar, insets) | the screen's own `Column` + `statusBarsPadding` |
| Selected/idle filter | `ImmersiveChip` / `ImmersiveChipRow` | `OptionRow`, pill `TextButton`s |
| Search field | `ImmersiveSearchField` | the screen's rounded `OutlinedTextField` with `AppAccent` |
| List section | `immersiveGroup` + `ImmersiveGroupRow` | `SectionLabel` + the screen's row composable |
| Primary button | `ImmersiveButton` | `Button(colors = ButtonDefaults.buttonColors(containerColor = AppAccent))` |
| Switch | `SwitchDefaults.colors(checkedTrackColor = Immersive.Accent, uncheckedTrackColor = Color(0xFF3A3A3F))` | same pattern with `AppAccent` |
| Row action (Request, Retry, Remove) | accent `Text` + `immersiveClickable` | accent/secondary `TextButton` |
| Surface | `Immersive.Page` / `Rialed` / `Card` shape | `AppBackground`, `tone(0xFF2A2A2A)` |

Never put a raw `OutlinedTextField`, `Button`, `TextButton`, `Switch` or `Card` on an Immersive
page without its look's colours and shape. A green focus ring or a green switch on the black
Immersive page is a bug, not a style choice.

### Chips are the one touch-target exception

Every control is at least 48 dp on both axes — buttons, rows, switches, sort rows, icon buttons,
the scrubber. **Filter chips keep the look's capsule height** (~28 dp, the app's original): growing
them to 48 dp made them read as rounded boxes, and that was reverted after the review. Keep the
chip contract instead:

- the capsule shape (`RoundedCornerShape(50)`) and the look's height;
- at least 48 dp wide (the label plus 12 dp of padding each side clears it);
- 8 dp between chips, never compressed, and the selected one scrolled into view;
- the row scrolls sideways instead of squeezing labels.

**Accent.** One choice serves both looks: `AppAccent` reads the active look's accent (Immersive
pink or the chosen colour, Classic green or the chosen colour). A shared component can therefore
use `AppAccent` and stay correct in both; an Immersive-only screen should still prefer
`Immersive.Accent`. A sheet's cover tint is a ground only: its ticks, badges and selected rows use
the accent, never the cover's colour.

## 2. Alignment grid

- **Immersive:** page content starts at `Immersive.Gutter` (20 dp). Large title, chip rows,
  fields and empty states share that gutter. Inset groups are drawn in a card that spans the
  gutter; their rows inset content by 16 dp inside the card, so row text starts at
  `Gutter + 16 dp` and both sides mirror.
- **Classic:** content starts at 16 dp; section headers and rows share it.
- **Home entries:** a row beside the shortcut grid uses that grid's exact columns:
  - Immersive: 20 dp gutter, 56 dp of art, 10 dp to the text (the shortcut tile's metrics).
  - Classic: 16 dp margin, 48 dp of art, 8 dp to the text.
  Copy those numbers; a 44 dp icon with a 12 dp gap puts the text off the column and is visible
  immediately under the tiles.
- A row is **one leading slot | one flexible text column | one trailing slot**. Give every row on
  a screen the same leading width; pick that width once (`64 dp` for artwork rows, `22 dp` for
  inset icon rows) and keep it.
- Trailing actions end at the same inset as the leading content, mirrored. Do not add an ad-hoc
  `padding(8.dp)` on one side to make it fit; the row's own trailing padding is the rule.
- If a row of chips can grow to three or more, make it scroll (`horizontalScroll`) instead of
  letting it run past the gutter.

## 3. Every async surface has four states

1. **Loading** — say "Loading…" or show the look's skeleton. Never show "Nothing yet" while
   the first answer is in flight.
2. **Empty** — say what to do next ("Open Search & request to ask for an album or a song") and,
   where it exists, offer the action itself. An empty **filter or search** is not an empty
   library: name the query ("Couldn't find “zzz”") or the filter ("Nothing in this filter").
3. **Error** — show the server's own sentence in the muted style and a **Retry** that repeats
   the exact call.
4. **Partial / stale** — show what arrived, keep waiting, and update in place; do not clear the
   list on a retry.

## 4. Compose correctness that keeps the UI stable

- Never call `remember` after a conditional early return; read state and remember it **before**
  the branch, or the slot table changes when the branch flips.
- Never call `stringResource` inside a `LazyListScope` builder; compute the string above it.
- Key lazy lists by stable ids, not indices.
- A lambda that launches work must use the screen's `rememberCoroutineScope`, and cancel its
  job on dispose (`DisposableEffect`).
- State that another screen can change (the DroppedNeedle link, a server setting) must be
  observed (a `changes` flow), not read once into `remember`.

## 5. Only what the server can do

A control the backend cannot serve is **hidden**, not shown and failed. Before adding a row,
chip or button, name the capability that backs it, then gate it:

- **Capability**: the server advertises it (`ServerCapabilities`, an OpenSubsonic extension) and
  the account has the right (admin for scan / now playing).
- **Data**: the filter has something to filter — Home's All/Music chips only when the account
  also has podcasts or audiobooks (otherwise both return the same feed); Library's "By me" only
  when an entry is actually owned; no "Songs" chip when the list holds folders and albums only.
- **Backend**: no Cast picker, song radio, Blend, playlist invitations, visibility, profile
  listing or cover editing on a plain Subsonic server; those are Spotify-only and their local
  implementations are no-ops that would report success.

A no-op in the backend (`= Unit`, `""`, `null`) is a bug that reaches the user as a dead row:
hide it at the call site, and keep the gate next to the component, not in the screen that
happens to use it first.

## 6. Words

- An entry reads as the action ("Request music", "Search & request"), not as the backend's
  product name. The product name belongs in the detail line and the connect form.
- Tabs say what they do, in the same verb form on both looks.
- A server answer is shown as sent; never invent an outcome, and never show an empty list as
  success.

## 7. Verify before saying it is done

- `./gradlew :app:assembleMobileDebug`, install on the phone.
- Screenshot **both looks** for the screens touched, and every state you wrote: loading,
  empty, error, populated, and (where it exists) partial.
- Check alignment by dumping bounds (`uiautomator dump`): the text of a row and the section
  header above it start at the same x; trailing actions end mirrored to the leading text.
- Check large font (200%) and RTL at least once for a new screen.
- A UI change is not "verified" from a compile.

## Checklist for a UI commit

- [ ] Only the look's components/colours/surfaces; no Material defaults in Immersive.
- [ ] Gutters and leading columns follow this file; trailing actions mirrored.
- [ ] Loading / empty / error+retry / partial handled; no misleading empty, filters name
      themselves.
- [ ] Every interactive control is at least 48 dp on both axes, at 100% and 200% font — the
      look's filter chips excepted (capsule height, ≥48 dp wide, 8 dp apart).
- [ ] Floating bars carry a scrim; no page text sits behind a label.
- [ ] Every row/action has a capability or data gate; no dead row on the server being used.
- [ ] No conditional `remember`, no `stringResource` in a list builder.
- [ ] Labels are actions; server sentences shown as sent.
- [ ] Screenshots of both looks and every state reviewed.
