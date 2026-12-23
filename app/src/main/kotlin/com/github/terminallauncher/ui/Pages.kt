package com.github.terminallauncher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

const val PAGE_INDICATOR_TAG = "page-indicator"

private const val INDICATOR_LINGER_MILLIS = 1_500L
private const val TERMINAL_PAGE = 0

/** Space kept above the chips and prompt line; in sp, so it grows with the font scale like those lines do. */
private const val INDICATOR_BOTTOM_SP = 72

/** What [Pages] shows: the widget page the ViewModel is on (null on the terminal), how many there are, and whether moving is animated. */
data class PagesView(val widgetPage: Int?, val widgetPageCount: Int, val animated: Boolean)

/**
 * The terminal and the widget pages side by side, like the pages of the stock launcher: a swipe from the middle of
 * the screen drags one page over the next, a swipe from the edge stays the system's Back gesture. The pager has
 * `1 + widgetPageCount` screens. [PagesView.widgetPage] is the ViewModel's idea of the page: a request from there
 * (`widget`, Home, Back, an added widget, a vanished page) scrolls the pager, a swipe reports back through onPage.
 * The terminal stays composed, so the scrollback keeps its place; a widget page is composed only while it is shown or
 * coming, so the hosted views do not stay alive under the terminal. Back on the terminal, the prompt is asked for
 * focus once it is on screen.
 */
@Composable
fun Pages(viewModel: TerminalViewModel, view: PagesView, terminal: @Composable () -> Unit, widgets: @Composable (index: Int) -> Unit) {
    val pager = rememberPagerState { 1 + view.widgetPageCount }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var cameFromWidgets by remember { mutableStateOf(false) }
    LaunchedEffect(view.widgetPage) {
        if (view.widgetPage != null) cameFromWidgets = true
        val target = view.widgetPage ?: TERMINAL_PAGE
        if (view.animated) pager.animateScrollToPage(target) else pager.scrollToPage(target)
        when {
            // The prompt is off screen on a widget page: it gives up focus and the keyboard goes with it
            view.widgetPage != null -> { focus.clearFocus(); keyboard?.hide() }
            cameFromWidgets -> { cameFromWidgets = false; viewModel.requestFocus() }
        }
    }
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { viewModel.onPage(it) } }
    Box(Modifier.fillMaxSize()) {
        HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
            if (page == TERMINAL_PAGE) terminal() else if (isShownOrComing(pager, page)) widgets(page - 1)
        }
        PageIndicator(pager, Modifier.align(Alignment.BottomCenter).padding(bottom = indicatorBottomPadding()))
    }
}

/** The page is the current one, the target of a scroll, or the next one a drag is bringing in (before it is half way). */
private fun isShownOrComing(pager: PagerState, page: Int): Boolean {
    val offset = pager.currentPageOffsetFraction
    return page == pager.currentPage || page == pager.targetPage ||
        (page == pager.currentPage + 1 && offset > 0f) || (page == pager.currentPage - 1 && offset < 0f)
}

@Composable
private fun indicatorBottomPadding(): Dp = with(LocalDensity.current) { INDICATOR_BOTTOM_SP.sp.toDp() }

/** One dot per page (`○ ● ○`), only while the pages move and for a moment after, so it costs the terminal no line. */
@Composable
private fun PageIndicator(pager: PagerState, modifier: Modifier) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(pager) {
        var seen = pager.currentPage
        // A jump without animation (system animations off) never reports a drag, so a changed page counts too
        // collectLatest: a new drag during the linger cancels the countdown
        snapshotFlow { pager.isScrollInProgress to pager.currentPage }.collectLatest { (moving, page) ->
            if (moving || page != seen) shown = true
            seen = page
            if (!moving && shown) {
                delay(INDICATOR_LINGER_MILLIS)
                shown = false
            }
        }
    }
    if (!shown) return
    val count = pager.pageCount
    val page = (pager.currentPage + 1).coerceAtMost(count)
    val dots = List(count) { if (it + 1 == page) "●" else "○" }.joinToString(" ")
    // The dots mean nothing to a screen reader: it hears the page, announced politely when it changes
    Text(
        dots,
        modifier.clearAndSetSemantics {
            contentDescription = "pagina $page di $count"
            text = AnnotatedString(dots)
            liveRegion = LiveRegionMode.Polite
            testTag = PAGE_INDICATOR_TAG
        },
        style = promptStyle(),
    )
}
