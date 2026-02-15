"use strict";

/**
 * Centralized response shape for callable functions.
 * Use for success and error payloads so clients get consistent JSON.
 * @module core/responseBuilder
 */

/**
 * Build success response for callable.
 * @param {object} data - Payload to return (e.g. { orderId, success }).
 * @returns {object} Shape suitable for return from onCall.
 */
function success(data = {}) {
  return { success: true, ...data };
}

/**
 * Build error payload (for logging or non-HttpsError responses).
 * Do not use for throwing; use errorHandler.throwHttpsError for that.
 * @param {string} code - Error code.
 * @param {string} message - User-facing message.
 * @returns {object} { success: false, error: { code, message } }.
 */
function error(code, message) {
  return {
    success: false,
    error: { code, message },
  };
}

module.exports = {
  success,
  error,
};
