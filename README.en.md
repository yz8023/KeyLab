# KeyLab — experimental handover

Version 0.7.1 is an **unfinished, device-unverified experimental integration**, not a finished release. Custom camera zoom is not wired; four-key gestures, combinations and floating-window behavior are not device-validated. Experimental switches default to off. See [项目接手说明.md](项目接手说明.md) and [实验版本说明.md](实验版本说明.md) for the detailed Chinese handover and risks. The public repository does not contain release signing secrets, private logs or vendor decompilations.

App ID: `com.arena.sidekeylab`. Build with JDK 21, Gradle 9.3.1 and Android API 37 using `./gradlew :app:testDebugUnitTest` and `./gradlew :app:assembleRelease`; pure JVM checks: `bash tests/run-pure-tests.sh`.
