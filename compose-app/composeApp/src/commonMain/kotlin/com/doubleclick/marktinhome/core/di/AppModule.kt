package com.doubleclick.marktinhome.core.di

import com.doubleclick.data.ChatSocket
import com.doubleclick.data.SessionRevoker
import com.doubleclick.data.SettingsManager
import com.doubleclick.data.createHttpClient
import com.doubleclick.data.createHttpClientSendFile
import com.doubleclick.marktinhome.deviceName
import com.doubleclick.marktinhome.getSettings
import com.doubleclick.data.remote.AuthApiService
import com.doubleclick.data.repo.AuthRepoImpl
import com.doubleclick.domain.repo.AuthRepo
import com.doubleclick.data.remote.CartApiService
import com.doubleclick.data.remote.CatalogApiService
import com.doubleclick.data.remote.OrderApiService
import com.doubleclick.data.repo.CartRepoImpl
import com.doubleclick.data.repo.OrderRepoImpl
import com.doubleclick.domain.repo.OrderRepo
import com.doubleclick.domain.usecase.OrderUseCase
import com.doubleclick.marktinhome.ui.user.screens.cart.CartViewModel
import com.doubleclick.marktinhome.ui.user.screens.cart.CheckoutViewModel
import com.doubleclick.domain.repo.CartRepo
import com.doubleclick.domain.usecase.CartUseCase
import com.doubleclick.marktinhome.ui.user.screens.favorites.FavoritesViewModel
import com.doubleclick.marktinhome.ui.user.screens.orders.MyOrdersViewModel
import com.doubleclick.marktinhome.ui.user.screens.orders.details.OrderDetailsViewModel
import com.doubleclick.marktinhome.ui.user.screens.orders.incoming.IncomingOrdersViewModel
import com.doubleclick.marktinhome.ui.user.screens.product.ProductViewModel
import com.doubleclick.marktinhome.ui.user.screens.product.comments.CommentsViewModel
import com.doubleclick.data.repo.CatalogRepoImpl
import com.doubleclick.domain.repo.CatalogRepo
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.marktinhome.ui.user.MainViewModel
import com.doubleclick.marktinhome.ui.user.screens.home.HomeViewModel
import com.doubleclick.marktinhome.ui.user.screens.products.CategoryProductsViewModel
import com.doubleclick.marktinhome.ui.user.screens.products.ProductListViewModel
import com.doubleclick.marktinhome.ui.user.screens.search.SearchViewModel
import com.doubleclick.domain.usecase.AuthUseCase
import com.doubleclick.marktinhome.ui.auth.forgot.ForgotPasswordViewModel
import com.doubleclick.marktinhome.ui.auth.login.LoginViewModel
import com.doubleclick.marktinhome.ui.auth.register.RegisterViewModel
import com.doubleclick.marktinhome.ui.onboarding.OnboardingViewModel
import com.doubleclick.data.remote.UploadApiService
import com.doubleclick.data.remote.UserApiService
import com.doubleclick.data.repo.UploadRepoImpl
import com.doubleclick.data.repo.UserRepoImpl
import com.doubleclick.domain.repo.UploadRepo
import com.doubleclick.domain.repo.UserRepo
import com.doubleclick.domain.usecase.UploadUseCase
import com.doubleclick.domain.usecase.UserUseCase
import com.doubleclick.marktinhome.ui.user.screens.profile.ProfileViewModel
import com.doubleclick.marktinhome.ui.user.screens.profile.editProfile.EditProfileViewModel
import com.doubleclick.data.remote.ChatApiService
import com.doubleclick.data.remote.LinkApiService
import com.doubleclick.data.remote.StoryApiService
import com.doubleclick.data.repo.ChatRepoImpl
import com.doubleclick.data.repo.LinkRepoImpl
import com.doubleclick.data.repo.StoryRepoImpl
import com.doubleclick.domain.repo.ChatRepo
import com.doubleclick.domain.repo.LinkRepo
import com.doubleclick.domain.repo.StoryRepo
import com.doubleclick.domain.usecase.ChatUseCase
import com.doubleclick.domain.usecase.LinkUseCase
import com.doubleclick.domain.usecase.StoryUseCase
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.ChatViewModel
import com.doubleclick.marktinhome.ui.user.screens.chat.conversations.ConversationsViewModel
import com.doubleclick.marktinhome.ui.user.screens.chat.users.ChatUsersViewModel
import com.doubleclick.marktinhome.ui.user.screens.chat.stories.StoriesRowViewModel
import com.doubleclick.marktinhome.ui.user.screens.chat.stories.viewer.StoryViewerViewModel
import com.doubleclick.data.remote.SellerApiService
import com.doubleclick.data.remote.AdminCatalogApiService
import com.doubleclick.data.remote.DashboardApiService
import com.doubleclick.data.repo.SellerRepoImpl
import com.doubleclick.data.repo.AdminCatalogRepoImpl
import com.doubleclick.data.repo.DashboardRepoImpl
import com.doubleclick.domain.repo.SellerRepo
import com.doubleclick.domain.repo.AdminCatalogRepo
import com.doubleclick.domain.repo.DashboardRepo
import com.doubleclick.domain.usecase.SellerUseCase
import com.doubleclick.marktinhome.ui.user.screens.selling.editor.ProductEditorViewModel
import com.doubleclick.marktinhome.ui.user.screens.dashboard.DashboardViewModel
import com.doubleclick.marktinhome.ui.user.screens.link.OpenLinkViewModel
import com.doubleclick.marktinhome.ui.user.screens.qr.scan.ScanQrViewModel
import com.doubleclick.marktinhome.ui.user.screens.selling.mine.MyProductsViewModel
import com.doubleclick.domain.usecase.AdminCatalogUseCase
import com.doubleclick.domain.usecase.DashboardUseCase
import com.doubleclick.marktinhome.ui.user.screens.admin.ads.AdminAdsViewModel
import com.doubleclick.marktinhome.ui.user.screens.admin.categories.AdminCategoriesViewModel
import com.doubleclick.marktinhome.ui.user.screens.admin.form.AdminItemFormViewModel
import com.doubleclick.marktinhome.ui.user.screens.admin.trademarks.AdminTrademarksViewModel
import com.doubleclick.data.remote.GroupApiService
import com.doubleclick.data.repo.GroupRepoImpl
import com.doubleclick.domain.repo.GroupRepo
import com.doubleclick.domain.usecase.GroupUseCase
import com.doubleclick.marktinhome.ui.user.screens.groups.list.GroupsViewModel
import com.doubleclick.marktinhome.ui.user.screens.groups.create.CreateGroupViewModel
import com.doubleclick.marktinhome.ui.user.screens.groups.group.GroupViewModel
import com.doubleclick.marktinhome.ui.user.screens.groups.group.edit.EditGroupViewModel
import com.doubleclick.marktinhome.ui.user.screens.groups.post.PostEditorViewModel
import com.doubleclick.marktinhome.ui.user.screens.groups.post.detail.PostViewModel
import io.ktor.client.HttpClient
import org.koin.core.context.startKoin
import org.koin.core.logger.Level
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Qualifier of the multipart upload client: `get<HttpClient>(SEND_FILE_CLIENT)`. */
val SEND_FILE_CLIENT = named("sendFile")

val appModule = module {

    single<SettingsManager> {
        SettingsManager(getSettings())
    }
    single<HttpClient> {
        createHttpClient(get())
    }
    single<HttpClient>(SEND_FILE_CLIENT) {
        createHttpClientSendFile(get())
    }
    single { AuthApiService(get()) }
    single<AuthRepo> { AuthRepoImpl(get()) }
    single { AuthUseCase(get()) }
    factory { LoginViewModel(get(), get(), deviceName()) }
    factory { RegisterViewModel(get(), get()) }
    factory { ForgotPasswordViewModel(get()) }
    factory { OnboardingViewModel(get()) }
    single { CatalogApiService(get()) }
    single<CatalogRepo> { CatalogRepoImpl(get()) }
    single { CatalogUseCase(get()) }
    factory { MainViewModel(get()) }
    factory { HomeViewModel(get()) }
    factory { params -> ProductListViewModel(get(), params.get()) }
    factory { params -> CategoryProductsViewModel(get(), params.get()) }
    factory { SearchViewModel(get()) }
    single { CartApiService(get()) }
    single<CartRepo> { CartRepoImpl(get()) }
    single { CartUseCase(get()) }
    factory { CartViewModel(get()) }
    single { OrderApiService(get()) }
    single<OrderRepo> { OrderRepoImpl(get()) }
    single { OrderUseCase(get()) }
    factory { CheckoutViewModel(get(), get()) }
    factory { params -> ProductViewModel(get(), get(), get(), get(), params.get()) }
    factory { params -> CommentsViewModel(get(), params.get()) }
    factory { FavoritesViewModel(get()) }
    factory { MyOrdersViewModel(get()) }
    factory { IncomingOrdersViewModel(get()) }
    factory { params -> OrderDetailsViewModel(get(), params.get(), params.get()) }
    single { UserApiService(get()) }
    single<UserRepo> { UserRepoImpl(get()) }
    single { UserUseCase(get()) }
    // Uploads go through the multipart client.
    single { UploadApiService(get<HttpClient>(SEND_FILE_CLIENT)) }
    single<UploadRepo> { UploadRepoImpl(get()) }
    single { UploadUseCase(get()) }
    single { SessionRevoker(get()) }
    factory { ProfileViewModel(get(), get(), get()) }
    factory { EditProfileViewModel(get(), get()) }
    // One live socket for the app; ChatSocketLifecycle opens it while signed in and in the foreground.
    single { ChatSocket(get()) }
    single { ChatApiService(get()) }
    single<ChatRepo> { ChatRepoImpl(get(), get()) }
    single { ChatUseCase(get()) }
    single { LinkApiService(get()) }
    single<LinkRepo> { LinkRepoImpl(get()) }
    single { LinkUseCase(get()) }
    factory { ConversationsViewModel(get()) }
    factory { ChatUsersViewModel(get()) }
    factory { ScanQrViewModel(get(), get()) }
    factory { params -> OpenLinkViewModel(get(), get(), params.get(), params.get()) }
    factory { params -> ChatViewModel(get(), get(), get(), params.get()) }
    single { StoryApiService(get()) }
    single<StoryRepo> { StoryRepoImpl(get()) }
    single { StoryUseCase(get()) }
    factory { StoriesRowViewModel(get(), get(), get()) }
    factory { params -> StoryViewerViewModel(get(), params.get()) }
    single { GroupApiService(get()) }
    single<GroupRepo> { GroupRepoImpl(get()) }
    single { GroupUseCase(get()) }
    factory { GroupsViewModel(get()) }
    factory { CreateGroupViewModel(get(), get()) }
    factory { params -> GroupViewModel(get(), params.get()) }
    factory { params -> EditGroupViewModel(get(), get(), params.get()) }
    // The group id, then the post being edited (null for a new one).
    factory { params -> PostEditorViewModel(get(), get(), params.get(), params.getOrNull()) }
    factory { params -> PostViewModel(get(), params.get()) }
    single { SellerApiService(get()) }
    single<SellerRepo> { SellerRepoImpl(get()) }
    single { SellerUseCase(get()) }
    factory { MyProductsViewModel(get(), get()) }
    // The product being edited (null for a new one).
    factory { params -> ProductEditorViewModel(get(), get(), get(), params.getOrNull()) }
    single { AdminCatalogApiService(get()) }
    single<AdminCatalogRepo> { AdminCatalogRepoImpl(get()) }
    single { AdminCatalogUseCase(get()) }
    factory { DashboardViewModel(get()) }
    factory { AdminCategoriesViewModel(get(), get()) }
    factory { AdminTrademarksViewModel(get(), get()) }
    factory { AdminAdsViewModel(get(), get()) }
    // The kind, the item being edited (null for a new one) and the parent a new sub-category starts with (null).
    factory { params -> AdminItemFormViewModel(get(), get(), get(), params[0], params[1], params[2]) }
    single { DashboardApiService(get()) }
    single<DashboardRepo> { DashboardRepoImpl(get()) }
    single { DashboardUseCase(get()) }
    // Per feature, in this order (see ResturantKMP):
    // single { XApiService(get()) }
    // single<XRepo> { XRepoImpl(get()) }
    // single { XUseCase(get()) }
    // factory { XViewModel(get()) }
}

fun initializeKoin() {
    // Idempotent: more than one entry point may start Koin.
    if (org.koin.mp.KoinPlatform.getKoinOrNull() != null) return
    startKoin {
        printLogger(Level.DEBUG)
        modules(appModule)
    }
}
