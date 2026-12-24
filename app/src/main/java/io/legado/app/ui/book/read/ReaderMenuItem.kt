package io.legado.app.ui.book.read

import android.content.Context
import android.view.Menu
import android.view.MenuItem
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.help.ReaderMenuConfig
import io.legado.app.utils.getPrefString
import io.legado.app.utils.putPrefString

/**
 * Stable logical actions exposed by the reader overflow menu.
 * 图标同时用于阅读页底部「更多」网格面板。
 *
 * 已从面板拿掉的冷门/调试项（getProgress、coverProgress、simulatedReading、
 * sameTitleRemoved、reSegment、reimportSource、effectiveReplaces、log）
 * 不再列入枚举，对应菜单项在 book_read.xml 中保持隐藏，处理器代码保留。
 */
enum class ReaderMenuItem(
    val key: String,
    private val menuIds: IntArray,
    val titleRes: Int,
    val iconRes: Int
) {
    Bookmark("bookmark", intArrayOf(R.id.menu_add_bookmark), R.string.bookmark_add, R.drawable.ic_bookmark),
    HighlightRule("highlightRule", intArrayOf(R.id.menu_highlight_rule), R.string.highlight_rule, R.drawable.ic_star_border),
    EditContent("editContent", intArrayOf(R.id.menu_edit_content), R.string.edit_content, R.drawable.ic_edit),
    PageAnim("pageAnim", intArrayOf(R.id.menu_page_anim), R.string.book_page_anim, R.drawable.ic_auto_page),
    ReverseContent("reverseContent", intArrayOf(R.id.menu_reverse_content), R.string.reverse_content, R.drawable.ic_swap_horiz),
    Replace(
        "replace",
        intArrayOf(R.id.menu_enable_replace, R.id.menu_manual_replace_rule),
        R.string.replace_rule_title,
        R.drawable.ic_find_replace
    ),
    DelRubyTag("delRubyTag", intArrayOf(R.id.menu_del_ruby_tag), R.string.del_ruby_tag, R.drawable.ic_translate),
    DelHTag("delHTag", intArrayOf(R.id.menu_del_h_tag), R.string.del_h_tag, R.drawable.ic_code),
    ImageStyle("imageStyle", intArrayOf(R.id.menu_image_style), R.string.image_style, R.drawable.ic_image),
    UpdateToc("updateToc", intArrayOf(R.id.menu_update_toc), R.string.update_toc, R.drawable.ic_refresh_black_24dp),
    Help("help", intArrayOf(R.id.menu_help), R.string.help, R.drawable.ic_help);

    fun findVisible(menu: Menu): MenuItem? {
        return menuIds.asSequence()
            .mapNotNull { id -> menu.findItem(id) }
            .firstOrNull(MenuItem::isVisible)
    }

    companion object {
        val byKey: Map<String, ReaderMenuItem> = entries.associateBy { it.key }

        fun ofVisibleItem(menu: Menu, itemId: Int): ReaderMenuItem? {
            return entries.firstOrNull { entry -> entry.findVisible(menu)?.itemId == itemId }
        }
    }
}

fun loadReaderMenuConfig(context: Context): ReaderMenuConfig {
    val json = context.getPrefString(PreferKey.readerMenuConfig)
    if (json.isNullOrBlank()) {
        val config = ReaderMenuConfig.default()
        saveReaderMenuConfig(context, config)
        return config
    }
    return ReaderMenuConfig.fromJson(json).normalized()
}

fun saveReaderMenuConfig(context: Context, config: ReaderMenuConfig) {
    context.putPrefString(
        PreferKey.readerMenuConfig,
        config.normalized().toJson()
    )
}
