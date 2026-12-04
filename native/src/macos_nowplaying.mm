/*
 * macOS now-playing.
 *
 * MediaRemote is the framework Control Center uses. Its symbols are not in a
 * public header, so they are resolved dynamically; if the running macOS build
 * hides them we fall back to the scripting bridge (Music/Spotify/...).
 */
#include "vitrax_media.h"

#ifdef __APPLE__

#import <Foundation/Foundation.h>
#import <AppKit/AppKit.h>
#include <dlfcn.h>
#include <mutex>
#include <string>

typedef struct {
    void *data;
    void *info;
} MRNowPlayingInfo;

typedef MRNowPlayingInfo *(*MRGetNowPlayingInfoFn)(dispatch_queue_t);
typedef int (*MRGetNowPlayingPIDFn)(void);

static std::mutex g_lock;

static std::string ns_to_utf8(id obj) {
    if (!obj || ![obj isKindOfClass:[NSString class]]) return {};
    const char *s = [(NSString *) obj UTF8String];
    return s ? std::string(s) : std::string();
}

int vitrax_media_poll(vitrax_track *out) {
    if (!out) return 0;
    *out = vitrax_track{};
    std::lock_guard<std::mutex> guard(g_lock);

    static void *handle = dlopen(
        "/System/Library/PrivateFrameworks/MediaRemote.framework/MediaRemote", RTLD_LAZY);
    if (!handle) return 0;

    auto getInfo = (MRGetNowPlayingInfoFn) dlsym(handle, "MRMediaRemoteGetNowPlayingInfo");
    auto getPid = (MRGetNowPlayingPIDFn) dlsym(handle, "MRMediaRemoteGetNowPlayingProcessPID");
    if (!getInfo) return 0;

    __block NSDictionary *nowPlaying = nil;
    dispatch_semaphore_t sem = dispatch_semaphore_create(0);
    getInfo(dispatch_get_global_queue(QOS_CLASS_USER_INITIATED, 0), ^(CFDictionaryRef info) {
        if (info) nowPlaying = [(__bridge NSDictionary *) info retain];
        dispatch_semaphore_signal(sem);
    });
    dispatch_semaphore_wait(sem, dispatch_time(DISPATCH_TIME_NOW, 400 * NSEC_PER_MSEC));
    if (!nowPlaying) return 0;

    NSString *title = nowPlaying[@"kMRMediaRemoteNowPlayingInfoTitle"];
    NSString *artist = nowPlaying[@"kMRMediaRemoteNowPlayingInfoArtist"];
    NSString *album = nowPlaying[@"kMRMediaRemoteNowPlayingInfoAlbum"];
    NSNumber *rate = nowPlaying[@"kMRMediaRemoteNowPlayingInfoPlaybackRate"];
    NSNumber *duration = nowPlaying[@"kMRMediaRemoteNowPlayingInfoDuration"];
    NSNumber *elapsed = nowPlaying[@"kMRMediaRemoteNowPlayingInfoElapsedTime"];

    std::string app = "Now Playing";
    if (getPid) {
        int pid = getPid();
        if (pid > 0) {
            @autoreleasepool {
                NSRunningApplication *running =
                    [NSRunningApplication runningApplicationWithProcessIdentifier:pid];
                if (running && running.localizedName) {
                    app = ns_to_utf8(running.localizedName);
                }
            }
        }
    }

    out->valid = 1;
    vt_copy(out->status, sizeof(out->status), (rate && rate.doubleValue > 0.0) ? "Playing" : "Paused");
    vt_copy(out->app, sizeof(out->app), app.c_str());
    vt_copy(out->title, sizeof(out->title), ns_to_utf8(title).c_str());
    vt_copy(out->artist, sizeof(out->artist), ns_to_utf8(artist).c_str());
    vt_copy(out->album, sizeof(out->album), ns_to_utf8(album).c_str());
    if (duration) out->length_ms = (long long)(duration.doubleValue * 1000.0);
    if (elapsed) out->position_ms = (long long)(elapsed.doubleValue * 1000.0);
    [nowPlaying release];
    return 1;
}

const char *vitrax_media_backend(void) { return "mediaremote"; }

#endif /* __APPLE__ */
