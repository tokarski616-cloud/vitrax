#ifndef VITRAX_MEDIA_H
#define VITRAX_MEDIA_H

#include <stddef.h>

#ifdef _WIN32
#  define VT_EXPORT __declspec(dllexport)
#else
#  define VT_EXPORT __attribute__((visibility("default")))
#endif

/*
 * One now-playing snapshot. Empty strings (not NULL) when unknown.
 * This struct is the only shared contract between the three platform
 * backends, so the Java side has a single code path.
 */
typedef struct vitrax_track {
    int      valid;          /* 1 when a media session was found            */
    char     status[16];     /* "Playing" | "Paused" | "Stopped"            */
    char     app[128];       /* human readable player name                  */
    char     title[512];
    char     artist[512];
    char     album[512];
    char     art_url[1024];  /* may be empty                                */
    long long position_ms;
    long long length_ms;
} vitrax_track;

/* Fill `out`. Returns 1 when a session was found, 0 otherwise. */
VT_EXPORT int vitrax_media_poll(vitrax_track *out);

/* "mpris" | "smtc" | "mediaremote" | "none" */
VT_EXPORT const char *vitrax_media_backend(void);

/* Copy helper used by every backend; UTF-8, always NUL terminated. */
static inline void vt_copy(char *dst, size_t cap, const char *src) {
    if (!dst || cap == 0) return;
    if (!src) { dst[0] = '\0'; return; }
    size_t i = 0;
    for (; src[i] && i + 1 < cap; i++) dst[i] = src[i];
    dst[i] = '\0';
}

#endif
