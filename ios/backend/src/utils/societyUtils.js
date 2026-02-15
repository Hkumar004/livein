"use strict";

/**
 * Society-scoped validation and helpers.
 * Prevent cross-society access.
 * @module utils/societyUtils
 */

/**
 * Assert userId from payload matches auth.uid.
 * @param {string} authUid - context.auth.uid
 * @param {string} payloadUserId - userId from request body
 * @throws {Error} If mismatch
 */
function assertUserMatch(authUid, payloadUserId) {
  if (!authUid || authUid !== payloadUserId) {
    const err = new Error("User ID mismatch");
    err.code = "permission-denied";
    throw err;
  }
}

/**
 * Assert societyId is non-empty (used for path building).
 * @param {string} societyId
 * @throws {Error} If empty
 */
function assertSocietyId(societyId) {
  if (!societyId || typeof societyId !== "string" || !societyId.trim()) {
    throw new Error("societyId is required");
  }
}

module.exports = {
  assertUserMatch,
  assertSocietyId,
};
