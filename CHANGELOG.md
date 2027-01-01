# Changelog

All notable changes to this project are documented here. The format is based on
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- **Android: the phone joins the server's LiveKit room (issue #134).** When a meeting moves to LiveKit (by size, or straight
  away for a big area), the app joins the room, hears everyone, and sends the mic only while unmuted. The conversation
  screen says "Connecting audio…" and "Can't connect audio in …" instead of claiming "Talking" before the audio is up. A
  second invitation replaces the first; a switch back to the mesh leaves the room. Log lines never carry the token or URL.
  Not yet built: asking a browser to restart when its mesh offer can't be answered, and a retry after the room drops.
  Notes: `android/docs/field-notes.md`.
- **Android: people who leave dim, then go (issue #134).** Someone who disconnects or walks out shows for a few seconds
  dimmed ("Disconnected…", "Left the area…") in the people list and in the bubble or area screen, and a bubble the server
  dissolves stays up dimmed before the screen steps back. The bottom button says "Disconnect" with a cross; the door icon,
  mirrored, is on Leave the area and Leave the bubble.
- **Android: the web client's chimes (issue #134).** One chime when you join or leave a bubble or meeting area, none for
  the people already there, and one each for people who arrive or leave afterwards while the space has five or fewer.
  Driven by each space's member list as `ProximityChatRoom.ts` does it, not by map state. Each event is logged as
  `WaChime`. Sounds bundled with credit in `android/THIRD_PARTY.md`; a sequence diagram is in `android/docs/chime-timing.puml`.
- **Android: status and conversation blocks (issue #111).** Locked bubbles, silent areas, megaphone zones and your own and
  others' do-not-disturb and busy statuses are shown and explained instead of offering a Join that cannot work. Full
  bubbles can't be known from the client; lockable areas are not covered yet.
- **Android: an app icon.** An adaptive launcher icon with a themed monochrome layer.

- **Downloadable adapters: the catalog and CLI recovery (issue #126).** When a server answers with an API version hash
  no built-in adapter knows, `wa join` reads the server's version, looks the hash up in `catalog/index.json` and, per
  the new `adapterUpdates` setting (`ask` by default, `auto`, `never`; `WA_ADAPTER_UPDATES`), downloads the adapter
  file after asking. The file is verified (sha256, strict schema, same origin, no redirects) and cached; it is data
  that only supplies a hash and handshake behaviour, not code. A built-in hash always wins and a catalog failure
  leaves the old `NEW_VERSION` behaviour. Code in `src/catalog/`; the published adapters in `catalog/`; rebuild the
  index with `node scripts/catalog-index.mjs`. See README "Version targets".
- **`--adapter-file <f>` (issue #126).** `wa join`, `wa selfcheck` and `scripts/selfcheck.mjs` load a candidate adapter
  file that is not in the catalog (also `WA_ADAPTER_FILE` and the `adapterFile` config key; `WORLD=live npm run
  scenarios` honours the env var). It wins over the catalog, the version probe and built-in hash matching.
- **The adapter watcher (issue #127).** `.github/workflows/adapter-watch.yml` and `scripts/watch/` re-read the
  production and staging home pages hourly; for a hash the catalog lacks they run the gate (proto-diff, `selfcheck`,
  live scenarios on production, Kotlin smoke) and publish the adapter to `catalog/` through a PR, or record a
  needs-attention placeholder and open an issue. A hash seen on both servers is gated once on each (`seenOn`).
  The schedule runs only when the repository variable `ADAPTER_WATCH_ENABLED` is `true`. How to read it:
  `docs/field-notes.md` "When the watcher says needs attention".
- **Android recovers from a new server version (issue #188).** A `NEW_VERSION` refusal triggers one recovery attempt:
  the app reads the server's version, finds the catalog adapter and applies its hash and handshake query. A
  "Compatibility update available" dialog asks first (Download, Cancel, and an "Auto-download next time" checkbox), and
  Settings on the Join screen holds the ask / auto / never choice. A failed recovery ends with a specific message
  instead of a generic join failure. See `android/docs/field-notes.md` "How the app recovers".
- **`selfcheck` runs the catalog pre-flight (issue #126).** `wa selfcheck` and `scripts/selfcheck.mjs` do what `wa join`
  does for a server newer than the built-in adapters, so `selfcheck --target production` works on a version that is
  only in the catalog.
- **`wa join --stt --transcript <file>` (issue #64).** Appends one JSONL line
  (`ts`, `speaker`, `text`) per finalized utterance to a file, so a call leaves a
  transcript without grepping the daemon log. Finals only, empty ones skipped; also
  `WA_STT_TRANSCRIPT`. Logic in `src/stt-transcript.mjs`.
- **STT hallucination mitigation + quality corpus (issue #61).** The worker decodes
  greedily (`temperature=0`, repeatable), drops filler-only finals on faint audio
  (`STT_FILLER_MAX_RMS`, default 0.06), collapses no-space loops and strips `U+FFFD`
  garbage, pins `STT_LANGUAGE=en` by default (`auto` restores detection; removes wrong-script
  output) and exposes `STT_*_THRESHOLD` decode knobs (unset by default). New: `scripts/stt-eval.mjs`
  + synthetic corpus in `test/fixtures/stt/`, `STT_TEE_DIR` live-call capture,
  `scripts/stt-eval-matrix.sh`. Findings and numbers in `docs/field-notes.md`.
- **STT to Space chat (issue #41).** In `--stt` listen mode the daemon now
  posts each final transcript to Space chat as one `Name: text` line (to every
  Space joined; chat is append-only and the displayed name is fixed per
  connection, so the speaker label is in the text), and shows each partial in a
  thought bubble over the avatar, cleared on final. The bubble is on by default
  for now; a separate flag is a later follow-up. Logic in `src/stt-room-output.mjs`.
  Verified live: partials updated the bubble and the chat line landed in a real
  browser's Proximity Chat. Finals only land once the stream flushes on a
  silence gap or close, so a clip with no trailing audio finalizes late.
- **The four `wa-1.34` behaviours #70 inherited on faith are now verified live
  (issue #71).** They were run against v1.34.0 with two
  headless avatars and a human: chat in both directions (exact text, correct
  sender), `wa greet` (walks over, ends facing the target), thought and speech
  bubbles (accepted, and a human saw both render), and invite-over (a human
  invited the avatar; it accepted and walked over). The adapter's `unexercised`
  list is now empty (this is not an audit of every CLI command — `wa quiet`,
  `wa wait-emote` etc. weren't separately run). Not added: a selfcheck step for these — they need a second
  participant, which an unattended run doesn't have.
- **`wa-1.34` adapter for prod WorkAdventure v1.34.0 (issue #55).** Prod moved
  from `v1.33.8` to `v1.34.0` and hard-rejected every client's 1.33 hash
  (`errorScreen NEW_VERSION`); #68 restored connections with a stopgap hash on
  the 1.33 adapter. This replaces it with a real adapter: vendored
  `proto/wa-1.34/`, its own hash set, registered as the newest release and the
  `play.workadventu.re` allowlist target, with the 1.33 adapter back to its own
  hashes. The 1.33.8 → 1.34.0 proto diff has no renumbered, retyped or renamed
  fields and no removal the client references. New `scripts/proto-diff.mjs`
  does that comparison structurally and flags `[USED by src/]` removals, and
  adapter tests now fail if a hash set drifts from its vendored proto or the prod
  allowlist isn't on the newest release. An unknown newer minor still falls back to
  the newest adapter, but the warning now says to expect `NEW_VERSION`. Runbook:
  `docs/field-notes.md` "When prod bumps". Verified live with
  `wa selfcheck --target production` (resolved `wa-1.34`; connect, move, speech
  bubble, area-meeting join pass); invitations, chat send, greet and thought
  bubbles were not exercised at the time — they have since been verified live
  (see the entry at the top of this section, issue #71).
- **Space chat — send/receive text chat over WA's `SpaceMessage` (issue
  #48).** Works identically whether the client's current "Space" is an
  ambient proximity bubble or a meeting-room area — same `_joinSpace()`
  machinery, same message shape. Not Matrix (see #39, deliberately
  deferred — `docs/field-notes.md` has the full model).
  `WorkAdventureClient.sendChatMessage(spaceName, text)` sends; an inbound
  `publicEvent`'s `spaceMessage` emits a `chatMessage` event. New daemon
  endpoint `POST /chat {text}` (sends to every Space currently joined) and
  `wa chat <text>` CLI command; `/state.lastChatMessage` reports the most
  recently received message. Verified live: two headless daemons in a
  shared bubble exchanged messages both directions over a real WA room.
- **LiveKit transport — connect + publish, confirmed working live (issue
  #8, partial).** Past WA's P2P-mesh size threshold, a meeting escalates to
  a LiveKit SFU instead of proximity WEBRTC. `WaAudio` now handles
  `livekitInvitationMessage` (connect via `@livekit/rtc-node`'s
  `Room.connect()`, first native dependency in this project) and
  `livekitDisconnectMessage` (tear down), publishing one audio track so
  `wa sound` works over LiveKit the same way it does over WEBRTC — `play()`
  routes to whichever transport is active automatically. `src/transcode.mjs`
  gained `ensurePcm()` (LiveKit takes raw PCM, not Opus). The shared LiveKit
  FFI runtime is released once at process shutdown
  (`disposeLiveKitRuntime()`), not per-room-disconnect. Verified live: real
  speech and short clips both play back clean, confirmed by a human listener
  on two separate machines. **Scoped deliberately**: full switch-back-to-WEBRTC
  robustness mid-session is still an explicit follow-up — see the issue for
  what's left. Subscribing to others' LiveKit audio (e.g. for STT) landed
  separately, below.
- **STT now works over LiveKit-escalated meetings (issue #23 follow-up).**
  `--stt` previously only wired transcription into the P2P werift path —
  any meeting big enough to escalate to LiveKit (i.e. most real multiuser
  rooms) had no audio subscription at all. `WaAudio` now subscribes on
  `RoomEvent.TrackSubscribed` and feeds each remote participant's audio into
  `SttStream`, sharing the existing `MAX_STT_STREAMS` cap with the P2P
  peers. LiveKit's `AudioStream` already hands back decoded 16kHz PCM, so
  `SttStream` gained a `raw` mode (`pushPcm()`) that writes straight to the
  worker socket, skipping the Ogg-mux/ffmpeg detour the P2P path needs to
  decode Opus. Consuming `AudioStream` uses an explicit `reader.cancel()` in
  a `finally` block, not a bare `for await...break` — see
  `docs/field-notes.md`'s LiveKit section for why that distinction matters
  (a throwaway diagnostic during #8 already found breaking early doesn't
  stop the native side from queuing frames). Verified live against a
  7-person LiveKit meeting: real transcripts attributed to the correct
  speakers via LiveKit participant identity.
- **Three more STT bugs found live in the same pass:**
  - `ensureWorker()`'s 15s startup-timeout path rejected the shared
    worker-ready promise but never reset it — one slow cold model-load
    permanently wedged STT for the rest of the daemon's life. Now kills the
    stalled process on timeout (so the `exit` handler resets state) and the
    window is 30s.
  - `--detach` redirects stdout to `daemon.log` (a plain file), but the STT
    console handler unconditionally wrote the interactive `\r\x1b[K`
    in-place-redraw sequence — in a file that just piles up as literal `[K`
    garble, and every final utterance was logged twice. Now gated on
    `process.stdout.isTTY`: a real terminal keeps the redraw UX, detached
    mode logs one clean, timestamped line per finalized utterance.
  - Every silence gap sent a `final` event even when the buffer never had
    real speech in it, spamming the log with blank `SCRIBE[name]: ` lines.
    The worker now only sends a final when there's actual text.
  - whisper-tiny occasionally loops on a short phrase for an entire
    utterance (a known small-model hallucination failure mode) — added a
    guard that detects a 1-6 word phrase repeating 4+ times in a row and
    truncates the runaway tail. **A real live call caught the first version
    of this guard not actually working for a single-word loop** (a
    `fucking` × 150+ hallucination sailed straight through) — the
    backreference regex it used let its own capture group swallow extra
    repeats of the word into the "phrase," so the match (and thus the
    "truncation" point) ballooned across the whole string instead of
    stopping early. Rewritten as explicit position-scanning, which doesn't
    have that ambiguity; re-verified against all previously-seen real
    examples, including the one that slipped through.
  - **Only the first two subscribed participants were ever transcribed.**
    Slots were first-come-first-served and held until the track went away,
    so a muted participant who happened to subscribe first squatted a slot
    while whoever was actually talking got `stt skipped`. The cap existed
    because the worker ran a whisper pass every 400ms on *any* non-empty
    buffer, silence included, all serialized behind one GPU lock. The worker
    now discards all-quiet buffers without calling whisper (100ms-window RMS
    against the existing quiet threshold, keeping a 0.2s lead-in), so idle
    open mics are nearly free, and the default cap is 8
    (`WA_STT_MAX_STREAMS` to override).
  - **A participant already in the room when the listener connected could be
    silently skipped.** WA can send two LiveKit invitations back to back;
    two overlapping `room.connect()` calls share one identity, so the server
    kicks the older one, orphaning its STT streams, and the survivor then
    skipped those tracks as "already listening". Connects are now serialized
    (a burst collapses to the latest invitation), the track handlers attach
    *before* `connect()` with a sweep of already-subscribed tracks after it,
    and a stream whose audio ends removes its own entry. Found with a
    multi-agent bench, not a human call — see `docs/livekit.md`.
  - People who joined the space *after* the listener were labelled by raw
    space-user id for the whole session (`SCRIBE[open-space_33]`) —
    `addSpaceUserMessage` / `updateSpaceUserMessage` weren't handled, only
    the initial member snapshot.
  - The worker now sends a `ready` hello on connect, so `SttStream`'s
    "no data within 3s" startup check no longer reconnects every silent
    stream once for no reason. The daemon also logs who it is transcribing
    (`stt: transcribing <id> — N active`, `stopped`, `audio ended`) and which
    room each LiveKit invitation is for.
- **Fixed a `.slice()`-vs-`.subarray()` bug that made every LiveKit-published
  clip longer than one frame into a repeating ~50Hz buzz** instead of its
  real content — every 20ms chunk's data pointer was silently resolving to
  the clip's first 20ms regardless of loop index, because
  `AudioFrame.protoInfo()` reads a typed array's `.buffer` directly and
  ignores `byteOffset`. See `docs/field-notes.md` for the full diagnosis.
- **Fixed `_navTo`'s tight-loop spin near crowded or jittery targets** —
  the actual cause of a severe, repeatable daemon crash (100–300%+ CPU, RSS
  to 1GB+, unresponsive to SIGTERM) hit while live-testing #8, confirmed via
  V8 CPU profiling to have nothing to do with WEBRTC/werift despite matching
  #29's symptom table closely. `src/wa-client.mjs`'s `_navTo` now trusts
  `walkTo()`'s own result instead of discarding it, plus a defense-in-depth
  minimum wall-clock time per outer-loop iteration.
- **Live speech-to-text (prototype, `WA_STT=1`).** The avatar can listen:
  `sendrecv` on the audio transceiver, a peer's Opus RTP is muxed to Ogg
  (`src/ogg-opus-mux.mjs`), decoded by a persistent `ffmpeg`, and streamed to
  a resident-model worker (`scripts/stt_worker.py`, `mlx_whisper`) over a Unix
  socket. Live sliding-window transcription — the terminal line redraws in
  place as later context corrects it, locking in on a silence gap. Guarded
  against WA's peer-connect churn (a cap + a single-fire guard, after it once
  spiked the daemon) and against MLX's Metal backend, which crashes on
  concurrent `transcribe()` calls (now serialized). Verify standalone with
  `node scripts/stt-selfcheck.mjs`. `WorkAdventureClient.spaceUserName()`
  resolves a peer's `spaceUserId` to their room name for the speaker label.
- **Stand in the player's eyeline.** `wa to` / `greet` / invite walks now aim
  `frontOf()` the target — ~30 px in the direction they're *facing*, not behind
  or beside them — and turn to face them on arrival. Players' `direction` is
  tracked; `/state` reports each player's `facing`.
- **Spawn at the real spawn point.** The client now spawns at the `.wam`
  map-editor "Start area" (`{ type: "start" }`, `isDefault` preferred) instead
  of the `.tmj` `start` tile layer, which on shared template maps is often a
  stale default elsewhere.
- **Mic prime.** On `pc connected` the client plays one ~0.4 s silence clip so
  the peer sees a live stream and clears the "mic on, receiving nothing" red
  indicator (#10) — no chime needed. Bounded burst; a continuous keepalive
  stream OOMs the daemon (werift's un-awaited send fan-out).
- **Respond to "invite over."** WorkAdventure's *invite to discussion* on the
  woka now auto-accepts and walks the avatar to the sender (`inviteReceived`
  event → `acceptMeetingInvitation` → `walkToPlayer`). `/state.lastInvite`.
- **Version-target adapters.** `src/adapters/` — one adapter per WorkAdventure
  `major.minor` (`wa-1.33` for prod, `wa-master` for staging) carrying its
  `apiVersionHash` set, proto path, endpoints and behavioural quirks. The client
  auto-detects the target from the server's landing page (override with
  `--target` / `WA_TARGET`), falling back to a host allowlist then a warned
  default. `wa status` and `GET /state` report the resolved target.
  `wa selfcheck [--target <id>]` smoke-tests a target; the prod run is the merge
  gate. `scripts/vendor-proto.mjs <ref>` vendors a WA proto + prints its
  `apiVersionHash`. `proto/messages.proto` moved to `proto/wa-1.33/messages.proto`.
- **Per-room collision maps.** `map/<org>/<world>/<room>/collision.json`
  (`build-collision.mjs <roomUrl>`); staging `tcm/workadventure/wa-village`
  baked.
- **`docs/field-notes.md`** — failure modes and non-obvious mechanics (spawn,
  `#10`, werift constraints, area-meeting debounce, staging specifics).

- **`wa wait-emote [player]`** (`POST /wait-emote`) — long-poll that blocks
  until a player emotes; `--emote 👍,👏` matches any of a list. The client now
  surfaces `emoteEventMessage` as an `emote` event. Plus `scripts/intro-sequence.sh`
  + `scripts/typewriter.mjs`: an emote-gated scripted intro that plays a sequence
  of voice clips, streaming each transcript to the terminal, advancing on 👍
  (👏 skips to the end, ❤️ jumps to a marked clip). `wa to <player>` now walks
  *into* the player's map area if they're in one, so the meeting actually forms.
- **Join `livekitRoomProperty` map-area meetings.** On maps that disable
  spontaneous proximity meetings (people talk only via map areas), the client
  now derives the area meeting's space name the way the front-end does
  (`slugify(shortHash(roomUrl) + "-" + areaId)`) and proactively joins/leaves it
  on `areaEnter` / `areaLeave`. A 2-person such meeting runs on WEBRTC, so
  `wa sound` works there today. Closes #13 for the common case; LiveKit
  transport for larger area meetings is still #8. Verified live in a
  `wam-preset-university` "coffee table" area.
- **Map-area awareness.** On connect the client fetches the room's `.wam`; on
  every move it emits `areaEnter` / `areaLeave` with the area's properties
  (`silent`, `jitsiRoomProperty`, `livekitRoomProperty`, megaphone, …). `/state`
  gains `areas`; `wa status` shows them. `WA_DEBUG=1` now logs every inbound
  message kind, and the daemon survives a stray throw in a timer / unawaited
  promise.
- **`wa sound` accepts any format** — non-Opus files (mp3/wav/m4a/…) are
  transcoded once via `ffmpeg` and cached in the temp dir (`src/transcode.mjs`);
  Opus-in-Ogg still plays with no transcode. Closes #9.
- **`wa sound <name|file>`** (`POST /sound`) — play an audio clip into the
  WorkAdventure **proximity voice chat**. The avatar joins the meeting as a real
  mic participant: answers the P2P WebRTC offer with
  [werift](https://github.com/shinyoshiaki/werift-webrtc) (one peer per
  `connectionId`), then streams a pre-encoded Ogg/Opus clip out as RTP. New
  `src/wa-audio.mjs` + dependency-free `src/ogg-opus.mjs`; bundled clips in
  `sounds/`. `wa-client.mjs` gained the Space/meeting layer (query round-trips,
  `joinSpaceQuery` + `addSpaceFilterMessage`, `spaceEvent` plumbing) and a
  `micOn` option. First step toward agent speech (issue #2).
- **`wa clear-bubble`** (`POST /clear-bubble`, `WaClient.clearBubble()`) —
  dismiss whatever speech or thought bubble is showing. WorkAdventure clears the
  bubble on an empty `SayMessage`. Closes #1.
- **`/state` now reports `facing`** (`up`/`right`/`down`/`left`) and `audio`
  (`{peers, connected, inMeeting}`); `wa status` shows `facing` inline.

### Changed

- **Walking over to a player (`wa to`, `wa greet`) now stops close and turns to
  face them**, instead of halting up to ~130px off still facing its travel
  direction. `navTo()` gained a `face` option; the daemon aims via a shared
  `walkToPlayer()`. Closes #4. (Later refined to stand in the player's eyeline
  — see Added.)

### Removed

- **BREAKING: `wa follow`, `wa unfollow` and `wa resume` (issue #81).** They
  were a client-side loop that kept walking toward a player; WorkAdventure has
  no such thing (its real follow is negotiated in a bubble — #76). Gone with
  them: `POST /follow|/unfollow|/resume`, the follow state, the `following`
  field in `/state` and the "following …" line in `wa status`. The removed
  commands now exit 1 with a pointer to `wa to <player>` (exit 0 under
  `--if-running`, so an already-installed plugin's old `Stop` hook is not a
  blocking error). `wa quiet` stays as a
  standalone command (nearest empty area, or stay put if already quiet) and no
  longer pauses anything. **The Claude Code plugin loses its `Stop` hook**
  (`wa resume`) — it now only steps the avatar away while Claude works; it no
  longer walks back afterwards. `WorkAdventureClient.follow()` (library API, used
  by `src/find-player.mjs`) is untouched.

### Fixed

- **`wa-cli` joined a staging `--room` with the production pusher and woka list** and was refused with "invalid
  character texture". It now uses the staging ones (the explicit `--pusher` and `--api-version` flags still override);
  found by the watcher's first dry run (#127).
- **`SttStream` no longer drops audio pushed before its pipeline exists (issue #58).**
  After a cold worker spawn (~2–5 s of MLX import + model warm) the first seconds of
  speech were silently dropped, and `scripts/stt-selfcheck.mjs` false-passed with a
  truncated transcript. Early audio is now queued (bounded to 15 s, oldest dropped)
  and flushed when the pipeline is up; the selfcheck asserts the head of the bundled
  clip and defaults to `sounds/claude_intro.wav`.
- **Parallel daemons no longer share discovery files or a log (issue #65).**
  Every daemon wrote the same `daemon.json` / `wa-daemon.json` and every
  detached daemon logged to one `daemon.log`, so a bare `wa status`/`wa leave`
  addressed whichever daemon started last, an exiting daemon deleted a
  survivor's advertisement, and `wa join --port N` could report "already
  joined" for a different daemon. Now: `daemon-<port>.json` / `daemon-<port>.log`
  (`src/daemon-registry.mjs`); a daemon removes only its own file; advertisements
  with a dead pid are pruned (a `kill -9`'d daemon used to leave a stale one).
  The CLI uses an explicit port if given, else the single running daemon, else
  the default — and with several running it refuses and lists them rather than
  guessing. `wa join` never discovers. **Behaviour change:** scripts that read
  `~/.workadventurer/daemon.log` / `daemon.json` must use the per-port names.
- **The STT worker no longer outlives its daemon (issue #57).** `stopWorker()`
  had no callers, and a `kill -9`'d daemon can't clean up anyway, so
  `stt_worker.py` orphans piled up (one lived 5+ days). The worker is now
  spawned with a piped stdin and exits on EOF — the OS closes it however the
  daemon dies — and removes its socket; `shutdown()` also SIGTERMs it, and
  `stopWorker()` resolves only once it has exited. Each daemon gets its own
  socket (`.wa-stt.<pid>.sock`), so two daemons no longer unlink and orphan
  each other's worker. Logic in `src/stt-worker-proc.mjs`. Verified against
  the real MLX worker: graceful stop exits 0, a SIGKILLed parent takes the
  worker down within 2 s. (First live attempt failed — the worker's exit-time
  log hit `BrokenPipeError` on the dead parent's stderr and killed its own
  watcher thread; exit first, don't log.)
- **A rejected connect no longer storms (issue #56).** Every reconnect attempt's
  client was wired with the reconnect-on-close handler, so each attempt the
  server rejected (it closes the socket) started another concurrent chain —
  attempts grew ~2^N (1187 connections and 1605 logins in 100 s against a fake
  pusher; ~41% CPU, 348 MB RSS at 2 min). Now `src/reconnect.mjs` runs exactly
  one chain and only the live client triggers it. Also: the server's
  `errorScreenMessage` is a typed `ServerRejectedError` (`code`, `retryable`)
  with a readable message instead of `[object Object]`; `NEW_VERSION` (or a
  `timeToRetry` ≥ 1 h) is fatal — no retry, clear message, exit 1, for both the
  initial connect and an established daemon (a failed initial connect used to
  die as an uncaught exception and leave a daemon with no control API);
  `scripts/selfcheck.mjs` now reports a rejected hash as
  `apiVersionHash accepted: FAIL` instead of a timeout. Repro tooling:
  `scripts/fake-pusher.mjs`.
- **Area-meeting join/leave is debounced.** `_handleAreaMeeting` fired
  `_joinSpace` / `_leaveSpace` on every `livekitRoomProperty` boundary crossing;
  walking through an area-dense map (staging `wa-village`) churned WebRTC peers
  up/down and OOM'd the daemon / crashed the browser. Now: join after 1.5 s
  dwell, linger 2.5 s after leaving. Walking through is a no-op.
- **`walkToPlayer` aborts when the target leaves view** instead of marching to
  their stale last-known position for the full timeout (which wedged the event
  loop against audio teardown). 3 s grace, then bail.
- **Audio: handle the offer-initiator role.** The server assigns each WebRTC
  connection's initiator per `webRtcStartMessage`; we only knew how to answer,
  so connections where the server made *us* the initiator hung at "connecting".
  Now we send the offer when told to.
- Audio: re-assert `microphoneState` while a clip plays, to shrink the window
  where other clients show a phantom muted-mic icon (#10; not a full fix).
- **Closes #10 — mic-state propagation.** `client.micOn` is now the single
  source of truth every mic-announcing path respects — nothing hardcodes
  `true` anymore. Fixes a regression the STT `listen` mode had reintroduced
  (a listener ran the full talker announce schedule and raced its own
  explicit "mic off"), plus real failure-recovery gaps: `_primeMic` retries
  once and falls back to an honest mic-off instead of leaving the mic
  claimed-on with nothing ever sent; a corrupt/empty cached clip is deleted
  so it can't poison that cache key forever (`transcode.mjs`'s new
  `invalidateCache()`); `play()` claims its in-flight guard synchronously so
  a prime can't race a real clip; `_leaveSpace` clears pending re-announce
  timers so a fast leave→rejoin can't fire one against a later membership.
- **Closes #32 — 3+ simultaneous peer connections misnegotiating.** Root
  cause: `_loadIce()` only started on `spaceJoined`, well after
  `addSpaceFilterMessage` (sent from `_joinSpace`) had already made the back
  start setting up peer connections — any `RTCPeerConnection` built in that
  window got werift's constructor-default STUN-only ICE list, permanently
  (werift snapshots it at construction and never re-reads it). `_iceReady`
  is now a memoized promise kicked off eagerly in `WaAudio`'s constructor;
  every peer construction awaits it first. Defensively, a zero-ICE-candidate
  offer/answer is now detected (werift's ICE gathering always reports
  "complete" even with none) and torn down rather than sent. A bounded
  closed-connection-id set stops a late signal from resurrecting a torn-down
  connection. Verified live: a 3-daemon session that reliably reproduced the
  failure pre-fix ran clean post-fix, every connection carrying real ICE
  candidates.

### Known issues

- **#29 — daemon can leak memory across peer-connection cycles**, milder than
  first thought: two of the three hangs that looked like this were actually
  the area-churn and `walkToPlayer` bugs above (both fixed here). The
  remaining gap — `_closePeer` doesn't `await pc.close()` or explicitly stop
  the track — no longer reproduces in normal use, including sustained
  daemon-to-daemon runs.
- **#31 — the avatar doesn't appear in WorkAdventure's left-hand users list.**
  That list is the world-wide `allWorldUser` Space, which the client never
  joins.

## [0.2.0] - 2026-09-08

A `wa` CLI, a control daemon, and a Claude Code plugin, so the avatar can be
driven from a shell — or ambiently by a Claude Code session (quiet while Claude
works, back at your side when it's done).

### Added

- **`wa` CLI** (`bin/wa.mjs`, `npm i -g workadventurer`): `join`, `leave`,
  `status`, `to`, `follow`, `unfollow`, `quiet`, `resume`, `greet`,
  `speech-bubble`, `thought-bubble`, `goto`. Auto-starts the daemon on demand;
  `--if-running` makes any command a no-op when no daemon is up.
- **`src/wa-daemon.mjs`** — long-running presence: holds the socket, answers
  pings, runs the follow loop, reconnects (bounded retries) on a socket drop.
  HTTP control API on `127.0.0.1:8787`. Advertises itself at
  `$TMPDIR/wa-daemon.json` and `~/.workadventurer/daemon.json`; detached, it
  logs to `~/.workadventurer/daemon.log`.
- **`wa quiet` / `wa resume`** — pause the follow and walk to the nearest empty
  named area; then walk back and resume. `MapNav.nearestEmptyArea()` /
  `areaAt()`.
- **`wa follow`** searches the map (a short wander sweep) for a player who isn't
  in view yet, instead of failing.
- **`src/config.mjs`** — config resolution: flags → env
  (`WA_ROOM`/`WA_NAME`/`WA_DAEMON_PORT`/…) → `~/.config/workadventurer/config.json`
  → built-in defaults.
- **Claude Code plugin** (`plugin/`): `UserPromptSubmit` → `wa quiet` and
  `Stop` → `wa resume` hooks (no-op when no daemon), a `/wa` command, a
  `workadventure` skill, and the `workadventure` subagent. A root
  `.claude-plugin/marketplace.json` for `claude plugin install`.
- Spawn on the map's `start` layer when no `spawn` is given; `map/collision.json`
  carries the `start` tiles and named `.wam` areas; `MapNav` gains
  `randomSpawnPx()`, `roomAt()`, `pointOutsideRoom()`.
- `WorkAdventureClient.follow(getTarget)` — continuous ~100 ms control loop for
  smooth tracking; room-aware `followPoint()` waits just outside an enclosed
  room rather than following in.

### Changed

- Package is publishable: `bin`, `files`, `engines`, `"private"` removed.
- Renamed `src/find-david.mjs` → `src/find-player.mjs` (npm script
  `find-player`); it was already generic over the target name.
- The follow subject survives `wa quiet` (paused) and is dropped only by
  `wa unfollow` — no separate "target" concept.
- The subagent/agent drives the `wa` CLI instead of raw `curl`.

### Breaking

- Text-bubble action renamed `say` → `speech-bubble` / `thought-bubble`:
  `WorkAdventureClient.say()` → `speechBubble()` + `thoughtBubble()`; daemon
  `POST /say` → `POST /speech-bubble` + `POST /thought-bubble`. `say` is
  reserved for a future voice feature.

## [0.1.0] - 2026-09-08

First working version: a headless client that holds a real avatar in the
afrolabs open-space, walks to a named player, and follows them.

### Added

- `WorkAdventureClient` (`src/wa-client.mjs`):
  - anonymous login (`POST /anonymLogin`), JWT passed as the WebSocket
    subprotocol
  - `/ws/room` handshake with the full query string, including the `tabId`
    parameter the deployed server requires
  - `apiVersionHash` (`bfd20fc4`) reproduced from the `v1.33.5` tag
  - the undocumented outer frame envelope `{ 1: seq, 2: payload }`, wrapped on
    send and unwrapped on receive (repeatable field 2)
  - `roomConnected` → `joinRoomFront` → `roomJoined` join sequence
  - world model from `userJoinedMessage` / `userMovedMessage` /
    `userLeftMessage`; `listPlayers()` / `findPlayer()`
  - `walkTo()` — client-authoritative straight-line movement with a
    position-centred viewport (works around the pusher's 1600-zone viewport
    crop that otherwise hides every nearby player)
  - `say()` — speech-bubble / thinking-cloud messages
- `MapNav` (`src/map-nav.mjs`): A\* on the 8-connected tile grid (octile
  heuristic, no corner-cutting) plus line-of-sight path smoothing.
- `navTo()` on the client: follows the smoothed A\* route, re-plans every ~2 s
  to track a moving target, falls back to `walkTo()` when no route exists.
- `scripts/build-collision.mjs`: bakes `map/collision.json` from the live
  `open-space.wam` and its `.tmj` (collisions layer + tileset `collides` flags +
  `.wam` furniture entities).
- `src/find-david.mjs`: driver that connects as `claude`, finds a named player,
  navigates over, greets them, and follows. (Renamed to `find-player.mjs` in
  Unreleased.)
- `README.md`: the reverse-engineered protocol write-up.

[Unreleased]: https://github.com/campey/workadventurer/compare/v0.2.0...HEAD
[0.2.0]: https://github.com/campey/workadventurer/compare/v0.1.0...v0.2.0
[0.1.0]: https://github.com/campey/workadventurer/releases/tag/v0.1.0
