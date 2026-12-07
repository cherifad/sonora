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
   where it exists, offer the action itself.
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

## 5. Words

- An entry reads as the action ("Request music", "Search & request"), not as the backend's
  product name. The product name belongs in the detail line and the connect form.
- Tabs say what they do, in the same verb form on both looks.
- A server answer is shown as sent; never invent an outcome, and never show an empty list as
  success.

## 6. Verify before saying it is done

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
- [ ] Loading / empty / error+retry / partial handled; no misleading empty.
- [ ] No conditional `remember`, no `stringResource` in a list builder.
- [ ] Labels are actions; server sentences shown as sent.
- [ ] Screenshots of both looks and every state reviewed.
