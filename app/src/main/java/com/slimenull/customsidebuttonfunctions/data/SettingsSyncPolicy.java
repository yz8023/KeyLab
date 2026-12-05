package com.slimenull.customsidebuttonfunctions.data;

/** Conservative decisions only; storage, locking, and remote I/O are the caller's responsibility. */
public final class SettingsSyncPolicy {
    public enum RemoteRead { VALID, ABSENT, INVALID_OR_UNAVAILABLE }
    private SettingsSyncPolicy() {}
    public static boolean shouldPublishLocal(boolean hasPersistedLocal, boolean serviceAvailable, boolean localWriteFailed) {
        return hasPersistedLocal && serviceAvailable && !localWriteFailed;
    }
    public static boolean shouldTryLegacy(RemoteRead remote) {
        return remote == RemoteRead.ABSENT;
    }
}
