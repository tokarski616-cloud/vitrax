package dev.vitrax.media;

/**
 * Mirrors {@code vitrax_track} in native/include/vitrax_media.h.
 * Field order and types are the JNI contract — do not reorder.
 */
public final class NativeTrack {
    public int valid;
    public String status = "";
    public String app = "";
    public String title = "";
    public String artist = "";
    public String album = "";
    public String artUrl = "";
    public long positionMs;
    public long lengthMs;
}
