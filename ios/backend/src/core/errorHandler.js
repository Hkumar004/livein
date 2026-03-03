"use strict";

/**
 * Centralized error handling and HttpsError mapping.
 * All callable errors should go through this so clients get consistent codes.
 * @module core/errorHandler
 */

const { HttpsError } = require("firebase-functions/v2/https");

/**
 * Map internal errors to Firebase HttpsError for callables.
 * @param {Error} err - Caught error.
 * @param {object} options - { code?: string, message?: string } override.
 * @throws {HttpsError}
 */
function throwHttpsError(err, options = {}) {
  const code = options.code || "internal";
  const message = options.message || err?.message || "An error occurred";

  if (err instanceof HttpsError) {
    throw err;
  }

  // Map known patterns
  if (err?.message?.includes("unauthenticated") || err?.code === "unauthenticated") {
    throw new HttpsError("unauthenticated", options.message || "User must be logged in");
  }
  if (err?.message?.includes("permission") || err?.code === "permission-denied") {
    throw new HttpsError("permission-denied", options.message || err.message);
  }
  if (err?.message?.includes("invalid") || err?.code === "invalid-argument") {
    throw new HttpsError("invalid-argument", options.message || err.message);
  }
  if (err?.code === "failed-precondition") {
    throw new HttpsError("failed-precondition", options.message || err.message);
  }
  if (err?.message?.includes("signature") || err?.code === "data-loss") {
    throw new HttpsError("data-loss", options.message || "Payment verification failed");
  }

  throw new HttpsError(code, message, err);
}

/**
 * Log error in a structured way (no spam).
 * @param {string} context - e.g. "createOrder", "verifyMessPayment".
 * @param {Error} err - Error object.
 * @param {object} meta - Optional extra fields for logs.
 */
function logError(context, err, meta = {}) {
  // Prefer Razorpay error description when present so we can see real reason in logs.
  const razorpayMessage = err?.error && typeof err.error === "object" ? err.error.description : undefined;
  const payload = {
    context,
    message: razorpayMessage || err?.message,
    code: err?.code || err?.error?.code,
    ...meta,
  };
  console.error(JSON.stringify({ level: "error", ...payload }));
}

/**
 * Detailed info log for Cloud Functions (entry, steps, success).
 * @param {string} context - Function name, e.g. "verifyInstantFoodPayment".
 * @param {string} message - Short description.
 * @param {object} meta - Optional key fields (uid, orderId, societyId, etc.). No secrets.
 */
function logInfo(context, message, meta = {}) {
  console.log(JSON.stringify({ level: "info", context, message, ...meta }));
}

module.exports = {
  throwHttpsError,
  logError,
  logInfo,
};
