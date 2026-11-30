package io.legado.app.ui.main.bookshelf.style1.books

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.os.Bundle
import android.view.View
import android.view.ViewConfiguration
import androidx.core.view.isGone
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.RecyclerView.Adapter.StateRestorationPolicy
import io.legado.app.R
import io.legado.app.base.BaseFragment
import io.legado.app.constant.AppLog
import io.legado.app.constant.EventBus
import io.legado.app.data.AppDatabase
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookGroup
import io.legado.app.databinding.FragmentBooksBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.primaryColor
import io.legado.app.ui.book.info.BookInfoActivity
import io.legado.app.ui.main.MainViewModel
import io.legado.app.ui.widget.archive.applyPillNavBottomInset
import io.legado.app.utils.cnCompare
import io.legado.app.utils.flowWithLifecycleAndDatabaseChangeFirst
import io.legado.app.utils.observeEvent
import io.legado.app.utils.setEdgeEffectColor
import io.legado.app.utils.startActivity
import io.legado.app.utils.startActivityForBook
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max

/**
 * 书架界面
 */
class BooksFragment() : BaseFragment(R.layout.fragment_books),
    BaseBooksAdapter.CallBack {

    constructor(position: Int, group: BookGroup) : this() {
        val bundle = Bundle()
        bundle.putInt("position", position)
        bundle.putLong("groupId", group.groupId)
        bundle.putInt("bookSort", group.getRealBookSort())
        bundle.putBoolean("enableRefresh", group.enableRefresh)
        bundle.putBoolean("onlyUpdateRead", group.onlyUpdateRead)
        arguments = bundle
    }

    private val binding by viewBinding(FragmentBooksBinding::bind)
    private val activityViewModel by activityViewModels<MainViewModel>()
    private val bookshelfLayout by lazy { AppConfig.bookshelfLayout }
    private val booksAdapter: BaseBooksAdapter<*> by lazy {
        when (bookshelfLayout) {
            0 -> {
                BooksAdapterList(requireContext(), this, this, viewLifecycleOwner.lifecycle)
            }
            1 -> {
                BooksAdapterList2(requireContext(), this, this, viewLifecycleOwner.lifecycle)
            }
            else -> {
                BooksAdapterGrid(requireContext(), this)
            }
        }
    }
    private var booksFlowJob: Job? = null
    /** 全量排序后的书单；列表展示时会把精选当前那本移到末尾，避免一屏出现两次同一本 */
    private var allBooks: List<Book> = emptyList()
    var position = 0
        private set
    var groupId = -1L
        private set
    var bookSort = 0
        private set
    private var upLastUpdateTimeJob: Job? = null
    private var enableRefresh = true
    private var onlyUpdateRead = false
    private val bookshelfMargin by lazy { AppConfig.bookshelfMargin }
    private var itemCount = 0
    private var totalRows = 0
    /** 书脊当前选中的书，列表里用高亮标记出来，让"联动"一眼可见 */
    private var selectedBookUrl: String? = null

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        arguments?.let {
            position = it.getInt("position", 0)
            groupId = it.getLong("groupId", -1)
            bookSort = it.getInt("bookSort", 0)
            enableRefresh = it.getBoolean("enableRefresh", true)
            onlyUpdateRead = it.getBoolean("onlyUpdateRead", false)
            binding.refreshLayout.isEnabled = enableRefresh
        }
        initRecyclerView()
        initSpineShelf()
        upRecyclerData()
    }

    /**
     * 顶部书脊书架：
     * 书脊由 ArchiveSpineShelfView 自绘，选中那本抽出并展开封面；
     * 书脊与下方列表共用同一套书单和顺序，切换精选会同步滚动列表到同一本（单向）。
     */
    private fun initSpineShelf() = binding.run {
        // 拖动中书脊换本时，下方列表立即跟到同一本（单向跟随，列表不反向驱动书脊）
        spineShelf.onSelect = { index ->
            bindPickInfo(index)
            syncListToPick(index, smooth = false)
        }
        spineShelf.onSettle = { index ->
            bindPickInfo(index)
            syncListToPick(index, smooth = true)
        }
        spineShelf.onOpen = { open(it) }
        ivPickOpen.setOnClickListener {
            spineShelf.bookAt(spineShelf.selectedIndex)?.let { open(it) }
        }
        ivPickPrev.setOnClickListener { stepPick(-1) }
        ivPickNext.setOnClickListener { stepPick(1) }

    }

    /**
     * 列表位置恢复（旋转重建、从后台回来）之后，书脊要跟到当前可见的第一本，
     * 否则会出现"书脊停在第一本、列表停在两百本"的错位。
     */
    private fun syncPickToFirstVisible() {
        // 精选与列表已解耦：列表不再反向改变精选，避免书单顺序来回跳动。
    }

    /**
     * 书脊滑动 / 点击换本时，让下方列表滚到同一本。
     * 只做「书脊 → 列表」单向跟随：列表滚动本身不会反过来改精选，
     * 否则两边的滚动会互相触发、来回跳动。
     * 网格布局按行对齐，滚到该书所在行的行首。
     */
    private fun syncListToPick(index: Int, smooth: Boolean) {
        val rv = binding.rvBookshelf
        if (!rv.isAttachedToWindow) return
        val lm = rv.layoutManager ?: return
        val span = (lm as? GridLayoutManager)?.spanCount?.coerceAtLeast(1) ?: 1
        val target = (index.coerceAtLeast(0) / span) * span
        if (target >= booksAdapter.itemCount) return
        if (smooth && !AppConfig.isEInkMode && rv.isAttachedToWindow) {
            rv.smoothScrollToPosition(target)
        } else {
            rv.scrollToPosition(target)
        }
    }

    /**
     * 列表直接沿用书脊的同一套书单和顺序，保证上下一一对应。
     * 顶部书脊是"聚焦预览"、下方是"全量列表"，同一本在两处出现是预期行为，
     * 不再为去重而重排，否则用户会觉得上下顺序对不上号。
     */
    private fun displayBooks(): List<Book> = allBooks

    private fun stepPick(step: Int) {
        val target = (binding.spineShelf.selectedIndex + step)
            .coerceIn(0, (binding.spineShelf.bookCount - 1).coerceAtLeast(0))
        binding.spineShelf.setSelected(target, true, notifySettle = false)
        bindPickInfo(target)
        syncListToPick(target, smooth = true)
    }

    private fun bindPickInfo(index: Int) {
        val book = binding.spineShelf.bookAt(index) ?: return
        selectedBookUrl = book.bookUrl
        binding.rvBookshelf.invalidateItemDecorations()
        binding.tvPickName.text = "\u300a${book.name}\u300b"
        val author = book.author?.takeIf { it.isNotBlank() } ?: getString(R.string.unknown_author)
        val chapters = if (book.totalChapterNum > 0) {
            getString(R.string.archive_chapter_count, book.totalChapterNum)
        } else {
            ""
        }
        binding.tvPickMeta.text = listOf(author, chapters)
            .filter { it.isNotEmpty() }
            .joinToString("  \u00b7  ")
        val total = binding.spineShelf.bookCount.coerceAtLeast(1)
        binding.tvPickPage.text =
            "%02d / %02d".format((index + 1).coerceAtMost(total), total)
    }

    private fun initRecyclerView() {
        binding.rvBookshelf.setEdgeEffectColor(primaryColor)
        binding.rvBookshelf.applyPillNavBottomInset()
        upFastScrollerBar()
        binding.refreshLayout.setColorSchemeColors(accentColor)
        binding.refreshLayout.setOnRefreshListener {
            binding.refreshLayout.isRefreshing = false
            activityViewModel.upToc(booksAdapter.getItems(), onlyUpdateRead)
        }
        if (bookshelfLayout >= 2) {
            binding.rvBookshelf.layoutManager = GridLayoutManager(context, bookshelfLayout)
            binding.rvBookshelf.setRecycledViewPool(activityViewModel.booksGridRecycledViewPool)
        } else {
            binding.rvBookshelf.layoutManager = LinearLayoutManager(context)
            binding.rvBookshelf.setRecycledViewPool(activityViewModel.booksListRecycledViewPool)
        }
        booksAdapter.stateRestorationPolicy = StateRestorationPolicy.PREVENT_WHEN_EMPTY
        binding.rvBookshelf.itemAnimator = null
        binding.rvBookshelf.adapter = booksAdapter
        /**
         * 应该是当初没有使用override val keepScrollPosition = true 加的代码
         * 最近阅读插入顶部时会造成滚动
         * 但是采用keepScrollPosition = true复原滚动后,代码就多余了
         * 采用下面代码反而会向上多滚动一个行
         * 再加上2025/12/19代码,因为下面的代码会出现很奇怪的自动滚动到顶部现象,没理出原因,注释掉下面代码
         * **/
//        booksAdapter.registerAdapterDataObserver(object : RecyclerView.AdapterDataObserver() {
//            override fun onItemRangeInserted(positionStart: Int, itemCount: Int) {
//                val layoutManager = binding.rvBookshelf.layoutManager
//                if (positionStart == 0 && itemCount == 1 && layoutManager is LinearLayoutManager) {
//                    val scrollTo = layoutManager.findFirstVisibleItemPosition() - itemCount
//                    binding.rvBookshelf.scrollToPosition(max(0, scrollTo))
//                }
//            }
//
//            override fun onItemRangeMoved(fromPosition: Int, toPosition: Int, itemCount: Int) {
//                val layoutManager = binding.rvBookshelf.layoutManager
//                if (toPosition == 0 && itemCount == 1 && layoutManager is LinearLayoutManager) {
//                    val scrollTo = layoutManager.findFirstVisibleItemPosition() - itemCount
//                    binding.rvBookshelf.scrollToPosition(max(0, scrollTo))
//                }
//            }
//        })
        binding.rvBookshelf.addItemDecoration(object : RecyclerView.ItemDecoration() {
            private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
            private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                alpha = 26
            }

            /** 在书脊选中的那本书下面画高亮：左侧强调条 + 淡色底，随滚动自然跟随 */
            override fun onDraw(
                canvas: Canvas,
                parent: RecyclerView,
                state: RecyclerView.State
            ) {
                val url = selectedBookUrl ?: return
                val barW = (3 * parent.resources.displayMetrics.density).toInt().coerceAtLeast(2)
                for (i in 0 until parent.childCount) {
                    val child = parent.getChildAt(i) ?: continue
                    val pos = parent.getChildAdapterPosition(child)
                    if (pos == RecyclerView.NO_POSITION) continue
                    val book = booksAdapter.getItem(pos) ?: continue
                    if (book.bookUrl != url) continue
                    val l = child.left.toFloat()
                    val t = child.top.toFloat()
                    val r = child.right.toFloat()
                    val b = child.bottom.toFloat()
                    canvas.drawRect(l, t, r, b, bgPaint)
                    canvas.drawRect(l, t, l + barW, b, barPaint)
                    break
                }
            }

            override fun getItemOffsets(
                outRect: Rect,
                view: View,
                parent: RecyclerView,
                state: RecyclerView.State
            ) {
                val position = parent.getChildAdapterPosition(view)
                if (bookshelfLayout >= 2) {
                    val spanCount = bookshelfLayout
                    val rowIndex = position / spanCount
                    when (rowIndex) {
                        0 -> { //第一行加额外上边距
                            outRect.set(bookshelfMargin, bookshelfMargin + 24, bookshelfMargin, bookshelfMargin)
                        }
                        totalRows - 1 -> { //最后一行加额外下边距
                            outRect.set(bookshelfMargin, bookshelfMargin, bookshelfMargin, bookshelfMargin + 24)
                        }
                        else -> {
                            outRect.set(bookshelfMargin, bookshelfMargin, bookshelfMargin, bookshelfMargin)
                        }
                    }
                } else {
                    when (position) {
                        0 -> {
                            outRect.set(0, bookshelfMargin + 16, 0, bookshelfMargin)
                        }
                        itemCount - 1 -> {
                            outRect.set(0, bookshelfMargin, 0, bookshelfMargin + 16)
                        }
                        else -> {
                            outRect.set(0, bookshelfMargin, 0, bookshelfMargin)
                        }
                    }
                }
            }
        })
        startLastUpdateTimeJob()
    }

    private fun upFastScrollerBar() {
        val showBookshelfFastScroller = AppConfig.showBookshelfFastScroller
        binding.rvBookshelf.setFastScrollEnabled(showBookshelfFastScroller)
        if (showBookshelfFastScroller) {
            binding.rvBookshelf.scrollBarSize = 0
        } else {
            binding.rvBookshelf.scrollBarSize =
                ViewConfiguration.get(requireContext()).scaledScrollBarSize
        }
    }

    fun upBookSort(sort: Int) {
        binding.root.post {
            arguments?.putInt("bookSort", sort)
            bookSort = sort
            upRecyclerData()
        }
    }

    fun setEnableRefresh(enable: Boolean) {
        enableRefresh = enable
        binding.refreshLayout.isEnabled = enable
    }

    /**
     * 更新书籍列表信息
     */
    private fun upRecyclerData() {
        booksFlowJob?.cancel()
        booksFlowJob = viewLifecycleOwner.lifecycleScope.launch {
            appDb.bookDao.flowByGroup(groupId).map { list ->
                //排序
                when (bookSort) {
                    1 -> list.sortedByDescending { it.latestChapterTime }
                    2 -> list.sortedWith { o1, o2 ->
                        o1.name.cnCompare(o2.name)
                    }

                    3 -> list.sortedBy { it.order }

                    // 综合排序 issue #3192
                    4 -> list.sortedByDescending {
                        max(it.latestChapterTime, it.durChapterTime)
                    }
                    // 按作者排序
                    5 -> list.sortedWith { o1, o2 ->
                        o1.author.cnCompare(o2.author)
                    }

                    else -> list.sortedByDescending { it.durChapterTime }
                }
            }.flowWithLifecycleAndDatabaseChangeFirst(
                viewLifecycleOwner.lifecycle,
                Lifecycle.State.RESUMED,
                AppDatabase.BOOK_TABLE_NAME
            ).catch {
                AppLog.put("书架更新出错", it)
            }.conflate().flowOn(Dispatchers.Default).collect { list ->
                allBooks = list
                itemCount = list.size
                val spanCount = bookshelfLayout
                if (spanCount >= 2) {
                    totalRows = if (itemCount % spanCount == 0) itemCount / spanCount else itemCount / spanCount + 1
                }
                binding.tvEmptyMsg.isGone = itemCount > 0
                binding.refreshLayout.isEnabled = enableRefresh && itemCount > 0
                binding.pickHeader.isGone = list.isEmpty()
                binding.spineShelf.submit(list)
                if (list.isNotEmpty()) bindPickInfo(binding.spineShelf.selectedIndex)
                booksAdapter.setItems(displayBooks())
                // 数据回来后列表可能刚恢复到上次的位置，补一次对齐
                val rv = binding.rvBookshelf
                rv.post { if (rv.isAttachedToWindow) syncPickToFirstVisible() }
                rv.postDelayed({ if (rv.isAttachedToWindow) syncPickToFirstVisible() }, 250L)
                delay(100)
            }
        }
    }

    private fun startLastUpdateTimeJob() {
        upLastUpdateTimeJob?.cancel()
        if (!AppConfig.showLastUpdateTime || bookshelfLayout >= 2) {
            return
        }
        upLastUpdateTimeJob = viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (isActive) {
                    val lm = binding.rvBookshelf.layoutManager as? LinearLayoutManager
                    val first = lm?.findFirstVisibleItemPosition() ?: RecyclerView.NO_POSITION
                    val last = lm?.findLastVisibleItemPosition() ?: RecyclerView.NO_POSITION
                    if (first == RecyclerView.NO_POSITION || last == RecyclerView.NO_POSITION) {
                        booksAdapter.upLastUpdateTime()
                    } else {
                        booksAdapter.upLastUpdateTime(first, last)
                    }
                    delay(30 * 1000)
                }
            }
        }
    }

    fun getBooks(): List<Book> {
        return allBooks
    }

    fun gotoTop() {
        if (AppConfig.isEInkMode) {
            binding.rvBookshelf.scrollToPosition(0)
        } else {
            binding.rvBookshelf.smoothScrollToPosition(0)
        }
    }

    fun getBooksCount(): Int {
        return booksAdapter.itemCount
    }

    override fun onDestroyView() {
        super.onDestroyView()
        /**
         * 将 RecyclerView 中的视图全部回收到 RecycledViewPool 中
         */
        binding.rvBookshelf.setItemViewCacheSize(0)
        binding.rvBookshelf.adapter = null
    }

    /**
     * 点击书籍：按设置决定直接阅读还是先看详情页（与轻小说一致）。
     */
    override fun open(book: Book) {
        if (AppConfig.clickBookToInfo) {
            openBookInfo(book)
        } else {
            startActivityForBook(book)
        }
    }

    override fun openBookInfo(book: Book) {
        startActivity<BookInfoActivity> {
            putExtra("bookUrl", book.bookUrl)
        }
    }

    override fun isUpdate(bookUrl: String): Boolean {
        return activityViewModel.isUpdate(bookUrl)
    }

    @SuppressLint("NotifyDataSetChanged")
    override fun observeLiveBus() {
        super.observeLiveBus()
        observeEvent<String>(EventBus.UP_BOOKSHELF) {
            booksAdapter.notification(it)
        }
        observeEvent<String>(EventBus.BOOKSHELF_REFRESH) {
            booksAdapter.notifyDataSetChanged()
            startLastUpdateTimeJob()
            upFastScrollerBar()
        }
    }
}
