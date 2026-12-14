package android.util;

/** Stand-in for Android's logger, so the print logic compiles off-device. */
public final class Log {
    public static int e(String tag, String message, Throwable error) {
        return 0;
    }
}
