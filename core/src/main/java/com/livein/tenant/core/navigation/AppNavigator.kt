package com.livein.tenant.core.navigation

import android.view.View


sealed class Destination {
    object LoginFragment : Destination()
    data class RegisterFragment(val role: String? = null) : Destination()
    object AccountSetupFragment : Destination()
    object AccountUpdateFragment : Destination()
    object AccountApprovalFragment : Destination()
    object HomeFragment : Destination()
    object CommunityFragment : Destination()
    object LocalShops : Destination() // Entry point tab - navigates to ShopCategories
    object CityShops : Destination() // Entry point tab - navigates to ShopCategories
    data class ShopCategories(val filterType: String) : Destination() // Category grid screen
    data class ExploreShops(val filterType: String, val category: String) : Destination() // Filtered shop list
    object BookingsFragment : Destination()
    object PollsFragment : Destination()
    object BillsFragment : Destination()
    object FestivalBillsFragment : Destination()
    object EventDetailsFragment : Destination()
    object SettingsFragment : Destination()
    object PayBillsFragment : Destination()
    object NotificationsFragment : Destination()
    object VisitorsFragment : Destination()
    object BookedFacilitiesFragment : Destination()
    object AttendingEventsFragment : Destination()
    object SearchResultFragment : Destination()
    object HelpDeskFragment : Destination()
    object DailyHelpFragment : Destination()
    object VehiclesParkedFragment : Destination()
    object SocietyResidentsFragment : Destination()
    object LocalDirectoryFragment : Destination()
    object EmergencyNumbersFragment : Destination()
    object NewPostFragment : Destination()
    object PostDetailsFragment : Destination()
    data class CreateShopFragment(val shopType: String = "society_shop") : Destination()
    object MyShopOwner : Destination()
    data class ShopOrders(val shopId: String) : Destination()
    data class ShopOrderDetails(val shopId: String, val orderId: String) : Destination()
    object CustomerOrders : Destination()
    object Cart : Destination()
    object EditShop : Destination()
    data class AddEditProduct(val shopId: String, val productId: String? = null) : Destination()
    data class ProductList(val shopId: String) : Destination()
    data class ProductDetails(val shopId: String, val productId: String) : Destination()
    object RequestFoodFragment : Destination()

    object SocialFeedFragment : Destination()
    object CreatePostFragment : Destination()
    data class PostDetailFragment(val postId: String) : Destination()
    object ProfileFragment : Destination()

    // New roles
    object HomemakerRegisterFragment : Destination()
    object DeliveryPartnerRegisterFragment : Destination()
    object HomemakerHomeFragment : Destination()
    object DeliveryPartnerHomeFragment : Destination()
    object SubscriptionFragment : Destination()
    object MessMenuFragment : Destination()
}

interface AppNavigator {
    fun navigateTo(destination: Destination, sharedElements: Map<View, String>? = null)
}