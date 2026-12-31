// SPDX-License-Identifier: GPL-3.0-only
/*
 * GTK 3 input method module: opens the Voice Keyboard when the user clicks into a text box of a Linux program in Termux:X11,
 * and closes it when they click outside.
 * It works in every GTK 3 program and in Chromium based ones (Brave, Electron). Typing itself is left to GTK's own simple context.
 *
 * GTK tells an input method when a text box gets or loses the focus. That alone is not enough: programs also focus text boxes
 * by themselves, and a second click into the same box changes nothing. So clicks are watched too: some time after each one,
 * the keyboard opens if a text box has the focus and the click was on text, and closes if the click took the focus away from
 * a text box. GTK does not tell where the text box is, but the mouse pointer does: it has the shape of an "I" there. A click
 * on "New chat", after which the page focuses its text box by itself, therefore does not open the keyboard.
 *
 * Every program runs its own copy of this. The one with the focused text box owns the X selection FOCUS_SELECTION, so that a
 * program that loses the focus to a text box of another program does not close the keyboard.
 */
#include <gtk/gtk.h>
#include <gtk/gtkimmodule.h>
#include <X11/extensions/XInput2.h>
#include <X11/extensions/Xfixes.h>
#include <stdlib.h>

#define ID "voicekeyboard"
#define SETTLE_MS 250     // after a click, until the program has moved the focus
#define POINTER_MS 100    // until the program has given the pointer its shape, if it was moved right before the click
#define POINTER_PX 8      // moved less than this, the pointer is still where the click was
#define HIDE_MS 500       // closing waits longer, so that a text box of another program can take the focus first
#define SLOW_APP_MS 1000  // a focus that comes this long after a click still belongs to it
#define FOCUS_SELECTION "_VOICEKEYBOARD_FOCUS"
#ifndef COMMAND
// am from Termux does the same, but takes over a second
#define COMMAND(action) "/system/bin/cmd", "activity", "broadcast", "--user", "0", "-a", "dev.voicekeyboard." action, "-p", "dev.voicekeyboard"
#endif

typedef GtkIMContextSimple Context;
typedef GtkIMContextSimpleClass ContextClass;
static GType context_type;
static gpointer parent_class;

static GtkIMContext *focused;  // the text box with the focus, if it is in this program
static gboolean was_focused;   // this program had a text box with the focus before the last click
static gint64 clicked_at;      // when the last click ended, 0 while the button is down
static gboolean opened;        // the keyboard was already asked for because of the last click
static gboolean on_text;       // the last click was made with the text pointer
static int click_x, click_y;

static Display *display;  // a connection of our own, as the program must not see our events
static Window marker;     // owns FOCUS_SELECTION
static Atom selection;

static void run(char **command) {
    char **env = g_get_environ();
    env = g_environ_unsetenv(env, "LD_LIBRARY_PATH");  // Linux libraries, which Android's programs cannot load
    env = g_environ_unsetenv(env, "LD_PRELOAD");
    GError *error = NULL;
    if (!g_spawn_async(NULL, command, env, G_SPAWN_STDOUT_TO_DEV_NULL | G_SPAWN_STDERR_TO_DEV_NULL, NULL, NULL, NULL, &error)) {
        g_warning("voicekeyboard: %s", error->message);
        g_error_free(error);
    }
    g_strfreev(env);
}

static void show_keyboard(void) {
    char *command[] = {COMMAND("SHOW_IN_X11"), NULL};
    run(command);
    opened = TRUE;
}

static void hide_keyboard(void) {
    char *command[] = {COMMAND("HIDE_IN_X11"), NULL};
    run(command);
}

static gint64 since_click(void) { return (g_get_monotonic_time() - clicked_at) / 1000; }

// Whether the pointer looks like an "I": much higher than wide, with the hot spot in the middle. Its name is not always known.
static gboolean is_text_pointer(void) {
    XFixesCursorImage *image = XFixesGetCursorImage(display);
    if (!image) return FALSE;
    int left = image->width, right = -1, top = image->height, bottom = -1;
    for (int y = 0; y < image->height; y++) for (int x = 0; x < image->width; x++) {
        if ((image->pixels[y * image->width + x] >> 24 & 0xff) < 128) continue;
        left = MIN(left, x);
        right = MAX(right, x);
        top = MIN(top, y);
        bottom = MAX(bottom, y);
    }
    int width = right - left + 1, height = bottom - top + 1, x = image->xhot - left, y = image->yhot - top;
    XFree(image);
    return right >= 0 && width * 5 <= height * 3 && x * 4 >= width && x * 4 <= width * 3 && y * 4 >= height && y * 4 <= height * 3;
}

static void get_pointer(int *x, int *y) {
    Window root, child;
    int in_window_x, in_window_y;
    unsigned int buttons;
    XQueryPointer(display, DefaultRootWindow(display), &root, &child, x, y, &in_window_x, &in_window_y, &buttons);
}

static gboolean look_at_pointer_again(gpointer unused) {
    int x, y;
    get_pointer(&x, &y);
    if (clicked_at && !on_text && abs(x - click_x) < POINTER_PX && abs(y - click_y) < POINTER_PX) on_text = is_text_pointer();
    return G_SOURCE_REMOVE;
}

static gboolean settled(gpointer unused) {
    if (!clicked_at) return G_SOURCE_REMOVE;  // the next click has begun and brings its own call
    if (focused) {
        if (!opened && on_text) show_keyboard();
    } else if (was_focused) {
        if (since_click() < HIDE_MS) {
            g_timeout_add(HIDE_MS - since_click() + 1, settled, NULL);
            return G_SOURCE_REMOVE;
        }
        was_focused = FALSE;
        if (display && XGetSelectionOwner(display, selection) == None) hide_keyboard();
    }
    return G_SOURCE_REMOVE;
}

static gboolean on_x_event(GIOChannel *channel, GIOCondition condition, gpointer data) {
    while (XPending(display)) {
        XEvent event;
        XNextEvent(display, &event);
        if (event.type != GenericEvent || !XGetEventData(display, &event.xcookie)) continue;
        if (event.xcookie.evtype == XI_RawButtonPress) {
            clicked_at = 0;
            opened = FALSE;
        } else if (((XIRawEvent *) event.xcookie.data)->detail == 1) {
            clicked_at = g_get_monotonic_time();
            get_pointer(&click_x, &click_y);
            on_text = is_text_pointer();
            g_timeout_add(POINTER_MS, look_at_pointer_again, NULL);
            g_timeout_add(SETTLE_MS, settled, NULL);
        }
        XFreeEventData(display, &event.xcookie);
    }
    return G_SOURCE_CONTINUE;
}

static void watch_clicks(void) {
    static gboolean started;
    if (started) return;
    started = TRUE;
    display = XOpenDisplay(NULL);
    if (!display) return;
    int opcode, event, error, major = 2, minor = 2;  // from 2.1 on, clicks are reported even while a program grabs the mouse
    if (!XQueryExtension(display, "XInputExtension", &opcode, &event, &error) || XIQueryVersion(display, &major, &minor) != Success
            || !XFixesQueryExtension(display, &event, &error) || !XFixesQueryVersion(display, &major, &minor)) {
        XCloseDisplay(display);
        display = NULL;
        return;
    }
    unsigned char bits[XIMaskLen(XI_LASTEVENT)] = {0};
    XISetMask(bits, XI_RawButtonPress);
    XISetMask(bits, XI_RawButtonRelease);
    XIEventMask mask = {XIAllMasterDevices, sizeof bits, bits};
    XISelectEvents(display, DefaultRootWindow(display), &mask, 1);
    selection = XInternAtom(display, FOCUS_SELECTION, False);
    marker = XCreateSimpleWindow(display, DefaultRootWindow(display), -1, -1, 1, 1, 0, 0, 0);
    XFlush(display);
    GIOChannel *channel = g_io_channel_unix_new(ConnectionNumber(display));
    g_io_add_watch(channel, G_IO_IN, on_x_event, NULL);
    g_io_channel_unref(channel);
}

static void set_focused(GtkIMContext *context) {
    focused = context;
    if (!display) return;
    if (context) {
        XSetSelectionOwner(display, selection, marker, CurrentTime);
    } else {
        XGrabServer(display);  // or another program could take the selection between the two steps, and lose it again
        if (XGetSelectionOwner(display, selection) == marker) XSetSelectionOwner(display, selection, None, CurrentTime);
        XUngrabServer(display);
    }
    XFlush(display);
    // a busy program moves the focus only after settled() has looked
    if (clicked_at && since_click() >= SETTLE_MS && since_click() < SLOW_APP_MS) g_timeout_add(SETTLE_MS / 2, settled, NULL);
}

static void focus_in(GtkIMContext *context) {
    was_focused = TRUE;
    set_focused(context);
    void (*parent)(GtkIMContext *) = GTK_IM_CONTEXT_CLASS(parent_class)->focus_in;
    if (parent) parent(context);  // empty in GTK 3.24
}

static void focus_out(GtkIMContext *context) {
    if (focused == context) set_focused(NULL);
    void (*parent)(GtkIMContext *) = GTK_IM_CONTEXT_CLASS(parent_class)->focus_out;
    if (parent) parent(context);  // empty in GTK 3.24
}

static void finalize(GObject *object) {
    if (focused == (GtkIMContext *) object) set_focused(NULL);
    G_OBJECT_CLASS(parent_class)->finalize(object);
}

static void class_init(gpointer class, gpointer data) {
    parent_class = g_type_class_peek_parent(class);
    GTK_IM_CONTEXT_CLASS(class)->focus_in = focus_in;
    GTK_IM_CONTEXT_CLASS(class)->focus_out = focus_out;
    G_OBJECT_CLASS(class)->finalize = finalize;
}

static const GtkIMContextInfo info = {ID, "Voice Keyboard (Termux:X11)", "gtk30", "", ""};
static const GtkIMContextInfo *infos[] = {&info};

G_MODULE_EXPORT void im_module_init(GTypeModule *module) {
    const GTypeInfo type = {sizeof(ContextClass), NULL, NULL, class_init, NULL, NULL, sizeof(Context), 0, NULL, NULL};
    context_type = g_type_module_register_type(module, GTK_TYPE_IM_CONTEXT_SIMPLE, "VoiceKeyboardContext", &type, 0);
    g_type_module_use(module);  // the click watcher must not be unloaded
}

G_MODULE_EXPORT void im_module_exit(void) {}

G_MODULE_EXPORT void im_module_list(const GtkIMContextInfo ***contexts, guint *count) {
    *contexts = infos;
    *count = G_N_ELEMENTS(infos);
}

G_MODULE_EXPORT GtkIMContext *im_module_create(const gchar *id) {
    if (g_strcmp0(id, ID)) return NULL;
    watch_clicks();
    return g_object_new(context_type, NULL);
}
