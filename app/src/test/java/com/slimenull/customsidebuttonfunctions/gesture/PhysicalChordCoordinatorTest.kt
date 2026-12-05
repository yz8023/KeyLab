package com.slimenull.customsidebuttonfunctions.gesture

import com.slimenull.customsidebuttonfunctions.model.*
import org.junit.Assert.*
import org.junit.Test

class PhysicalChordCoordinatorTest {
    private val left = PhysicalKey.LEFT
    private val up = PhysicalKey.VOLUME_UP
    private val down = PhysicalKey.VOLUME_DOWN
    private val single = KeyBinding(action = ActionType.CAMERA)
    private val chordAction = KeyBinding(action = ActionType.FLASHLIGHT, vibrate = true)
    private fun settings() = AppSettings(enabled = true, physicalKeys = PhysicalKeyProfiles(
        left = PhysicalKeyProfile(single = single, long = single, longPressMs = 600),
        volumeUp = PhysicalKeyProfile(single = single),
        volumeDown = PhysicalKeyProfile(single = single),
        chords = PhysicalChordBindings(leftVolumeUp = chordAction, volumeUpDown = chordAction)))
    private fun configured(): PhysicalChordCoordinator = PhysicalChordCoordinator(400).apply { configure(settings(), 0) }

    @Test fun chordBothOrdersSuppressesSinglesAndWaitsForRelease() {
        for ((a, b) in listOf(left to up, up to left)) {
            val c = configured()
            assertTrue(c.down(a, 10, true).isEmpty()); assertTrue(c.down(b, 20, true).isEmpty())
            assertTrue(c.advance(900, true).isEmpty())
            assertTrue(c.up(a, 910, true).isEmpty()); assertTrue(c.up(b, 920, true).isEmpty())
            assertEquals(1320L, c.nextDeadline()); assertTrue(c.advance(1319, true).isEmpty())
            val result = c.advance(1320, true).single() as PhysicalChordCoordinator.Action.Chord
            assertEquals(PhysicalChord.LEFT_VOLUME_UP, result.chord); assertEquals(chordAction, result.binding)
            assertTrue(c.advance(2000, true).isEmpty())
        }
    }
    @Test fun volumePairIsOnlyADeferredPlan() {
        val c = configured(); c.down(up, 1, true); c.down(down, 2, true)
        c.up(down, 3, true); c.up(up, 4, true)
        assertEquals(PhysicalChord.VOLUME_UP_DOWN, (c.advance(404, true).single() as PhysicalChordCoordinator.Action.Chord).chord)
    }
    @Test fun powerFirstSuppressesUntilAllReleased() {
        val c = configured(); c.power(true, 1)
        c.down(up, 2, true); c.power(false, 3); assertTrue(c.up(up, 4, true).isEmpty())
        assertTrue(c.advance(1000, true).isEmpty())
        c.down(up, 1001, true); c.up(up, 1002, true)
        assertEquals(single, c.advance(1402, true).single().binding)
    }
    @Test fun volumeFirstThenPowerCancelsPending() {
        val c = configured(); c.down(up, 1, true); c.up(up, 2, true)
        c.power(true, 401); c.power(false, 402)
        assertTrue(c.advance(1000, true).isEmpty())
    }
    @Test fun simultaneousDeadlinePowerIsHandledFirst() {
        val c = configured(); c.down(up, 1, true); c.up(up, 2, true)
        c.power(true, 402)
        assertTrue(c.advance(402, true).isEmpty()); c.power(false, 403)
    }
    @Test fun powerCancelsChordAndAllPending() {
        val c = configured(); c.down(left, 1, true); c.down(up, 2, true)
        c.up(left, 3, true); c.up(up, 4, true); c.power(true, 100)
        assertTrue(c.advance(1000, true).isEmpty())
    }
    @Test fun thirdKeyAbortsChordUntilRelease() {
        val c = configured(); c.down(left, 1, true); c.down(up, 2, true)
        c.down(down, 3, true); c.up(left, 4, true); c.up(up, 5, true); c.up(down, 6, true)
        assertTrue(c.advance(1000, true).isEmpty())
    }
    @Test fun reconfigureDuringPressRequiresRelease() {
        val c = configured(); c.down(up, 1, true)
        c.configure(settings().copy(toastEnabled = true), 2)
        assertTrue(c.up(up, 3, true).isEmpty()); assertTrue(c.advance(1000, true).isEmpty())
        c.down(up, 1001, true); c.up(up, 1002, true); assertEquals(single, c.advance(1402, true).single().binding)
    }
    @Test fun screenOffAtChordEventOrDispatchSuppressesUnlessAllowed() {
        val c = configured(); c.down(left, 1, false); c.down(up, 2, true); c.up(left, 3, true); c.up(up, 4, true)
        assertTrue(c.advance(404, true).isEmpty())
        c.down(left, 405, true); c.down(up, 406, true); c.up(left, 407, true); c.up(up, 408, true)
        assertTrue(c.advance(808, false).isEmpty())
        val s = settings(); val binding = chordAction.copy(allowScreenOff = true)
        c.configure(s.copy(physicalKeys = s.physicalKeys.copy(chords = s.physicalKeys.chords.copy(leftVolumeUp = binding))), 809)
        c.down(left, 810, false); c.down(up, 811, false); c.up(left, 812, false); c.up(up, 813, false)
        assertEquals(binding, c.advance(1213, false).single().binding)
    }
    @Test fun alreadyCommittedLongDoesNotAlsoFormChord() {
        val c = configured(); c.down(left, 1, true)
        assertEquals(GestureEngine.Gesture.LONG, (c.advance(601, true).single() as PhysicalChordCoordinator.Action.Gesture).value.gesture)
        c.down(up, 602, true); c.up(left, 603, true); c.up(up, 604, true)
        assertTrue(c.advance(1004, true).none { it is PhysicalChordCoordinator.Action.Chord })
    }
    @Test fun chordTakesPriorityOverLongAtSameTimestamp() {
        val c = configured(); c.down(left, 1, true); assertTrue(c.down(up, 601, true).isEmpty())
        c.up(left, 602, true); c.up(up, 603, true)
        assertTrue(c.advance(1003, true).single() is PhysicalChordCoordinator.Action.Chord)
    }
    @Test fun cancelDropsPendingAndStaleRelease() {
        val c = configured(); c.down(left, 1, true); c.cancel(2)
        assertTrue(c.up(left, 3, true).isEmpty()); assertTrue(c.advance(1000, true).isEmpty())
    }
    @Test fun unmatchedUpAndRepeatDownDoNotEmitExtra() {
        val c = configured(); assertTrue(c.up(up, 1, true).isEmpty()); c.down(up, 2, true); c.down(up, 3, true); c.up(up, 4, true)
        assertEquals(1, c.advance(404, true).size)
    }
    @Test fun oldSettingsDisableCancelsAndBlocks() {
        val c = configured(); c.down(up, 1, true); c.up(up, 2, true); c.configure(settings().copy(enabled = false), 3)
        assertTrue(c.advance(999, true).isEmpty())
    }
    @Test fun heldVolumeLongNeverDispatchesWhileHeldAndPowerCancelsIt() {
        val base = settings()
        val longVolume = PhysicalKeyProfile(long = single, longPressMs = 600)
        val c = PhysicalChordCoordinator(400)
        c.configure(base.copy(physicalKeys = base.physicalKeys.copy(volumeUp = longVolume)), 0)
        assertTrue(c.down(up, 1, true).isEmpty())
        assertTrue(c.advance(601, true).isEmpty())
        assertEquals(Long.MAX_VALUE, c.nextDeadline())
        assertTrue(c.advance(5000, true).isEmpty())
        c.power(true, 5001); c.up(up, 5002, true); c.power(false, 5003)
        assertTrue(c.advance(6000, true).isEmpty())
    }
    @Test fun heldVolumeLongWaitsForReleaseAndQuietWindow() {
        val base = settings()
        val c = PhysicalChordCoordinator(400)
        c.configure(base.copy(physicalKeys = base.physicalKeys.copy(
            volumeUp = PhysicalKeyProfile(long = single, longPressMs = 600))), 0)
        c.down(up, 1, true); c.advance(601, true)
        assertTrue(c.up(up, 5000, true).isEmpty())
        assertEquals(5400L, c.nextDeadline())
        assertTrue(c.advance(5399, true).isEmpty())
        assertEquals(GestureEngine.Gesture.LONG,
            (c.advance(5400, true).single() as PhysicalChordCoordinator.Action.Gesture).value.gesture)
    }
    @Test fun volumeRepressRestartsQuietPeriod() {
        val c = configured()
        c.down(up, 1, true); c.up(up, 2, true)
        c.down(up, 300, true)
        assertTrue(c.advance(402, true).isEmpty())
        c.up(up, 500, true)
        assertTrue(c.advance(899, true).isEmpty())
        assertTrue(c.advance(900, true).isNotEmpty())
    }
    @Test fun otherKeyActionIsAlsoDeferredWhileVolumeHeld() {
        val c = PhysicalChordCoordinator(400)
        val base = settings()
        c.configure(base.copy(physicalKeys = base.physicalKeys.copy(chords = PhysicalChordBindings())), 0)
        c.down(up, 1, true); c.down(left, 2, true); c.up(left, 3, true)
        assertTrue(c.advance(5000, true).isEmpty())
        c.power(true, 5001); c.up(up, 5002, true); c.power(false, 5003)
        assertTrue(c.advance(6000, true).isEmpty())
    }

}
