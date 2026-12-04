/*
 * Linux now-playing via MPRIS2 over the session bus (libdbus).
 *
 * No external binaries are spawned: we talk D-Bus directly, so any player
 * that implements org.mpris.MediaPlayer2.Player works (Spotify, VLC, mpv,
 * browsers, Strawberry, mpd, ...).
 */
#include "vitrax_media.h"

#ifdef __linux__

#include <dbus/dbus.h>
#include <pthread.h>
#include <stdio.h>
#include <string.h>

#define MPRIS_PREFIX "org.mpris.MediaPlayer2."
#define CALL_TIMEOUT_MS 350

static pthread_mutex_t g_lock = PTHREAD_MUTEX_INITIALIZER;
static DBusConnection *g_conn = NULL;

static const char *pretty_app(const char *bus_name) {
    const char *id = bus_name + strlen(MPRIS_PREFIX);
    static char out[128];
    size_t n = strlen(id);
    if (n >= sizeof(out)) n = sizeof(out) - 1;
    memcpy(out, id, n);
    out[n] = '\0';
    /* "chromium.instance1234" -> "chromium" */
    char *dot = strchr(out, '.');
    if (dot) *dot = '\0';
    /* capitalise first letter */
    if (out[0] >= 'a' && out[0] <= 'z') out[0] = (char)(out[0] - 32);
    return out;
}

/* Recurse through the variant wrapper(s) and return the string. */
static const char *variant_string(DBusMessageIter *variant, const char **out, int *out_len) {
    DBusMessageIter v;
    dbus_message_iter_recurse(variant, &v);
    if (dbus_message_iter_get_arg_type(&v) != DBUS_TYPE_STRING) return NULL;
    dbus_message_iter_get_basic(&v, out);
    if (out_len) {
        const char *s = *out;
        *out_len = s ? (int) strlen(s) : 0;
    }
    return *out;
}

typedef struct {
    char title[512];
    char artist[512];
    char album[512];
    char art[1024];
    long long length_us;
} meta_t;

static void parse_metadata(DBusMessageIter *variant, meta_t *m) {
    DBusMessageIter arr;
    if (dbus_message_iter_get_arg_type(variant) != DBUS_TYPE_VARIANT) return;
    dbus_message_iter_recurse(variant, &arr);
    if (dbus_message_iter_get_arg_type(&arr) != DBUS_TYPE_ARRAY) return;
    dbus_message_iter_recurse(&arr, &arr);

    while (dbus_message_iter_get_arg_type(&arr) == DBUS_TYPE_DICT_ENTRY) {
        DBusMessageIter entry, key_it, val_it;
        const char *key = NULL;
        dbus_message_iter_recurse(&arr, &entry);
        dbus_message_iter_get_basic(&entry, &key);
        dbus_message_iter_next(&entry);
        if (key && dbus_message_iter_get_arg_type(&entry) == DBUS_TYPE_VARIANT) {
            dbus_message_iter_recurse(&entry, &val_it);
            if (strcmp(key, "xesam:title") == 0 && dbus_message_iter_get_arg_type(&val_it) == DBUS_TYPE_STRING) {
                const char *s = NULL;
                dbus_message_iter_get_basic(&val_it, &s);
                vt_copy(m->title, sizeof(m->title), s);
            } else if (strcmp(key, "xesam:album") == 0 && dbus_message_iter_get_arg_type(&val_it) == DBUS_TYPE_STRING) {
                const char *s = NULL;
                dbus_message_iter_get_basic(&val_it, &s);
                vt_copy(m->album, sizeof(m->album), s);
            } else if (strcmp(key, "mpris:artUrl") == 0 && dbus_message_iter_get_arg_type(&val_it) == DBUS_TYPE_STRING) {
                const char *s = NULL;
                dbus_message_iter_get_basic(&val_it, &s);
                vt_copy(m->art, sizeof(m->art), s);
            } else if (strcmp(key, "mpris:length") == 0 &&
                       (dbus_message_iter_get_arg_type(&val_it) == DBUS_TYPE_INT64 ||
                        dbus_message_iter_get_arg_type(&val_it) == DBUS_TYPE_UINT64)) {
                dbus_uint64_t len = 0;
                dbus_message_iter_get_basic(&val_it, &len);
                m->length_us = (long long) len;
            } else if (strcmp(key, "xesam:artist") == 0 && dbus_message_iter_get_arg_type(&val_it) == DBUS_TYPE_ARRAY) {
                DBusMessageIter arr2;
                dbus_message_iter_recurse(&val_it, &arr2);
                size_t used = 0;
                m->artist[0] = '\0';
                while (dbus_message_iter_get_arg_type(&arr2) == DBUS_TYPE_STRING) {
                    const char *s = NULL;
                    dbus_message_iter_get_basic(&arr2, &s);
                    if (s) {
                        if (used) {
                            if (used + 2 < sizeof(m->artist)) { m->artist[used++] = ','; m->artist[used++] = ' '; }
                        }
                        size_t n = strlen(s);
                        for (size_t i = 0; i < n && used + 1 < sizeof(m->artist); i++)
                            m->artist[used++] = s[i];
                        m->artist[used] = '\0';
                    }
                    dbus_message_iter_next(&arr2);
                }
            }
        }
        dbus_message_iter_next(&arr);
    }
}

/* Fetch a player's properties. Returns 1 when it answered. */
static int poll_player(DBusConnection *conn, const char *bus_name, vitrax_track *out) {
    DBusMessage *msg = dbus_message_new_method_call(
        bus_name, "/org/mpris/MediaPlayer2",
        "org.freedesktop.DBus.Properties", "GetAll");
    if (!msg) return 0;
    dbus_message_append_args(msg, DBUS_TYPE_STRING, &(const char *){ "org.mpris.MediaPlayer2.Player" }, DBUS_TYPE_INVALID);

    DBusError err;
    dbus_error_init(&err);
    DBusMessage *reply = dbus_connection_send_with_reply_and_block(conn, msg, CALL_TIMEOUT_MS, &err);
    dbus_message_unref(msg);
    if (!reply) {
        dbus_error_free(&err);
        return 0;
    }

    meta_t meta = {{0}};
    const char *status = "Stopped";
    DBusMessageIter it;
    if (dbus_message_iter_init(reply, &it) && dbus_message_iter_get_arg_type(&it) == DBUS_TYPE_ARRAY) {
        dbus_message_iter_recurse(&it, &it);
        while (dbus_message_iter_get_arg_type(&it) == DBUS_TYPE_DICT_ENTRY) {
            DBusMessageIter entry, val;
            const char *key = NULL;
            dbus_message_iter_recurse(&it, &entry);
            dbus_message_iter_get_basic(&entry, &key);
            dbus_message_iter_next(&entry);
            if (key && dbus_message_iter_get_arg_type(&entry) == DBUS_TYPE_VARIANT) {
                dbus_message_iter_recurse(&entry, &val);
                if (strcmp(key, "PlaybackStatus") == 0 && dbus_message_iter_get_arg_type(&val) == DBUS_TYPE_STRING) {
                    const char *s = NULL;
                    dbus_message_iter_get_basic(&val, &s);
                    if (s) status = s;
                } else if (strcmp(key, "Metadata") == 0) {
                    parse_metadata(&entry, &meta);
                }
            }
            dbus_message_iter_next(&it);
        }
    }
    dbus_message_unref(reply);

    out->valid = 1;
    vt_copy(out->status, sizeof(out->status), status);
    vt_copy(out->app, sizeof(out->app), pretty_app(bus_name));
    vt_copy(out->title, sizeof(out->title), meta.title);
    vt_copy(out->artist, sizeof(out->artist), meta.artist);
    vt_copy(out->album, sizeof(out->album), meta.album);
    vt_copy(out->art_url, sizeof(out->art_url), meta.art);
    out->length_ms = meta.length_us / 1000;
    out->position_ms = 0;
    return 1;
}

static int poll_position(DBusConnection *conn, const char *bus_name, vitrax_track *out) {
    const char *iface = "org.mpris.MediaPlayer2.Player";
    const char *prop = "Position";
    DBusMessage *msg = dbus_message_new_method_call(
        bus_name, "/org/mpris/MediaPlayer2",
        "org.freedesktop.DBus.Properties", "Get");
    if (!msg) return 0;
    dbus_message_append_args(msg, DBUS_TYPE_STRING, &iface, DBUS_TYPE_STRING, &prop, DBUS_TYPE_INVALID);

    DBusError err;
    dbus_error_init(&err);
    DBusMessage *reply = dbus_connection_send_with_reply_and_block(conn, msg, CALL_TIMEOUT_MS, &err);
    dbus_message_unref(msg);
    if (!reply) { dbus_error_free(&err); return 0; }

    DBusMessageIter it;
    if (dbus_message_iter_init(reply, &it)) {
        if (dbus_message_iter_get_arg_type(&it) == DBUS_TYPE_VARIANT) {
            DBusMessageIter v;
            dbus_message_iter_recurse(&it, &v);
            int type = dbus_message_iter_get_arg_type(&v);
            if (type == DBUS_TYPE_INT64) {
                dbus_int64_t pos = 0;
                dbus_message_iter_get_basic(&v, &pos);
                out->position_ms = (long long) (pos / 1000);
            } else if (type == DBUS_TYPE_UINT64) {
                dbus_uint64_t pos = 0;
                dbus_message_iter_get_basic(&v, &pos);
                out->position_ms = (long long) (pos / 1000);
            }
        }
    }
    dbus_message_unref(reply);
    return 1;
}

static int ensure_connection(void) {
    if (g_conn && dbus_connection_get_is_connected(g_conn)) return 1;
    if (g_conn) { dbus_connection_close(g_conn); dbus_connection_unref(g_conn); g_conn = NULL; }
    DBusError err;
    dbus_error_init(&err);
    g_conn = dbus_bus_get_private(DBUS_BUS_SESSION, &err);
    if (!g_conn) { dbus_error_free(&err); return 0; }
    dbus_connection_set_exit_on_disconnect(g_conn, FALSE);
    return 1;
}

static int pick_and_poll(vitrax_track *out) {
    if (!ensure_connection()) return 0;

    DBusMessage *msg = dbus_message_new_method_call(
        "org.freedesktop.DBus", "/org/freedesktop/DBus", "org.freedesktop.DBus", "ListNames");
    if (!msg) return 0;
    DBusError err;
    dbus_error_init(&err);
    DBusMessage *reply = dbus_connection_send_with_reply_and_block(g_conn, msg, CALL_TIMEOUT_MS, &err);
    dbus_message_unref(msg);
    if (!reply) { dbus_error_free(&err); return 0; }

    char playing[256] = {0};
    char paused[256] = {0};
    DBusMessageIter it;
    if (dbus_message_iter_init(reply, &it) && dbus_message_iter_get_arg_type(&it) == DBUS_TYPE_ARRAY) {
        DBusMessageIter arr;
        dbus_message_iter_recurse(&it, &arr);
        while (dbus_message_iter_get_arg_type(&arr) == DBUS_TYPE_STRING) {
            const char *name = NULL;
            dbus_message_iter_get_basic(&arr, &name);
            if (name && strncmp(name, MPRIS_PREFIX, strlen(MPRIS_PREFIX)) == 0 &&
                name[strlen(MPRIS_PREFIX)] != '\0') {
                vitrax_track probe;
                memset(&probe, 0, sizeof(probe));
                if (poll_player(g_conn, name, &probe)) {
                    if (strcmp(probe.status, "Playing") == 0) {
                        vt_copy(playing, sizeof(playing), name);
                        break;
                    }
                    if (paused[0] == '\0') vt_copy(paused, sizeof(paused), name);
                }
            }
            dbus_message_iter_next(&arr);
        }
    }
    dbus_message_unref(reply);

    const char *chosen = playing[0] ? playing : (paused[0] ? paused : NULL);
    if (!chosen) return 0;
    if (!poll_player(g_conn, chosen, out)) return 0;
    poll_position(g_conn, chosen, out);
    return out->valid;
}

int vitrax_media_poll(vitrax_track *out) {
    if (!out) return 0;
    memset(out, 0, sizeof(*out));
    pthread_mutex_lock(&g_lock);
    int ok = pick_and_poll(out);
    pthread_mutex_unlock(&g_lock);
    return ok;
}

const char *vitrax_media_backend(void) { return "mpris"; }

#endif /* __linux__ */
