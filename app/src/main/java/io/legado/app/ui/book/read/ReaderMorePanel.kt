package io.legado.app.ui.book.read

import android.content.DialogInterface
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import io.legado.app.R
import io.legado.app.base.BaseDialogFragment
import io.legado.app.databinding.DialogReaderMorePanelBinding
import io.legado.app.databinding.ItemReaderMoreBinding
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.bottomBackground
import io.legado.app.lib.theme.getPrimaryTextColor
import io.legado.app.model.ReadBook
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.viewbindingdelegate.viewBinding

/**
 * 阅读页底部「更多」面板：借鉴参考 App 的书籍卡片 + 图标网格工具面板，
 * 取代原来的文字下拉列表，常用操作一眼可见、少滚一层。
 */
class ReaderMorePanel : BaseDialogFragment(R.layout.dialog_reader_more_panel) {

    private val binding by viewBinding(DialogReaderMorePanelBinding::bind)

    private val keys: List<String> by lazy {
        arguments?.getStringArrayList(ARG_KEYS).orEmpty()
    }
    private val checkedKeys: Set<String> by lazy {
        arguments?.getStringArrayList(ARG_CHECKED).orEmpty().toHashSet()
    }
    private var labelColor: Int = 0

    override fun onStart() {
        super.onStart()
        dialog?.window?.run {
            setBackgroundDrawableResource(R.color.transparent)
            decorView.setPadding(0, 0, 0, 0)
            val attr = attributes
            attr.gravity = Gravity.BOTTOM
            attr.dimAmount = 0.35f
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            attributes = attr
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        (activity as? ReadBookActivity)?.let { it.bottomDialog++ }
        val context = requireContext()
        val bg = context.bottomBackground
        labelColor = context.getPrimaryTextColor(ColorUtils.isColorLight(bg))
        binding.rootView.backgroundTintList = ColorStateList.valueOf(bg)
        binding.tvBookName.setTextColor(labelColor)
        binding.tvBookAuthor.setTextColor(labelColor)
        binding.tvBookInfo.setTextColor(labelColor)
        binding.tvBookInfo.backgroundTintList =
            ColorStateList.valueOf(ColorUtils.withAlpha(labelColor, 0.10f))
        binding.tvClose.setTextColor(labelColor)
        binding.ivMenuConfig.setColorFilter(labelColor)

        ReadBook.book?.let { book ->
            binding.ivCover.load(book = book, fragment = this, lifecycle = lifecycle)
            binding.tvBookName.text = book.name
            binding.tvBookAuthor.text = book.author
        }
        binding.tvBookInfo.setOnClickListener {
            dismissAllowingStateLoss()
            (activity as? ReadBookActivity)?.openBookInfoActivity()
        }
        binding.ivMenuConfig.setOnClickListener {
            dismissAllowingStateLoss()
            (activity as? ReadBookActivity)?.showReaderMenuConfig()
        }
        binding.tvClose.setOnClickListener { dismissAllowingStateLoss() }

        binding.rvActions.layoutManager = GridLayoutManager(context, 4)
        binding.rvActions.adapter = ActionAdapter()
        binding.rvActions.doOnLayout {
            val maxHeight = (resources.displayMetrics.heightPixels * 0.52f).toInt()
            if (binding.rvActions.height > maxHeight) {
                binding.rvActions.layoutParams = binding.rvActions.layoutParams.apply {
                    height = maxHeight
                }
            }
        }
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        (activity as? ReadBookActivity)?.let { it.bottomDialog-- }
    }

    private fun onActionClick(key: String) {
        val act = activity as? ReadBookActivity
        dismissAllowingStateLoss()
        act?.onReaderMorePanelAction(key)
    }

    private inner class ActionAdapter : RecyclerView.Adapter<ActionAdapter.Holder>() {

        private val items: List<Pair<ReaderMenuItem, Boolean>> = keys.mapNotNull { key ->
            ReaderMenuItem.byKey[key]?.let { it to (key in checkedKeys) }
        }

        override fun getItemCount(): Int = items.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            return Holder(
                ItemReaderMoreBinding.inflate(
                    LayoutInflater.from(parent.context), parent, false
                )
            )
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val (menu, checked) = items[position]
            holder.bind(menu, checked)
        }

        inner class Holder(
            private val binding: ItemReaderMoreBinding
        ) : RecyclerView.ViewHolder(binding.root) {

            fun bind(menu: ReaderMenuItem, checked: Boolean) {
                val context = binding.root.context
                binding.tvTitle.text = context.getString(menu.titleRes)
                binding.tvTitle.setTextColor(labelColor)
                binding.ivIcon.setImageResource(menu.iconRes)
                if (checked) {
                    val accent = context.accentColor
                    binding.flTile.backgroundTintList =
                        ColorStateList.valueOf(ColorUtils.withAlpha(accent, 0.20f))
                    binding.ivIcon.setColorFilter(accent)
                    binding.ivCheck.isVisible = true
                    binding.ivCheck.setColorFilter(accent)
                } else {
                    binding.flTile.backgroundTintList = null
                    binding.ivIcon.setColorFilter(labelColor)
                    binding.ivCheck.isVisible = false
                }
                binding.root.setOnClickListener { onActionClick(menu.key) }
            }
        }
    }

    companion object {
        private const val ARG_KEYS = "keys"
        private const val ARG_CHECKED = "checked"

        fun newInstance(keys: List<String>, checkedKeys: List<String>): ReaderMorePanel {
            return ReaderMorePanel().apply {
                arguments = Bundle().apply {
                    putStringArrayList(ARG_KEYS, ArrayList(keys))
                    putStringArrayList(ARG_CHECKED, ArrayList(checkedKeys))
                }
            }
        }
    }
}
