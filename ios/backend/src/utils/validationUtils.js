"use strict";

/**
 * Input validation helpers. Sanitize and reject malformed requests.
 * @module utils/validationUtils
 */

/**
 * Ensure string is non-empty after trim.
 * @param {*} value - Input.
 * @param {string} name - Field name for error.
 * @returns {string}
 * @throws {Error} If empty or not string.
 */
function requireNonEmptyString(value, name = "field") {
  if (value == null) {
    throw new Error(`${name} is required`);
  }
  const s = String(value).trim();
  if (!s) {
    throw new Error(`${name} cannot be empty`);
  }
  return s;
}

/**
 * Ensure object has required string keys.
 * @param {object} obj - Input object.
 * @param {string[]} keys - Required keys.
 * @throws {Error} If any key missing or empty.
 */
function requireKeys(obj, keys) {
  if (!obj || typeof obj !== "object") {
    throw new Error("Invalid payload");
  }
  for (const key of keys) {
    const v = obj[key];
    if (v == null || (typeof v === "string" && !v.trim())) {
      throw new Error(`Missing or empty: ${key}`);
    }
  }
}

/**
 * Validate Razorpay signature (HMAC SHA256).
 * @param {string} orderId - Razorpay order id.
 * @param {string} paymentId - Razorpay payment id.
 * @param {string} signature - Client-provided signature.
 * @param {string} keySecret - Razorpay key secret.
 * @returns {boolean}
 */
function verifyRazorpaySignature(orderId, paymentId, signature, keySecret) {
  const crypto = require("crypto");
  const expected = crypto
    .createHmac("sha256", keySecret)
    .update(`${orderId}|${paymentId}`)
    .digest("hex");
  return expected === signature;
}

module.exports = {
  requireNonEmptyString,
  requireKeys,
  verifyRazorpaySignature,
};
