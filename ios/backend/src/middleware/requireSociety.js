"use strict";

/**
 * Society validation: ensure user's societyId matches the one in payload/path.
 * Use after requireAuth when action is society-scoped.
 * @module middleware/requireSociety
 */

const { HttpsError } = require("firebase-functions/v2/https");
const { db } = require("../config/firebase");

/**
 * Wrap handler to require payload societyId to match user's societyId in users/{uid}.
 * @param {function(object): Promise<any>} handler
 * @returns {function(object): Promise<any>}
 */
function requireSociety(handler) {
  return async (request) => {
    const uid = request?.auth?.uid;
    if (!uid) {
      throw new HttpsError("unauthenticated", "User must be logged in");
    }
    const userSnap = await db.ref(`users/${uid}`).once("value");
    const user = userSnap.val();
    const userSocietyId = (user?.societyId || "").toString().trim();
    const payloadSocietyId = (request?.data?.societyId ?? request?.data?.subscriptionData?.societyId ?? "").toString().trim();
    if (payloadSocietyId && userSocietyId && payloadSocietyId !== userSocietyId) {
      throw new HttpsError("permission-denied", "Society mismatch");
    }
    return handler(request);
  };
}

module.exports = {
  requireSociety,
};
