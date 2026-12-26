package com.foleyit.itflow.ui.screens.kb

import com.foleyit.itflow.ui.components.RivetListCard
import com.foleyit.itflow.ui.components.HeaderChips
import com.foleyit.itflow.ui.components.HeaderSearchField
import com.foleyit.itflow.ui.components.RivetHeader
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.foleyit.itflow.data.api.ApiClient
import com.foleyit.itflow.data.api.KbArticleSummary
import com.foleyit.itflow.data.api.KbCategory
import com.foleyit.itflow.ui.components.EmptyScreen
import com.foleyit.itflow.ui.components.ErrorScreen
import com.foleyit.itflow.ui.components.LoadMoreRow
import com.foleyit.itflow.ui.components.LoadingScreen
import com.foleyit.itflow.ui.navigation.Screen
import com.foleyit.itflow.ui.util.fmtDate
import com.foleyit.itflow.ui.util.PullToRefreshList
import com.foleyit.itflow.ui.util.rememberPagedList
import com.foleyit.itflow.ui.util.userMessage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KnowledgeBaseScreen(navController: NavController) {
    var search by remember { mutableStateOf("") }
    var categories by remember { mutableStateOf<List<KbCategory>>(emptyList()) }
    var selectedCategory by remember { mutableStateOf<Int?>(null) }

    val list = rememberPagedList(selectedCategory) { page, q ->
        ApiClient.service().getKbArticles(categoryId = selectedCategory, search = q, page = page)
    }

    LaunchedEffect(Unit) {
        runCatching { categories = ApiClient.service().getKbCategories() }
    }

    Scaffold(
        topBar = {
RivetHeader("Knowledge Base", onBack = { navController.popBackStack() }) {
                HeaderSearchField(search, { search = it; list.onSearchChanged(it) }, "Search articles…", onSearch = { list.refresh() })
                if (categories.isNotEmpty()) {
                    val names = listOf("All") + categories.map { it.name }
                    val selected = categories.indexOfFirst { it.id == selectedCategory } + 1
                    HeaderChips(names, selected) { i ->
                        val id = categories.getOrNull(i - 1)?.id
                        selectedCategory = if (id == selectedCategory) null else id
                    }
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            val ls = list.state
            when {
                ls.isRefreshing -> LoadingScreen()
                ls.error != null -> ErrorScreen(userMessage(ls.error), onRetry = list::retry)
                ls.items.isEmpty() -> EmptyScreen("No articles found", Icons.AutoMirrored.Outlined.Article)
                else -> {
                    PullToRefreshList(list) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(ls.items, key = { it.id }) { article ->
                            KbArticleCard(article) {
                                navController.navigate(Screen.KbArticleDetail.go(article.id))
                            }
                        }
                        if (ls.hasMore) {
                            item(key = "load_more") { LoadMoreRow(ls.isLoadingMore, list::loadMore) }
                        }
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun KbArticleCard(article: KbArticleSummary, onClick: () -> Unit) {
    RivetListCard(
        title = article.title,
        lines = listOf(
            listOfNotNull(article.categoryName, article.clientName, fmtDate(article.updatedAt))
                .filter { it.isNotBlank() }.joinToString(" · ")
        ),
        badge = { Icon(Icons.AutoMirrored.Outlined.Article, null) },
        onClick = onClick,
    )
}
