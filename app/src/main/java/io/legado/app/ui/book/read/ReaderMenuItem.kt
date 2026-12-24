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
    GetProgress("getProgress", intArrayOf(R.id.menu_get_progress), R.string.get_book_progress, R.drawable.ic_outline_cloud_24),
    CoverProgress("coverProgress", intArrayOf(R.id.menu_cover_progress), R.string.cover_book_progress, R.drawable.ic_update),
    ReverseContent("reverseContent", intArrayOf(R.id.menu_reverse_content), R.string.reverse_content, R.drawable.ic_swap_horiz),
    SimulatedReading(
        "simulatedReading",
        intArrayOf(R.id.menu_simulated_reading),
        R.string.simulated_reading,
        R.drawable.ic_timer_black_24dp
    ),
    Replace(
        "replace",
        intArrayOf(R.id.menu_enable_replace, R.id.menu_manual_replace_rule),
        R.string.replace_rule_title,
        R.drawable.ic_find_replace
    ),
    SameTitleRemoved(
        "sameTitleRemoved",
        intArrayOf(R.id.menu_same_title_removed),
        R.string.same_title_removed,
        R.drawable.ic_description
    ),
    ReSegment("reSegment", intArrayOf(R.id.menu_re_segment), R.string.re_segment, R.drawable.ic_arrange),
    DelRubyTag("delRubyTag", intArrayOf(R.id.menu_del_ruby_tag), R.string.del_ruby_tag, R.drawable.ic_translate),
    DelHTag("delHTag", intArrayOf(R.id.menu_del_h_tag), R.string.del_h_tag, R.drawable.ic_code),
    ImageStyle("imageStyle", intArrayOf(R.id.menu_image_style), R.string.image_style, R.drawable.ic_image),
    ReimportSource("reimportSource", intArrayOf(R.id.menu_reimport_source), R.string.reimport_book_source, R.drawable.ic_exchange),
    UpdateToc("updateToc", intArrayOf(R.id.menu_update_toc), R.string.update_toc, R.drawable.ic_refresh_black_24dp),
    EffectiveReplaces(
        "effectiveReplaces",
        intArrayOf(R.id.menu_effective_replaces),
        R.string.effective_replaces,
        R.drawable.ic_cfg_replace
    ),
    Log("log", intArrayOf(R.id.menu_log), R.string.log, R.drawable.ic_bug_report),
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
