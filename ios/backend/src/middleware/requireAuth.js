"use strict";

/**
 * Auth middleware for callables. Ensures request.auth exists.
 * @module middleware/requireAuth
 */

const { HttpsError } = require("firebase-functions/v2/https");

/**
 * Wrap a callable handler to require authenticated user.
 * @param {function(object): Promise<any>} handler - (request) => result
 * @returns {function(object): Promise<any>}
 */
function requireAuth(handler) {
  return async (request) => {
    if (!request?.auth?.uid) {
      throw new HttpsError("unauthenticated", "User must be logged in");
    }
    return handler(request);
  };
}

module.exports = {
  requireAuth,
};
