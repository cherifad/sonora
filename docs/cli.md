# Driving the app over adb (`tools/sonora-cli`)

Debug and beta builds answer a few commands sent over adb, so a test (or an agent) checks a feature
through the app's own code paths without screenshots or taps. Stable releases leave the receiver
off in their manifest, and it answers nothing outside debug and beta builds even if turned on.

```
tools/sonora-cli [-p com.adlen.sonora.dev] [-s serial] [-t 40] [--raw] <command> [args…]
```

Each command is one broadcast (`<package>.CLI`, held to the adb shell by the `DUMP` permission).
The app writes its JSON reply to `/sdcard/Android/data/<package>/files/cli/<request>.json` and to
logcat under `MyspotiCli`; the script reads it back, prints the `result`, and deletes the file.

Exit codes: `0` ok, `1` the command failed (the app answered an error, on stderr, or no reply in
time), `2` device unreachable (`adb get-state` is not `device`, or several devices and none named),
`3` adb failed, `4` the app is not installed (`pm path`), `5` disabled in this build (a stable build
has no CLI receiver: it leaves the broadcast's result at 0, where the receiver sets 1). The script always targets one device: `-s` or `ANDROID_SERIAL`, else the only one adb
lists; with several and none named it refuses. `ADB`, `ANDROID_SERIAL` and `MYSPOTI_PACKAGE` override
the defaults (the beta is `-p com.adlen.sonora`).

## Commands

| Command | Does |
| --- | --- |
| `status` | Version, debug/beta, signed in or not, what plays (uri, position, duration), whether the screen is open. `player` says who plays: `local` (the app's own player; `source` is `download` or `file`) or `engine` (Spotify); while the local player has a queue, `playWhenReady` says whether it is to play and `playbackState` whether it is `idle` (stopped by an error), `buffering`, `ready` or `ended`. `mirror` is the Connect mirror: `on` (the setting), `running`, the song it keeps the page on (`uri`, `paused`, `landed` once the page played it, `webPositionMs`), `handedAway` (playback went to another device), `failedUri` (a song the page would not play), and the page under it: `pageUri`, `pagePaused`, `pagePositionMs`, `hushed` (unheard), `quality` (the level given to the page: `low` while it mirrors), `bitrate` and `codec` of what it streams, `playsElsewhere` (another device has Connect), `activeDevice`. |
| `play <spotify:…> [context]`, `pause`, `resume`, `next`, `previous` | The player's own commands. |
| `nav <route>` | The open screen navigates to a route (`settings`, `downloads`, `queue`…). |

## What never leaves the phone

In logs and errors, `Bearer`/`Basic` credentials, `Cookie`/`Authorization` headers, JWTs, and
the values of fields and URL parameters named like a token, key, signature, session, cookie or
password. All replace with `***`; no command reads the app's own account tokens.

In a script, `--raw` prints the whole reply (`{"ok":…,"cmd":…,"result":…}`) and the exit code says
whether it worked, e.g. `tools/sonora-cli --raw status | jq .result.playing`.
