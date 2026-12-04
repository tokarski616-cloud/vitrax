/*
 * Fallback used when a platform backend is not compiled into the build, so
 * every target links with the same symbol set.
 */
#include "vitrax_media.h"

#if !defined(__linux__) && !defined(_WIN32) && !defined(__APPLE__)
int vitrax_media_poll(vitrax_track *out) {
    if (!out) return 0;
    *out = (vitrax_track){0};
    return 0;
}
const char *vitrax_media_backend(void) { return "none"; }
#endif
