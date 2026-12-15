package cn.ppps.forwarder.utils

/**
 * Left drawer contents for the simple and the expert UI.
 *
 * Every adapter row has a slot here, spaces included. The old code kept a separate list of the
 * clickable ids only, so rows after a space (rows 5 and up in expert mode) ran the action of an
 * earlier row: "Simple mode" did nothing and "About" switched the mode instead.
 */
object DrawerMenu {
    const val NONE = -1

    const val LOGS = 0
    const val RULES = 1
    const val SENDERS = 2
    const val SETTINGS = 3
    const val TASKS = 5 //4 is a space row
    const val SERVER = 6
    const val CLIENT = 7
    const val FRPC = 8
    const val APPS = 9
    const val HELP = 11 //10 is a space row
    const val ABOUT = 12
    const val MODE = 13
    const val LANGUAGE = 14

    /** Action of every drawer row, top to bottom. */
    fun layout(simpleMode: Boolean): List<Int> = if (simpleMode) {
        listOf(MODE, NONE, HELP, ABOUT, LANGUAGE)
    } else {
        listOf(
            LOGS, RULES, SENDERS, SETTINGS, NONE, TASKS, SERVER, CLIENT, FRPC, APPS,
            NONE, HELP, ABOUT, NONE, MODE, LANGUAGE,
        )
    }

    /** Action at an adapter position; [NONE] for space rows and positions outside the drawer. */
    fun actionAt(simpleMode: Boolean, position: Int): Int =
        layout(simpleMode).getOrNull(position) ?: NONE
}
