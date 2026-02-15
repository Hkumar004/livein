"use strict";

/**
 * Role validation middleware. Use when an endpoint is role-specific.
 * Fetches user from DB; ensure users/{uid} has role field.
 * @module middleware/requireRole
 */

const { HttpsError } = require("firebase-functions/v2/https");
const { db } = require("../config/firebase");

/**
 * Wrap handler to require user to have one of the allowed roles.
 * @param {function(object): Promise<any>} handler
 * @param {string[]} allowedRoles - e.g. ['homemaker', 'delivery_partner']
 * @returns {function(object): Promise<any>}
 */
function requireRole(handler, allowedRoles = []) {
  return async (request) => {
    const uid = request?.auth?.uid;
    if (!uid) {
      throw new HttpsError("unauthenticated", "User must be logged in");
    }
    const userSnap = await db.ref(`users/${uid}`).once("value");
    const user = userSnap.val();
    const role = (user?.role || "").toString().trim().toLowerCase();
    if (!allowedRoles.includes(role)) {
      throw new HttpsError("permission-denied", "Insufficient role");
    }
    return handler(request);
  };
}

module.exports = {
  requireRole,
};
