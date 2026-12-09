package io.legado.app.ui.main.my

import android.content.Context
import android.util.AttributeSet
import android.widget.TextView
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import io.legado.app.R

/**
 * 「我的」页头部：应用图标 + 应用名 + 版本/定位说明。
 * 不承载点击，只用自定义布局顶掉默认的 Preference 行。
 */
class MyHeaderPreference(context: Context, attrs: AttributeSet) : Preference(context, attrs) {

    init {
        isSelectable = false
        isPersistent = false
        layoutResource = R.layout.view_my_header
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        // 版本号在「关于」里，这里只放定位说明，避免头部出现 3.26120914debug 这类构建串
        (holder.findViewById(R.id.tv_app_sub) as? TextView)?.text =
            context.getString(R.string.my_header_sub)
    }
}
