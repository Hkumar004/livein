package com.livein.tenant.core.navigation

import android.view.View


sealed class Destination {
    object LoginFragment : Destination()
    object RegisterFragment : Destination()
    object AccountSetupFragment : Destination()
    object AccountUpdateFragment : Destination()
    object AccountApprovalFragment : Destination()
    object HomeFragment : Destination()
    object CommunityFragment : Destination()
    object BookingsFragment : Destination()
    object PollsFragment : Destination()
    object BillsFragment : Destination()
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
}

interface AppNavigator {
    fun navigateTo(destination: Destination, sharedElements: Map<View, String>? = null)
}