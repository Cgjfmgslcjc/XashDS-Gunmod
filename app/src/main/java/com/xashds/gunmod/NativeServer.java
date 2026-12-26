package com.xashds.gunmod;

/**
 * JNI boundary for the dedicated engine.
 *
 * The engine library is loaded dynamically because it is a separately built
 * Xash3D Dedicated target. It must export Host_Main, Host_RequestQuit and
 * Host_ResetQuit. The regular client library is never loaded here.
 */
final class NativeServer {
    static {
        System.loadLibrary("xashds_jni");
    }

    private NativeServer() {
    }

    static native boolean nativeStart(
            String engineLibraryPath,
            String workingDirectory,
            String baseDirectory,
            String[] arguments);

    static native void nativeStop();

    static native boolean nativeIsRunning();

    static native int nativeGetExitCode();
}
