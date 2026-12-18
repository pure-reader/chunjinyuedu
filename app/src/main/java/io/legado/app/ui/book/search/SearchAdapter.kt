package io.legado.app.ui.book.search

import android.content.Context
import android.os.Bundle
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import io.legado.app.R
import io.legado.app.base.adapter.DiffRecyclerAdapter
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.data.entities.SearchBook
import io.legado.app.databinding.ItemSearchBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.utils.gone
import io.legado.app.utils.visible


class SearchAdapter(context: Context, val callBack: CallBack) :
    DiffRecyclerAdapter<SearchBook, ItemSearchBinding>(context) {

    override val keepScrollPosition = true

    override val diffItemCallback: DiffUtil.ItemCallback<SearchBook>
        get() = object : DiffUtil.ItemCallback<SearchBook>() {

            override fun areItemsTheSame(oldItem: SearchBook, newItem: SearchBook): Boolean {
                return when {
                    oldItem.name != newItem.name -> false
                    oldItem.author != newItem.author -> false
                    else -> true
                }
            }

            override fun areContentsTheSame(oldItem: SearchBook, newItem: SearchBook): Boolean {
                return false
            }

            override fun getChangePayload(oldItem: SearchBook, newItem: SearchBook): Any {
                val payload = Bundle()
                payload.putInt("origins", newItem.origins.size)
                if (oldItem.coverUrl != newItem.coverUrl)
                    payload.putString("cover", newItem.coverUrl)
                if (oldItem.kind != newItem.kind)
                    payload.putString("kind", newItem.kind)
                if (oldItem.latestChapterTitle != newItem.latestChapterTitle)
                    payload.putString("last", newItem.latestChapterTitle)
                if (oldItem.intro != newItem.intro)
                    payload.putString("intro", newItem.intro)
                return payload
            }

        }

    override fun getViewBinding(parent: ViewGroup): ItemSearchBinding {
        return ItemSearchBinding.inflate(inflater, parent, false)
    }

    override fun convert(
        holder: ItemViewHolder,
        binding: ItemSearchBinding,
        item: SearchBook,
        payloads: MutableList<Any>
    ) {
        if (payloads.isEmpty()) {
            bind(binding, item)
        } else {
            for (i in payloads.indices) {
                val bundle = payloads[i] as Bundle
                bindChange(binding, item, bundle)
            }
        }
    }

    override fun registerListener(holder: ItemViewHolder, binding: ItemSearchBinding) {
        binding.root.setOnClickListener {
            getItem(holder.layoutPosition)?.let {
                callBack.showBookInfo(it.name, it.author, it.bookUrl)
            }
        }
    }

    private fun bind(binding: ItemSearchBinding, searchBook: SearchBook) {
        binding.run {
            tvName.text = searchBook.name
            upAuthor(binding, searchBook)
            upIndicator(binding, searchBook)
            upOrigins(binding, searchBook)
            upLasted(binding, searchBook.latestChapterTitle)
            upIntro(binding, searchBook)
            upKind(binding, visibleKinds(searchBook))
            ivCover.load(
                searchBook,
                AppConfig.loadCoverOnlyWifi
            )
        }
    }

    private fun bindChange(binding: ItemSearchBinding, searchBook: SearchBook, bundle: Bundle) {
        binding.run {
            bundle.keySet().forEach {
                when (it) {
                    "origins" -> upOrigins(binding, searchBook)
                    "last" -> upLasted(binding, searchBook.latestChapterTitle)
                    "intro" -> upIntro(binding, searchBook)
                    "kind" -> upKind(binding, visibleKinds(searchBook))
                    "isInBookshelf", "hasReadRecord" -> upIndicator(binding, searchBook)
                    "cover" -> ivCover.load(
                        searchBook,
                        false
                    )
                }
            }
        }
    }

    /**
     * 在书架中显示绿点,不在书架但有阅读记录显示橙点
     */
    private fun upIndicator(binding: ItemSearchBinding, searchBook: SearchBook) {
        val isInBookshelf = callBack.isInBookshelf(searchBook)
        binding.ivInBookshelf.isVisible = isInBookshelf
        binding.ivReadRecord.isVisible = !isInBookshelf && callBack.hasReadRecord(searchBook)
    }

    private fun upLasted(binding: ItemSearchBinding, latestChapterTitle: String?) {
        binding.run {
            if (latestChapterTitle.isNullOrEmpty()) {
                tvLasted.gone()
            } else {
                tvLasted.text =
                    context.getString(R.string.lasted_show, latestChapterTitle)
                tvLasted.visible()
            }
        }
    }

    /**
     * 作者信息可能只在书源返回的 kind 里（形如「作者：xxx」），此时用 author 字段优先、
     * kind 兜底；两边都不重复显示，实在没有就整行隐藏，避免留一个空的「作者：」。
     */
    private fun resolveAuthor(searchBook: SearchBook): String {
        val author = searchBook.author?.trim()
        if (!author.isNullOrEmpty()) return author
        return searchBook.getKindList()
            .firstOrNull { isAuthorTag(it) }
            ?.trim()
            ?.removePrefix("作者：")
            ?.removePrefix("作者:")
            ?.trim()
            .orEmpty()
    }

    private fun isAuthorTag(kind: String): Boolean {
        val text = kind.trim()
        return text.startsWith("作者：") || text.startsWith("作者:")
    }

    private fun visibleKinds(searchBook: SearchBook): List<String> {
        return searchBook.getKindList().filterNot { isAuthorTag(it) }
    }

    private fun upAuthor(binding: ItemSearchBinding, searchBook: SearchBook) {
        val author = resolveAuthor(searchBook)
        if (author.isEmpty()) {
            binding.tvAuthor.gone()
        } else {
            binding.tvAuthor.visible()
            binding.tvAuthor.text = context.getString(R.string.author_show, author)
        }
    }

    private fun upIntro(binding: ItemSearchBinding, searchBook: SearchBook) {
        if (searchBook.intro.isNullOrBlank()) {
            binding.tvIntroduce.gone()
        } else {
            binding.tvIntroduce.visible()
            binding.tvIntroduce.text = searchBook.trimIntro(context)
        }
    }

    private fun upOrigins(binding: ItemSearchBinding, searchBook: SearchBook) {
        val count = searchBook.origins.size
        if (count <= 0) {
            binding.bvOriginCount.gone()
        } else {
            binding.bvOriginCount.visible()
            binding.bvOriginCount.setBadgeText(context.getString(R.string.search_origin_count, count))
            binding.bvOriginCount.setHighlight(count > 1)
        }
    }

    private fun upKind(binding: ItemSearchBinding, kinds: List<String>) = binding.run {
        if (kinds.isEmpty()) {
            llKind.gone()
        } else {
            llKind.visible()
            llKind.setLabels(kinds)
        }
    }

    interface CallBack {

        /**
         * 是否已经加入书架
         */
        fun isInBookshelf(book: SearchBook): Boolean

        /**
         * 是否有阅读记录
         */
        fun hasReadRecord(book: SearchBook): Boolean

        /**
         * 显示书籍详情
         */
        fun showBookInfo(name: String, author: String, bookUrl: String)
    }
}