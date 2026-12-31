// SPDX-License-Identifier: GPL-3.0-only
// A window with two text boxes and an area without text, for test.sh. The argument is its place from the left;
// without one it is a normal window, for a screen with a window manager.
#include <gtk/gtk.h>
#include <stdlib.h>

static gboolean clear_focus(GtkWidget *area, GdkEvent *event, gpointer window) {
    gtk_window_set_focus(GTK_WINDOW(window), NULL);
    return FALSE;
}

static gboolean focus_first(gpointer entry) {
    gtk_widget_grab_focus(entry);
    return G_SOURCE_REMOVE;
}

// Like "New chat": the text box loses the focus, and the new page gives it back by itself.
static void new_page(GtkWidget *button, gpointer entry) {
    gtk_window_set_focus(GTK_WINDOW(gtk_widget_get_toplevel(button)), NULL);
    g_timeout_add(400, focus_first, entry);
}

static void print_text(GtkWidget *entry, gpointer unused) { g_print("text: %s\n", gtk_entry_get_text(GTK_ENTRY(entry))); }

int main(int argc, char **argv) {
    gtk_init(&argc, &argv);
    GtkWidget *window = gtk_window_new(argc > 1 ? GTK_WINDOW_POPUP : GTK_WINDOW_TOPLEVEL), *box = gtk_box_new(GTK_ORIENTATION_VERTICAL, 0);
    GtkWidget *area = gtk_event_box_new(), *entry = gtk_entry_new(), *button = gtk_button_new_with_label("New page");
    gtk_window_set_default_size(GTK_WINDOW(window), 400, 400);
    if (argc > 1) gtk_window_move(GTK_WINDOW(window), atoi(argv[1]), 0);
    gtk_box_pack_start(GTK_BOX(box), entry, TRUE, TRUE, 0);            // y 0-100, focused from the start
    gtk_box_pack_start(GTK_BOX(box), gtk_entry_new(), TRUE, TRUE, 0);  // y 100-200
    gtk_container_add(GTK_CONTAINER(area), gtk_label_new("no text box here"));
    g_signal_connect(area, "button-press-event", G_CALLBACK(clear_focus), window);  // as web pages do
    gtk_box_pack_start(GTK_BOX(box), area, TRUE, TRUE, 0);             // y 200-300
    g_signal_connect(entry, "changed", G_CALLBACK(print_text), NULL);
    g_signal_connect(button, "clicked", G_CALLBACK(new_page), entry);
    gtk_box_pack_start(GTK_BOX(box), button, TRUE, TRUE, 0);           // y 300-400
    gtk_container_add(GTK_CONTAINER(window), box);
    gtk_widget_show_all(window);
    gtk_main();
}
