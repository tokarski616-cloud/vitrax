/*
 * JNI glue. Names must match the Java classes exactly:
 *   dev.vitrax.media.NativeMedia
 */
#include "vitrax_media.h"
#include <jni.h>

static jstring to_jstring(JNIEnv *env, const char *s) {
    return (*env)->NewStringUTF(env, s ? s : "");
}

static void read_string(JNIEnv *env, jobject obj, const char *field, const char *value) {
    jclass cls = (*env)->GetObjectClass(env, obj);
    jfieldID id = (*env)->GetFieldID(env, cls, field, "Ljava/lang/String;");
    if (id) {
        jstring s = to_jstring(env, value);
        (*env)->SetObjectField(env, obj, id, s);
        (*env)->DeleteLocalRef(env, s);
    }
}

static void read_long(JNIEnv *env, jobject obj, const char *field, jlong value) {
    jclass cls = (*env)->GetObjectClass(env, obj);
    jfieldID id = (*env)->GetFieldID(env, cls, field, "J");
    if (id) (*env)->SetLongField(env, obj, id, value);
}

static void read_int(JNIEnv *env, jobject obj, const char *field, jint value) {
    jclass cls = (*env)->GetObjectClass(env, obj);
    jfieldID id = (*env)->GetFieldID(env, cls, field, "I");
    if (id) (*env)->SetIntField(env, obj, id, value);
}

JNIEXPORT jint JNICALL
Java_dev_vitrax_media_NativeMedia_nativePoll(JNIEnv *env, jclass cls, jobject out) {
    (void) cls;
    if (!out) return 0;

    vitrax_track track;
    int ok = vitrax_media_poll(&track);

    read_int(env, out, "valid", track.valid ? 1 : 0);
    read_string(env, out, "status", track.status);
    read_string(env, out, "app", track.app);
    read_string(env, out, "title", track.title);
    read_string(env, out, "artist", track.artist);
    read_string(env, out, "album", track.album);
    read_string(env, out, "artUrl", track.art_url);
    read_long(env, out, "positionMs", (jlong) track.position_ms);
    read_long(env, out, "lengthMs", (jlong) track.length_ms);
    return ok ? 1 : 0;
}

JNIEXPORT jstring JNICALL
Java_dev_vitrax_media_NativeMedia_nativeBackend(JNIEnv *env, jclass cls) {
    (void) cls;
    return to_jstring(env, vitrax_media_backend());
}
