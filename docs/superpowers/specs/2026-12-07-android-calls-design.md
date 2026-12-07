# Android as a first-class call (G5: telephony)

Status: draft for discussion. Decisions marked **[decided]** are the maintainer's (2026-12-07); the rest are proposals or open
questions. Part of G5 ("hands-free seam"), see `docs/roadmap.md` and `2026-10-05-android-client-design.md`.

## Why

Hands-free use (a car, Bluetooth earbuds, a screen reader user who cannot look at the phone) wants the platform's own call
affordances: the headset's answer / hang up / mute buttons, a car's steering-wheel buttons, other apps' calls interrupting
politely, volume keys on call volume, and a ringing notification that can wake the phone. Faking one of these with a media
session (play/pause = mute) was the first idea; making the app a real call gets all of them at once, so that is the direction.

## What exists today (checked in the code, 2026-12-07)

- Invitations are already call-style notifications: `CATEGORY_CALL`, high importance, full-screen intent, Accept / Decline
  (`PresenceService.kt`).
- The audio is call-like by hand: `MODE_IN_COMMUNICATION` for the whole connection (`MeshVoiceHost.kt`), and the audio router
  (#164) makes the chosen device the "communication device" so speaker and mic move together.
- Permissions: `USE_FULL_SCREEN_INTENT`, `BLUETOOTH_CONNECT`; a foreground service of type `microphone`.
- Commands that matter here: `InvitePlayer`, `AcceptInvite` / `DeclineInvite` (accepting makes the phone locate the sender,
  walk to them and join), `LeaveConversation`, `WalkToArea`, `WalkToPlayer`, `SetMuted`.
- **Not there:** no Telecom registration (no `PhoneAccount` / `ConnectionService` / `core-telecom`), no audio-focus request.
  The platform does not know we are a call.

## The model **[decided]**

Presence is not a call. A **conversation** is a call. An **invitation** is an incoming call.

| App event | Call event |
|---|---|
| Invite arrives | Incoming call (ringing): answer / decline from the lock screen, headset or car |
| Accept the invite, or walk into a bubble / area meeting | Call becomes active |
| Mic mute / unmute (in app, notification, headset) | Call mute, kept in sync both ways |
| Another call arrives and takes the line | **Hold = leave the conversation, remember where; rejoin when the other call ends** |
| Leave, or the bubble dissolves | Disconnect |
| Mesh -> LiveKit escalation | Call stays up: the call belongs to the conversation, not the transport |

Sitting alone in a room is plain presence: no call, no status-bar call indicator, other apps' audio is not ducked.

### Hold = leave and come back **[decided]**

When the system puts our call on hold (a cellular or other VoIP call takes the line):

1. Record a **return ticket**: what to return to (an area meeting: its area key; a bubble: the member user ids and where we
   stood), when it was made, and our own status at that moment.
2. `LeaveConversation` (the avatar walks out, as it does for "Leave the bubble"); the room presence stays.
3. When the other call ends, honour the ticket: area meeting -> `WalkToArea(areaKey)`; bubble -> `WalkToPlayer` for the first
   remaining member that is still in the room (the bubble may have changed or dissolved: then say so, do not guess).
4. Tickets expire (proposal: 10 minutes) and are dropped if the user changed status to do-not-disturb or left the room or
   joined something else meanwhile.

Open technical question (spike): what tells us the other call has ended? A self-managed call that was put on hold is
not guaranteed to be resumed by the platform. Candidates: the system's own `onSetActive` callback, regaining audio focus, or
(avoid) `READ_PHONE_STATE`. Measure on the phone with a second phone ringing in.

### The call nudge **[decided; works on the wire today, needs Android UX]**

Gather-style: you joined a chat with someone who is not unmuting (or not looking); you press **Call** and their phone rings
with a system ring / notification, so they can pick up.

- **The wire already supports it [verified by the maintainer on the web client]:** an invitation sent to someone who is
  already in the same chat works natively, and the maintainer uses it today to signal the CLI. So no new protocol work:
  the nudge is the existing `InvitePlayer`, whether the person is in our bubble or elsewhere in the room. On an Android
  recipient it becomes a real incoming call (Telecom ringing); on the web it is WorkAdventure's own invitation UI; on the
  CLI it is the invite event. (Still worth one check from the Android sender: the outcome states and the server's
  "too many invitations" limit for someone already in the bubble.)
- **What is missing is the Android UX** to act on chat participants. Today the Conversation screen lists the members
  (`PersonRow`, tap opens the person's screen) and "Invite" lives only on the person's screen, where it is oriented to
  bringing someone *to* you and can be blocked by their status. Needed:
  - a **Call** action on each member row of the Conversation screen (and on the person screen when they are in our
    conversation), worded as a call, not "Invite";
  - the outcome shown in place: calling..., answered (they unmuted / replied), declined, too many, not available (their
    status blocks it, say why);
  - a way to ring everyone who is silent ("Call the quiet ones"), probably later;
  - per-sender mute on the receiving side: someone who keeps ringing you can be silenced (invites are server-limited, but
    a person can still be annoying);
  - TalkBack/hands-free: the same actions reachable without the screen later (e.g. a voice command), so keep them as
    session `Command`s, not UI-only logic.
  - Rules on the receiving side: never ring over another call (call waiting shows a quiet notification), respect do-not-disturb
    status (already blocks invites per #111), and show who is calling with their name.
- A nudge only reaches someone connected to WorkAdventure (an open tab or the app); it cannot ring someone who is offline.
- UI: a Call button on the person's screen and in the conversation members list, with the existing invite outcome states
  (calling..., answered, declined, too many).

## Telecom integration (proposal)

- `androidx.core:core-telecom` `CallsManager`, self-managed call per conversation: `addCall` with the call attributes, the
  call control scope (`setActive`, `setInactive`, `answer`, `disconnect`), the mute flow, current and available call
  endpoints (earpiece, speaker, wired, Bluetooth) and `requestEndpointChange`. Permission `MANAGE_OWN_CALLS` (normal, no
  prompt). Foreground service type `phoneCall` (Android 14+, with `FOREGROUND_SERVICE_PHONE_CALL`) in addition to
  `microphone`. Verify the library's current minimum API and quirks first (minSdk here is 26).
- **One owner of audio routing.** Today `AudioRouter` calls `setCommunicationDevice` and `MeshVoiceHost` sets the audio mode.
  Under Telecom the route changes become endpoint requests and Telecom owns the mode and focus. The existing route policy
  (speaker by default, a headset takes over, the microphone follows the device, the user's choice in the audio sheet) stays,
  as the policy that decides which endpoint to request.
- Voice engines (libwebrtc ADM, LiveKit's `NoAudioHandler`) start after the call is active; the order needs a spike.
- Ongoing call: a call-style notification with Hang up and Mute; the presence notification stays separate.
- Incoming call: the existing invite notification becomes the system's incoming-call UI.
- Multiple invites: Telecom allows one active self-managed call; more pending invites are listed, only the first rings.

## Risks

- OEM differences in self-managed calls (the maintainer's phone is a Samsung; test there, expect quirks).
- Play Console declarations for the new foreground service type.
- Whether and how a car (Android Auto) shows self-managed calls: unverified, may need the car app library.
- Anything with a cellular call, a car head unit or a second phone needs real hardware; none of it is testable in the cloud
  container or an emulator.

## Open questions

1. Does walking into a bubble / area meeting start the call automatically (the system treats it as an outgoing call we
   placed, quick and hands-free) or does it need a tap (safer, slower)? Proposal: automatic, with the existing dwell
   debounce so a walk-through does not flicker a call.
2. What does the call show as a name (the room? the people in the bubble? the area name for area meetings)?
3. Call waiting: while in a call, an invite should not ring over it. Proposal: a quiet notification with Accept (which
   leaves the current conversation) / Decline.
4. What happens to the call when the user mutes through the headset while the app is in the background: the existing mute
   path (`SetMuted`, source "headset") should be the single place; check that muted state and the call's mute state cannot
   drift.
5. Which hardware is available for tests: a car (Android Auto or Bluetooth only), a second phone for cellular interruptions.

## Spikes (each independent, in this order)

1. Register with Telecom and add one self-managed call per conversation, logging only: what the headset sends, what endpoints
   exist, what the system shows. No behaviour change.
2. The nudge from Android: a Call action on the Conversation screen's member rows using `InvitePlayer` (the wire is
   already verified); then the ringing side once Telecom is in (spike 1 first so it rings as a real call).
3. Endpoints replace direct routing in `AudioRouter`; mute follows the call mute.
4. Hold = leave; detect the other call ending; rejoin from the return ticket.
5. Incoming call UI for invites, call waiting.
6. Car (if hardware): does it show our call, do the steering-wheel buttons answer / hang up?

Media-button handling (play/pause) and the TalkBack pass are revisited after this; a real call gets the headset buttons for
free, so a MediaSession may not be needed at all.
