package dev.vitrax.media;

/** Thin JNI surface. All platform logic lives in C/C++/ObjC. */
public final class NativeMedia {
    private NativeMedia() {}

    public static native int nativePoll(NativeTrack out);
    public static native String nativeBackend();
}
