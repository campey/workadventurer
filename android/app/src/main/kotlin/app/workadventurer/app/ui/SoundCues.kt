package app.workadventurer.app.ui

import app.workadventurer.protocol.SpaceChime

/** The chimes the web client plays (ProximityChatRoom, v1.35.1): one pair for a bubble, one for a meeting area. */
enum class Cue { BubbleIn, BubbleOut, MeetingIn, MeetingOut }

/** Like the web client, others coming and going stay silent once the space holds more people than this. */
const val MAX_PEOPLE_FOR_CUES = 5

/** A bubble's space is named after the room URL plus `#<group id>#<time>`; a map meeting area's is a slug with no `#`. */
fun isBubbleSpace(spaceName: String) = '#' in spaceName

/**
 * The chime for one change in a space's members, by the web client's rules: you joining or leaving a space always chimes; someone
 * else coming or going chimes only while the space holds [MAX_PEOPLE_FOR_CUES] people or fewer. The people already there when you
 * join never chime (RoomState leaves them out).
 */
fun cueFor(chime: SpaceChime): Cue? {
    val bubble = isBubbleSpace(chime.spaceName)
    return when (chime) {
        is SpaceChime.Joined -> if (bubble) Cue.BubbleIn else Cue.MeetingIn
        is SpaceChime.Left -> if (bubble) Cue.BubbleOut else Cue.MeetingOut
        is SpaceChime.PeerJoined -> if (chime.size > MAX_PEOPLE_FOR_CUES) null else if (bubble) Cue.BubbleIn else Cue.MeetingIn
        is SpaceChime.PeerLeft -> if (chime.size > MAX_PEOPLE_FOR_CUES) null else if (bubble) Cue.BubbleOut else Cue.MeetingOut
    }
}
