/*
 * Windows now-playing via WinRT GlobalSystemMediaTransportControlsSessionManager.
 * This is the same source the Windows media flyout uses, so "whatever is
 * playing" is reported regardless of the app (Spotify, browsers, Groove, ...).
 *
 * Built with C++/WinRT; include paths come from the Windows SDK + NuGet
 * Microsoft.Windows.CppWinRT package (see native/README.md).
 */
#include "vitrax_media.h"

#ifdef _WIN32

#include <winrt/Windows.Foundation.h>
#include <winrt/Windows.Media.Control.h>
#include <winrt/Windows.Storage.Streams.h>
#include <mutex>
#include <string>

using namespace winrt;
using namespace Windows::Media::Control;

static std::mutex g_lock;

static std::string narrow(const std::wstring &w) {
    if (w.empty()) return {};
    int need = WideCharToMultiByte(CP_UTF8, 0, w.c_str(), (int) w.size(), nullptr, 0, nullptr, nullptr);
    std::string out((size_t) need, '\0');
    WideCharToMultiByte(CP_UTF8, 0, w.c_str(), (int) w.size(), out.data(), need, nullptr, nullptr);
    return out;
}

static std::string hstring_to_utf8(hstring const &h) {
    return narrow(std::wstring(h.c_str()));
}

static bool ensure_apartment() {
    try {
        if (!winrt::Windows::Foundation::Metadata::ApiInformation::IsApiContractPresent(
                L"Windows.Foundation.UniversalApiContract", 4)) {
            return false;
        }
        // Java attaches its own threads; initialise MTA once per thread.
        static thread_local bool ready = false;
        if (!ready) {
            winrt::init_apartment(winrt::apartment_type::multi_threaded);
            ready = true;
        }
        return true;
    } catch (...) {
        return false;
    }
}

int vitrax_media_poll(vitrax_track *out) {
    if (!out) return 0;
    *out = vitrax_track{};
    std::lock_guard<std::mutex> guard(g_lock);
    if (!ensure_apartment()) return 0;

    try {
        auto manager = GlobalSystemMediaTransportControlsSessionManager::RequestAsync().get();
        auto session = manager.GetCurrentSession();
        if (!session) return 0;

        auto props = session.TryGetMediaPropertiesAsync().get();
        auto info = session.GetPlaybackInfo();
        auto timeline = session.GetTimelineProperties();

        const char *status = "Stopped";
        switch (info.PlaybackStatus()) {
            case GlobalSystemMediaTransportControlsSessionPlaybackStatus::Playing: status = "Playing"; break;
            case GlobalSystemMediaTransportControlsSessionPlaybackStatus::Paused:  status = "Paused";  break;
            default: status = "Stopped"; break;
        }

        auto app = session.SourceAppUserModelId();
        std::string app_id = hstring_to_utf8(app);

        out->valid = 1;
        vt_copy(out->status, sizeof(out->status), status);
        vt_copy(out->app, sizeof(out->app), app_id.c_str());
        vt_copy(out->title, sizeof(out->title), hstring_to_utf8(props.Title()).c_str());
        vt_copy(out->artist, sizeof(out->artist), hstring_to_utf8(props.Artist()).c_str());
        vt_copy(out->album, sizeof(out->album), hstring_to_utf8(props.AlbumTitle()).c_str());
        out->position_ms = timeline.Position().count() / 10000;
        out->length_ms = timeline.EndTime().count() / 10000;
        return 1;
    } catch (...) {
        return 0;
    }
}

const char *vitrax_media_backend(void) { return "smtc"; }

#endif /* _WIN32 */
