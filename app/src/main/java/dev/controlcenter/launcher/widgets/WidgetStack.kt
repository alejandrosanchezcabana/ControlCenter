package dev.controlcenter.launcher.widgets

/** The widget stacks the launcher hosts. The id is also the storage key. */
enum class WidgetStack(val id: String) {
    /** Compact stack under the clock on the Main page. */
    Main("main"),

    /** Full-height stack on the Widgets page. */
    Page("page"),
}
