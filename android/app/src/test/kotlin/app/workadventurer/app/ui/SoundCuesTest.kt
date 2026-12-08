package app.workadventurer.app.ui

import app.workadventurer.protocol.SpaceChime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// The chimes the web client plays as you and others come and go (ProximityChatRoom, v1.35.1), by space (#134).
class SoundCuesTest {
    private val bubble = "https://play.example/@/o/w/r#7#1700000000"
    private val meeting = "abc123-red-table"

    @Test fun aBubbleSpaceHasAHashAndAMeetingAreaDoesNot() {
        assertEquals(true, isBubbleSpace(bubble))
        assertEquals(false, isBubbleSpace(meeting))
    }
    @Test fun youJoiningAndLeavingChimeTheKindOfSpace() {
        assertEquals(Cue.BubbleIn, cueFor(SpaceChime.Joined(bubble)))
        assertEquals(Cue.BubbleOut, cueFor(SpaceChime.Left(bubble)))
        assertEquals(Cue.MeetingIn, cueFor(SpaceChime.Joined(meeting)))
        assertEquals(Cue.MeetingOut, cueFor(SpaceChime.Left(meeting)))
    }
    @Test fun othersComingAndGoingChimeTheSame() {
        assertEquals(Cue.BubbleIn, cueFor(SpaceChime.PeerJoined(bubble, 3)))
        assertEquals(Cue.BubbleOut, cueFor(SpaceChime.PeerLeft(bubble, 2)))
        assertEquals(Cue.MeetingIn, cueFor(SpaceChime.PeerJoined(meeting, 3)))
        assertEquals(Cue.MeetingOut, cueFor(SpaceChime.PeerLeft(meeting, 2)))
    }
    // The web client keeps quiet about others once the space is bigger than five, so a crowd doesn't chime constantly.
    @Test fun aCrowdStaysQuietForOthersButYouStillHearYourOwnJoinAndLeave() {
        assertEquals(Cue.MeetingIn, cueFor(SpaceChime.PeerJoined(meeting, 5)))
        assertNull(cueFor(SpaceChime.PeerJoined(meeting, 6)))
        assertNull(cueFor(SpaceChime.PeerLeft(bubble, 6)))
        assertEquals(Cue.BubbleIn, cueFor(SpaceChime.Joined(bubble)))
        assertEquals(Cue.BubbleOut, cueFor(SpaceChime.Left(bubble)))
    }
}
