package com.wasimaster.wmkeyboard.core.settings

/**
 * One of the user's named clipboards / folders (#1542): a place of its own for
 * saved clips, beside the main clipboard every copy lands in. [id] is what a
 * clip's `shelf` names, so a rename never touches the clips; [name] is what the
 * panel's switcher shows; [pinned] keeps the folder at the top of the list.
 */
data class NamedClipboard(val id: String, val name: String, val pinned: Boolean = false)

/** Most named clipboards one may have; the switcher is a menu, not a list to scroll for long. */
const val NAMED_CLIPBOARDS_MAX = 30

/** Longest name a clipboard may have. */
const val NAMED_CLIPBOARD_NAME_MAX = 40

/** [list] as stored: one clipboard a line, its id, a tab, its name, optional tab+1 when pinned. */
internal fun encodeNamedClipboards(list: List<NamedClipboard>): String =
    list.filter { it.id.isNotBlank() }
        .distinctBy { it.id }
        .joinToString("\n") {
            val base = "${it.id}\t${cleanClipboardName(it.name)}"
            if (it.pinned) "$base\t1" else base
        }

/** What [encodeNamedClipboards] wrote, lines that are not one dropped. */
internal fun decodeNamedClipboards(raw: String): List<NamedClipboard> =
    raw.split('\n').mapNotNull { line ->
        val parts = line.split('\t', limit = 3)
        if (parts.size < 2) return@mapNotNull null
        val id = parts[0].trim()
        val name = cleanClipboardName(parts[1])
        val pinned = parts.getOrNull(2)?.trim() == "1"
        if (id.isEmpty() || name.isEmpty()) null else NamedClipboard(id, name, pinned)
    }.distinctBy { it.id }.take(NAMED_CLIPBOARDS_MAX)

/** A name as kept: one line, no tabs, trimmed and cut to [NAMED_CLIPBOARD_NAME_MAX]. */
fun cleanClipboardName(name: String): String =
    name.replace('\n', ' ').replace('\t', ' ').trim().take(NAMED_CLIPBOARD_NAME_MAX).trim()

/** A new clipboard's id: short, and never "" (the main clipboard's). */
internal fun newClipboardId(taken: Collection<String>): String {
    while (true) {
        val id = "c" + java.util.UUID.randomUUID().toString().replace("-", "").take(10)
        if (id !in taken) return id
    }
}
