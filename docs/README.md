# Docs

Which document is current, which is an archive, and who each one is for.

## Current

| Document | For | What it covers |
|---|---|---|
| [`../README.md`](../README.md) | users | what the app is, screenshots, install, server support |
| [`TESTING.md`](TESTING.md) | maintainers | emulators, the device matrix, Android Auto, the companion checks |
| [`RELEASING.md`](RELEASING.md) | maintainers | branches, the signing secrets, tags, the release workflow |
| [`UI-CONVENTIONS.md`](UI-CONVENTIONS.md) | contributors | the rules both looks follow: components, gutters, states, chips |
| [`DROPPEDNEEDLE.md`](DROPPEDNEEDLE.md) | maintainers | the optional request integration: link, credential, calls, screens |
| [`INGEST.md`](INGEST.md) | maintainers | the optional upload companion: token exchange, dedup, limits |
| [`NAVIDROME-COMPAT.md`](NAVIDROME-COMPAT.md) | maintainers | the client against Navidrome's Subsonic API |
| [`cli.md`](cli.md) | maintainers | driving a debug build over adb |
| [`api/`](api/) | reference | the Subsonic API notes the client relies on |
| [`upstream/`](upstream/) | licence | the notices inherited from the upstream projects |
| [`screenshots/`](screenshots/) | README | the gallery used by the README |

The trackers stay at the repository root: [`PLAN.md`](../PLAN.md), [`ROADMAP.md`](../ROADMAP.md)
and [`AGENTS.md`](../AGENTS.md).

## Archive — point in time, not maintained

| Document | Date | What it was |
|---|---|---|
| [`reviews/2026-12-10/`](reviews/2026-12-10/) | 10 Dec 2026 | the full interface review, its fixes and the evidence screenshots |
| [`audit-2026-10-18.md`](audit-2026-10-18.md) | 18 Oct 2026 | the code and performance audit |
| [`CHANGELOG-full.md`](CHANGELOG-full.md) | — | the changelog through the Spotify era |
| [`releases/`](releases/) | per release | the curated notes for each published version |

An archived document is kept for the record, not as current behaviour. It carries its date and
a banner saying so. Do not update an archive to match the app; write the current rule in the
current document and link the archive from here.
