package com.humboshot.koillection

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.humboshot.koillection.data.collection.KCollection
import com.humboshot.koillection.data.item.Item
import com.humboshot.koillection.auth.AuthStore
import com.humboshot.koillection.data.user.Feature
import com.humboshot.koillection.data.user.User
import com.humboshot.koillection.destinations.Profile
import com.humboshot.koillection.ui.profile.ProfileScreen
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import com.humboshot.koillection.destinations.AlbumDetail
import com.humboshot.koillection.destinations.AlbumForm
import com.humboshot.koillection.destinations.AlbumList
import com.humboshot.koillection.destinations.ChoiceListForm
import com.humboshot.koillection.destinations.ChoiceListList
import com.humboshot.koillection.destinations.CollectionDetail
import com.humboshot.koillection.destinations.CollectionForm
import com.humboshot.koillection.destinations.History
import com.humboshot.koillection.destinations.InventoryDetail
import com.humboshot.koillection.destinations.InventoryList
import com.humboshot.koillection.destinations.ItemDetail
import com.humboshot.koillection.destinations.ItemForm
import com.humboshot.koillection.destinations.ItemSearch
import com.humboshot.koillection.destinations.LoanList
import com.humboshot.koillection.destinations.MainCollection
import com.humboshot.koillection.destinations.PhotoForm
import com.humboshot.koillection.destinations.Statistics
import com.humboshot.koillection.destinations.TagCategoryForm
import com.humboshot.koillection.destinations.TagCategoryList
import com.humboshot.koillection.destinations.TagDetail
import com.humboshot.koillection.destinations.TagForm
import com.humboshot.koillection.destinations.TagList
import com.humboshot.koillection.destinations.TemplateDetail
import com.humboshot.koillection.destinations.TemplateList
import com.humboshot.koillection.destinations.WishDetail
import com.humboshot.koillection.destinations.WishForm
import com.humboshot.koillection.destinations.WishlistDetail
import com.humboshot.koillection.destinations.WishlistForm
import com.humboshot.koillection.destinations.WishlistList
import com.humboshot.koillection.destinations.withTrail
import com.humboshot.koillection.extension.iriId
import com.humboshot.koillection.ui.album.AlbumDetailScreen
import com.humboshot.koillection.ui.album.AlbumDetailViewModel
import com.humboshot.koillection.ui.album.AlbumFormScreen
import com.humboshot.koillection.ui.album.AlbumListScreen
import com.humboshot.koillection.ui.album.AlbumListViewModel
import com.humboshot.koillection.ui.album.PhotoFormScreen
import com.humboshot.koillection.ui.choicelist.ChoiceListFormScreen
import com.humboshot.koillection.ui.choicelist.ChoiceListListScreen
import com.humboshot.koillection.ui.choicelist.ChoiceListListViewModel
import com.humboshot.koillection.ui.collection.CollectionDetailScreen
import com.humboshot.koillection.ui.collection.CollectionDetailViewModel
import com.humboshot.koillection.ui.collection.CollectionFormScreen
import com.humboshot.koillection.ui.collection.CollectionScreen
import com.humboshot.koillection.ui.collection.CollectionViewModel
import com.humboshot.koillection.ui.common.RefreshOnResult
import com.humboshot.koillection.ui.common.ScreenshotMode
import com.humboshot.koillection.ui.common.markPreviousForRefresh
import com.humboshot.koillection.ui.common.popWithRefresh
import com.humboshot.koillection.ui.history.HistoryScreen
import com.humboshot.koillection.ui.history.HistoryViewModel
import com.humboshot.koillection.ui.inventory.InventoryDetailScreen
import com.humboshot.koillection.ui.inventory.InventoryListScreen
import com.humboshot.koillection.ui.inventory.InventoryListViewModel
import com.humboshot.koillection.ui.item.ItemFormScreen
import com.humboshot.koillection.ui.item.ItemScreen
import com.humboshot.koillection.ui.item.ItemViewModel
import com.humboshot.koillection.ui.loan.LoanListScreen
import com.humboshot.koillection.ui.search.ItemSearchScreen
import com.humboshot.koillection.ui.loan.LoanListViewModel
import com.humboshot.koillection.ui.statistics.StatisticsScreen
import com.humboshot.koillection.ui.statistics.visibleStatistics
import com.humboshot.koillection.ui.tag.TagCategoryFormScreen
import com.humboshot.koillection.ui.tag.TagCategoryListScreen
import com.humboshot.koillection.ui.tag.TagCategoryListViewModel
import com.humboshot.koillection.ui.tag.TagDetailScreen
import com.humboshot.koillection.ui.tag.TagDetailViewModel
import com.humboshot.koillection.ui.tag.TagFormScreen
import com.humboshot.koillection.ui.tag.TagListScreen
import com.humboshot.koillection.ui.tag.TagListViewModel
import com.humboshot.koillection.ui.template.TemplateDetailScreen
import com.humboshot.koillection.ui.template.TemplateListScreen
import com.humboshot.koillection.ui.template.TemplateListViewModel
import com.humboshot.koillection.ui.wishlist.WishDetailScreen
import com.humboshot.koillection.ui.wishlist.WishDetailViewModel
import com.humboshot.koillection.ui.wishlist.WishFormScreen
import com.humboshot.koillection.ui.wishlist.WishlistDetailScreen
import com.humboshot.koillection.ui.wishlist.WishlistDetailViewModel
import com.humboshot.koillection.ui.wishlist.WishlistFormScreen
import com.humboshot.koillection.ui.wishlist.WishlistListScreen
import com.humboshot.koillection.ui.wishlist.WishlistListViewModel

@Composable
fun AppNavHost(
    navHostController: NavHostController,
    appState: AppState,
    features: Set<Feature>?,
    user: User?,
    modifier: Modifier = Modifier
) {
    val openCollection: (KCollection) -> Unit = { collection ->
        navHostController.navigateDown(CollectionDetail.createRoute(collection.id, collection.title))
    }
    val openItem: (Item) -> Unit = { item ->
        navHostController.navigateDown(ItemDetail.createRoute(item.id, item.name))
    }

    NavHost(
        navController = navHostController,
        startDestination = MainCollection.route,
        modifier
    ) {
        composable(route = MainCollection.route) { entry ->
            val viewModel: CollectionViewModel = viewModel()
            RefreshOnResult(entry, viewModel::getCollections)
            CollectionScreen(
                onCollectionClick = openCollection,
                onAddCollection = { navHostController.navigateDown(CollectionForm.createRoute()) },
                onSearch = { navHostController.navigateDown(ItemSearch.createRoute()) },
                viewModel = viewModel
            )
        }
        composable(route = CollectionDetail.route, arguments = CollectionDetail.arguments) { entry ->
            val viewModel: CollectionDetailViewModel = viewModel()
            RefreshOnResult(entry, viewModel::refresh)
            CollectionDetailScreen(
                onCollectionClick = openCollection,
                onItemClick = openItem,
                onAddItem = { collectionId -> navHostController.navigateDown(ItemForm.createRoute(collectionId)) },
                onAddSubCollection = { parentId -> navHostController.navigateDown(CollectionForm.createRoute(parentId)) },
                onEdit = { collectionId -> navHostController.navigateDown(CollectionForm.editRoute(collectionId)) },
                onDeleted = { navHostController.popWithRefresh() },
                viewModel = viewModel
            )
        }
        composable(route = ItemDetail.route, arguments = ItemDetail.arguments) { entry ->
            val viewModel: ItemViewModel = viewModel()
            RefreshOnResult(entry) {
                viewModel.refresh()
                navHostController.markPreviousForRefresh()
            }
            ItemScreen(
                onItemClick = openItem,
                onEdit = { item -> navHostController.navigateDown(ItemForm.editRoute(item.id)) },
                onDeleted = { navHostController.popWithRefresh() },
                onTagClick = { navHostController.navigateDown(TagDetail.createRoute(it.id, it.label)) },
                showLoans = features == null || Feature.LOANS in features,
                onLoansChanged = { navHostController.markPreviousForRefresh() },
                viewModel = viewModel
            )
        }
        composable(route = ItemSearch.route, arguments = ItemSearch.arguments) {
            ItemSearchScreen(onItemClick = openItem)
        }
        composable(route = TagList.route, arguments = TagList.arguments) { entry ->
            val viewModel: TagListViewModel = viewModel()
            RefreshOnResult(entry, viewModel::refresh)
            TagListScreen(
                onTagClick = { navHostController.navigateDown(TagDetail.createRoute(it.id, it.label)) },
                onAdd = { navHostController.navigateDown(TagForm.createRoute()) },
                onCategories = { navHostController.navigateDown(TagCategoryList.createRoute()) },
                viewModel = viewModel
            )
        }
        composable(route = TagDetail.route, arguments = TagDetail.arguments) { entry ->
            val viewModel: TagDetailViewModel = viewModel()
            RefreshOnResult(entry) {
                viewModel.refresh()
                navHostController.markPreviousForRefresh()
            }
            TagDetailScreen(
                onItemClick = openItem,
                onEdit = { navHostController.navigateDown(TagForm.editRoute(it.id)) },
                onDeleted = { navHostController.popWithRefresh() },
                viewModel = viewModel
            )
        }
        composable(route = TagCategoryList.route, arguments = TagCategoryList.arguments) { entry ->
            val viewModel: TagCategoryListViewModel = viewModel()
            RefreshOnResult(entry) {
                viewModel.refresh()
                navHostController.markPreviousForRefresh()
            }
            TagCategoryListScreen(
                onCategoryClick = { navHostController.navigateDown(TagCategoryForm.editRoute(it.id, it.label)) },
                onAdd = { navHostController.navigateDown(TagCategoryForm.createRoute()) },
                viewModel = viewModel
            )
        }
        composable(route = TagCategoryForm.route, arguments = TagCategoryForm.arguments) {
            TagCategoryFormScreen(onDone = { navHostController.popWithRefresh() })
        }
        composable(route = TagForm.route, arguments = TagForm.arguments) {
            TagFormScreen(
                onSaved = { navHostController.popWithRefresh() },
                onImageChanged = { navHostController.markPreviousForRefresh() }
            )
        }
        composable(route = LoanList.route, arguments = LoanList.arguments) { entry ->
            val viewModel: LoanListViewModel = viewModel()
            RefreshOnResult(entry, viewModel::refresh)
            LoanListScreen(
                onLoanClick = { loan, itemName ->
                    loan.item?.let { navHostController.navigateDown(ItemDetail.createRoute(it.iriId(), itemName)) }
                },
                viewModel = viewModel
            )
        }
        composable(route = ChoiceListList.route, arguments = ChoiceListList.arguments) { entry ->
            val viewModel: ChoiceListListViewModel = viewModel()
            RefreshOnResult(entry, viewModel::refresh)
            ChoiceListListScreen(
                onChoiceListClick = { navHostController.navigateDown(ChoiceListForm.editRoute(it.id, it.name)) },
                onAdd = { navHostController.navigateDown(ChoiceListForm.createRoute()) },
                viewModel = viewModel
            )
        }
        composable(route = ChoiceListForm.route, arguments = ChoiceListForm.arguments) {
            ChoiceListFormScreen(onDone = { navHostController.popWithRefresh() })
        }
        composable(route = TemplateList.route, arguments = TemplateList.arguments) { entry ->
            val viewModel: TemplateListViewModel = viewModel()
            RefreshOnResult(entry, viewModel::refresh)
            TemplateListScreen(
                onTemplateClick = { navHostController.navigateDown(TemplateDetail.createRoute(it.id, it.name)) },
                viewModel = viewModel
            )
        }
        composable(route = TemplateDetail.route, arguments = TemplateDetail.arguments) {
            TemplateDetailScreen(
                onDeleted = { navHostController.popWithRefresh() },
                onChanged = { navHostController.markPreviousForRefresh() }
            )
        }
        composable(route = Profile.route, arguments = Profile.arguments) {
            ProfileScreen(
                user = user,
                serverHost = ScreenshotMode.host(AuthStore.serverUrl?.toHttpUrlOrNull()?.host),
                onSignOut = appState::signOut
            )
        }
        composable(route = History.route, arguments = History.arguments) { entry ->
            val viewModel: HistoryViewModel = viewModel()
            RefreshOnResult(entry, viewModel::refresh)
            HistoryScreen(
                onOpen = { log ->
                    val route = when (log.shortClass) {
                        "Item" -> ItemDetail.createRoute(log.objectId, log.objectLabel)
                        "Collection" -> CollectionDetail.createRoute(log.objectId, log.objectLabel)
                        "Inventory" -> InventoryDetail.createRoute(log.objectId, log.objectLabel)
                        else -> null
                    }
                    route?.let { navHostController.navigateDown(it) }
                },
                viewModel = viewModel
            )
        }
        composable(route = InventoryList.route, arguments = InventoryList.arguments) { entry ->
            val viewModel: InventoryListViewModel = viewModel()
            RefreshOnResult(entry, viewModel::refresh)
            InventoryListScreen(
                onInventoryClick = { navHostController.navigateDown(InventoryDetail.createRoute(it.id, it.name)) },
                viewModel = viewModel
            )
        }
        composable(route = InventoryDetail.route, arguments = InventoryDetail.arguments) {
            InventoryDetailScreen(onDeleted = { navHostController.popWithRefresh() })
        }
        composable(route = Statistics.route, arguments = Statistics.arguments) {
            StatisticsScreen(statistics = visibleStatistics(features))
        }
        composable(route = WishlistList.route, arguments = WishlistList.arguments) { entry ->
            val viewModel: WishlistListViewModel = viewModel()
            RefreshOnResult(entry, viewModel::refresh)
            WishlistListScreen(
                onWishlistClick = { navHostController.navigateDown(WishlistDetail.createRoute(it.id, it.name)) },
                onAdd = { navHostController.navigateDown(WishlistForm.createRoute()) },
                viewModel = viewModel
            )
        }
        composable(route = WishlistDetail.route, arguments = WishlistDetail.arguments) { entry ->
            val viewModel: WishlistDetailViewModel = viewModel()
            RefreshOnResult(entry) {
                viewModel.refresh()
                navHostController.markPreviousForRefresh()
            }
            WishlistDetailScreen(
                onWishlistClick = { navHostController.navigateDown(WishlistDetail.createRoute(it.id, it.name)) },
                onWishClick = { navHostController.navigateDown(WishDetail.createRoute(it.id, it.name)) },
                onAddWish = { navHostController.navigateDown(WishForm.createRoute(it)) },
                onAddSubWishlist = { navHostController.navigateDown(WishlistForm.createRoute(it)) },
                onEdit = { navHostController.navigateDown(WishlistForm.editRoute(it)) },
                onDeleted = { navHostController.popWithRefresh() },
                viewModel = viewModel
            )
        }
        composable(route = WishDetail.route, arguments = WishDetail.arguments) { entry ->
            val viewModel: WishDetailViewModel = viewModel()
            RefreshOnResult(entry) {
                viewModel.refresh()
                navHostController.markPreviousForRefresh()
            }
            WishDetailScreen(
                onEdit = { navHostController.navigateDown(WishForm.editRoute(it.id)) },
                onDeleted = { navHostController.popWithRefresh() },
                viewModel = viewModel
            )
        }
        composable(route = WishForm.route, arguments = WishForm.arguments) {
            WishFormScreen(
                onSaved = { navHostController.popWithRefresh() },
                onImageChanged = { navHostController.markPreviousForRefresh() }
            )
        }
        composable(route = WishlistForm.route, arguments = WishlistForm.arguments) {
            WishlistFormScreen(
                onSaved = { navHostController.popWithRefresh() },
                onImageChanged = { navHostController.markPreviousForRefresh() }
            )
        }
        composable(route = AlbumList.route, arguments = AlbumList.arguments) { entry ->
            val viewModel: AlbumListViewModel = viewModel()
            RefreshOnResult(entry, viewModel::refresh)
            AlbumListScreen(
                onAlbumClick = { navHostController.navigateDown(AlbumDetail.createRoute(it.id, it.title)) },
                onAdd = { navHostController.navigateDown(AlbumForm.createRoute()) },
                viewModel = viewModel
            )
        }
        composable(route = AlbumDetail.route, arguments = AlbumDetail.arguments) { entry ->
            val viewModel: AlbumDetailViewModel = viewModel()
            RefreshOnResult(entry) {
                viewModel.refresh()
                navHostController.markPreviousForRefresh()
            }
            AlbumDetailScreen(
                onAlbumClick = { navHostController.navigateDown(AlbumDetail.createRoute(it.id, it.title)) },
                onAddPhoto = { navHostController.navigateDown(PhotoForm.createRoute(it)) },
                onEditPhoto = { navHostController.navigateDown(PhotoForm.editRoute(it.id)) },
                onAddSubAlbum = { navHostController.navigateDown(AlbumForm.createRoute(it)) },
                onEdit = { navHostController.navigateDown(AlbumForm.editRoute(it)) },
                onDeleted = { navHostController.popWithRefresh() },
                viewModel = viewModel
            )
        }
        composable(route = PhotoForm.route, arguments = PhotoForm.arguments) {
            PhotoFormScreen(
                onSaved = { navHostController.popWithRefresh() },
                onImageChanged = { navHostController.markPreviousForRefresh() }
            )
        }
        composable(route = AlbumForm.route, arguments = AlbumForm.arguments) {
            AlbumFormScreen(
                onSaved = { navHostController.popWithRefresh() },
                onImageChanged = { navHostController.markPreviousForRefresh() }
            )
        }
        composable(route = ItemForm.route, arguments = ItemForm.arguments) {
            ItemFormScreen(
                onSaved = { navHostController.popWithRefresh() },
                onImageChanged = { navHostController.markPreviousForRefresh() },
                showTags = features == null || Feature.TAGS in features
            )
        }
        composable(route = CollectionForm.route, arguments = CollectionForm.arguments) {
            CollectionFormScreen(
                onSaved = { navHostController.popWithRefresh() },
                onImageChanged = { navHostController.markPreviousForRefresh() }
            )
        }
    }
}

private fun NavHostController.navigateDown(route: String) = navigate(withTrail(route, currentBackStackEntry))
