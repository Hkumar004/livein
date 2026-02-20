package com.livein.tenant.core.navigation

/**
 * RoleRouter converts raw role/status strings into a normalized structure and decides whether login
 * is allowed. It does not perform navigation or any Firebase/database access.
 *
 * Behavior is identical to existing logic: canLogin = status == "Approved" || role in {tenant,
 * owner, chef, homemaker, delivery_partner}
 */
object RoleRouter {

    data class RoleResolution(val roleLower: String, val statusRaw: String, val canLogin: Boolean)

    fun resolve(roleRaw: String, statusRaw: String): RoleResolution {
        val roleLower = roleRaw.trim().lowercase()
        val status = statusRaw
        val canLogin =
                status.equals("Approved", ignoreCase = true) ||
                        roleLower == "tenant" ||
                        roleLower == "owner" ||
                        roleLower == "chef" ||
                        roleLower == "homemaker" ||
                        roleLower == "delivery_partner"

        return RoleResolution(roleLower = roleLower, statusRaw = status, canLogin = canLogin)
    }
}
