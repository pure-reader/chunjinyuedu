package io.legado.app.ui.main.my

import android.content.Context
import android.util.AttributeSet
import android.widget.TextView
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import io.legado.app.R
import io.legado.app.utils.startActivity
import io.legado.app.ui.about.ReadRecordActivity
import io.legado.app.ui.about.formatDuring

/**
 * 「我的」页头部：应用图标 + 应用名 + 定位说明 + 累计阅读胶囊。
 * 胶囊借鉴参考 App 的「每日目标」数据胶囊，点击进入阅读记录。
 */
class MyHeaderPreference(context: Context, attrs: AttributeSet) : Preference(context, attrs) {

    private var readTotalMs: Long = 0L
    private var totalValueView: TextView? = null

    init {
        isSelectable = false
        isPersistent = false
        layoutResource = R.layout.view_my_header
    }

    fun setReadTotal(ms: Long) {
        readTotalMs = ms
        totalValueView?.text = formatTotal(ms)
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        // 版本号在「关于」里，这里只放定位说明，避免头部出现 3.26120914debug 这类构建串
        (holder.findViewById(R.id.tv_app_sub) as? TextView)?.text =
            context.getString(R.string.my_header_sub)
        totalValueView = holder.findViewById(R.id.tv_read_total_value) as? TextView
        totalValueView?.text = formatTotal(readTotalMs)
        holder.findViewById(R.id.ll_read_total)?.setOnClickListener {
            context.startActivity<ReadRecordActivity>()
        }
    }

    private fun formatTotal(ms: Long): String {
        return context.getString(
            R.string.my_read_total_value,
            formatDuring(ms, useDays = false, showSeconds = false)
        )
    }
}
