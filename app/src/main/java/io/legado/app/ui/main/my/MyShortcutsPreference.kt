package io.legado.app.ui.main.my

import android.content.Context
import android.util.AttributeSet
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import io.legado.app.R
import io.legado.app.ui.about.ReadRecordActivity
import io.legado.app.ui.book.source.manage.BookSourceActivity
import io.legado.app.ui.config.ConfigActivity
import io.legado.app.ui.config.ConfigTag
import io.legado.app.utils.startActivity

/**
 * 「我的」页四宫格快捷入口：主题设置 / 书源管理 / 备份恢复 / 阅读记录。
 * 结构借鉴参考 App 的「主题管理 / 字体管理 / 阅读背景 / 历史记录」瓷砖网格，
 * 用浅底圆角方块图标 + 标签，承载高频入口。
 */
class MyShortcutsPreference(context: Context, attrs: AttributeSet) : Preference(context, attrs) {

    init {
        isSelectable = false
        isPersistent = false
        layoutResource = R.layout.view_my_shortcuts
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        bind(holder, R.id.ll_shortcut_theme) {
            context.startActivity<ConfigActivity> {
                putExtra("configTag", ConfigTag.THEME_CONFIG)
            }
        }
        bind(holder, R.id.ll_shortcut_source) {
            context.startActivity<BookSourceActivity>()
        }
        bind(holder, R.id.ll_shortcut_backup) {
            context.startActivity<ConfigActivity> {
                putExtra("configTag", ConfigTag.BACKUP_CONFIG)
            }
        }
        bind(holder, R.id.ll_shortcut_record) {
            context.startActivity<ReadRecordActivity>()
        }
    }

    private fun bind(holder: PreferenceViewHolder, viewId: Int, action: () -> Unit) {
        holder.findViewById(viewId)?.setOnClickListener { action() }
    }
}
