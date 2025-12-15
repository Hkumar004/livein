package com.livein.tenant.data.session

/**
 * SessionGatekeeper encapsulates the decision logic for what should happen
 * on app launch based on the current auth state and profile creation flag.
 *
 * IMPORTANT:
 * - This class MUST NOT perform navigation.
 * - This class MUST NOT change any existing behavior.
 * - It only returns a decision that MainActivity acts upon.
 */
object SessionGatekeeper {

    sealed class LaunchAction {
        /**
         * User is logged in and profile is created – MainActivity should
         * verify status from database and continue normal flow.
         */
        data class VerifyUserStatus(val uid: String) : LaunchAction()

        /**
         * User is not logged in or profile not created – MainActivity should
         * navigate to the Login fragment and hide the loading state.
         */
        object ShowLogin : LaunchAction()

        /**
         * No action required (reserved for future cases if needed).
         * Currently unused but kept for completeness and clarity.
         */
        object NoOp : LaunchAction()
    }

    /**
     * Decide what MainActivity should do on launch when there is no
     * notification-specific navigation.
     *
     * This is a direct extraction of the existing logic:
     *
     * if (currentUser != null && isProfileCreated) {
     *     verifyUserStatusAndNavigate(currentUser.uid)
     * } else {
     *     navigateTo(LoginFragment)
     * }
     */
    fun decideOnLaunch(
        currentUserUid: String?,
        isProfileCreated: Boolean
    ): LaunchAction {
        return if (currentUserUid != null && isProfileCreated) {
            LaunchAction.VerifyUserStatus(currentUserUid)
        } else {
            LaunchAction.ShowLogin
        }
    }
}


