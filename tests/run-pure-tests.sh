#!/bin/sh
# Standalone host JVM regressions. Does not compile Android code or test a Hook.
set -eu
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT HUP INT TERM
cd "$ROOT"
# The current Java production files are Android-free; use the Android build for Kotlin.
find app/src/main -name '*.java' > "$TMP/sources"
find tests -maxdepth 1 -name '*.java' >> "$TMP/sources"
javac -encoding UTF-8 -d "$TMP" @"$TMP/sources"
for test in GestureEngineTest MultiKeyGestureEngineTest LegacySideEventGateTest VolumeKeyPairFilterTest PowerSafetyFenceTest VolumeStatusLogTest ActionRouteStatusLogTest SystemActionBridgeTest TaskWindowGuardTest TaskWindowSwapGuardTest TaskWindowRequestMethodTest InputEventTimeTest FloatingWindowBoundsTest ScreenOffPolicyTest SettingsSyncPolicyTest GuidedLogParserTest AutoKeyAnalyzerTest KeyPairAuditTest RawKeyPairAnalyzerTest CameraAxisEvidenceGateTest CameraNativeInputPolicyTest CameraSlidePulseTrackerTest CameraSlideActionGateTest CameraRawSlideGateTest PinchZoomPlannerTest PinchSequenceTest TargetedPinchDispatcherTest CameraSessionLeaseTest CameraZoomSessionRunnerTest KeySafetyPolicyTest com.slimenull.customsidebuttonfunctions.ShellExecutionRouterTest com.slimenull.customsidebuttonfunctions.ShellProcessCaptureTest; do
    java -cp "$TMP" "$test"
done
