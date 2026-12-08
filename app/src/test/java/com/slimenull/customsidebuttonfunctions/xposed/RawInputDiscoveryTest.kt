package com.slimenull.customsidebuttonfunctions.xposed

import org.junit.Assert.*
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File

class RawInputDiscoveryTest {
    @get:Rule val temporary = TemporaryFolder()
    private fun record(name: String, handlers: String) =
        "I: Bus=0019\nN: Name=\"$name\"\nH: Handlers=$handlers\nB: EV=3\n"

    @Test fun resolvesObservedDeviceRegistry() {
        val registry = record("gpio-keys", "event0 oplus_keyevent_notifier") + "\n" +
            record("cs_press", "event4 tt_touch_handle")
        assertEquals("event0", RawInputDiscovery.fromRegistry(registry, "gpio-keys"))
        assertEquals("event4", RawInputDiscovery.fromRegistry(registry, "cs_press"))
    }

    @Test fun requiresExactUniqueName() {
        assertNull(RawInputDiscovery.fromRegistry(record("gpio-keys-extra", "event0"), "gpio-keys"))
        assertNull(RawInputDiscovery.fromRegistry(record("gpio-keys", "event0") + "\n" +
            record("gpio-keys", "event1"), "gpio-keys"))
        assertNull(RawInputDiscovery.fromRegistry("", "gpio-keys"))
    }

    @Test fun rejectsMissingAmbiguousOrMalformedHandlers() {
        for (handlers in listOf("", "mouse0", "event0 event1", "event../0", "event0/../../x")) {
            assertNull(RawInputDiscovery.fromRegistry(record("cs_press", handlers), "cs_press"))
        }
        assertNull(RawInputDiscovery.fromRegistry(record("cs_press", "event0") +
            "H: Handlers=event1\n", "cs_press"))
    }

    @Test fun handlesCrLfAndDynamicEventNumbers() {
        val registry = (record("other", "event0") + "\n" + record("cs_press", "event23"))
            .replace("\n", "\r\n")
        assertEquals("event23", RawInputDiscovery.fromRegistry(registry, "cs_press"))
    }

    @Test fun fallsBackWhenSysfsEnumerationIsUnavailable() {
        val registry = temporary.newFile("devices").apply { writeText(record("cs_press", "event4")) }
        val result = RawInputDiscovery.resolve("cs_press", File(temporary.root, "missing"), registry)
        assertEquals("event4", result.event)
        assertTrue(result.detail.contains("entries=unavailable"))
    }

    @Test fun fallsBackWhenDeviceNamesCannotBeRead() {
        val sysfs = temporary.newFolder("input")
        File(sysfs, "event0").mkdir()
        val registry = temporary.newFile("devices").apply { writeText(record("gpio-keys", "event0")) }
        val result = RawInputDiscovery.resolve("gpio-keys", sysfs, registry)
        assertEquals("event0", result.event)
        assertTrue(result.detail.contains("FileNotFoundException"))
    }

    @Test fun rejectsAmbiguousSysfsEvenWhenRegistryHasOneMatch() {
        val sysfs = temporary.newFolder("input")
        for (event in listOf("event0", "event4")) {
            File(sysfs, "$event/device").mkdirs()
            File(sysfs, "$event/device/name").writeText("cs_press\n")
        }
        val registry = temporary.newFile("devices").apply { writeText(record("cs_press", "event4")) }
        assertNull(RawInputDiscovery.resolve("cs_press", sysfs, registry).event)
    }

    @Test fun readableSysfsNeedsNoRegistryAndTotalFailureKeepsReason() {
        val sysfs = temporary.newFolder("input")
        File(sysfs, "event9/device").mkdirs()
        File(sysfs, "event9/device/name").writeText("cs_press\n")
        val missing = File(temporary.root, "missing")
        assertEquals("event9", RawInputDiscovery.resolve("cs_press", sysfs, missing).event)
        val result = RawInputDiscovery.resolve("gpio-keys", missing, missing)
        assertNull(result.event)
        assertTrue(result.detail.contains("FileNotFoundException"))
    }
}
