"use strict";

/**
 * Order and payment payload helpers.
 * @module utils/orderUtils
 */

/**
 * Normalize FCM token from stored value (object with .token or plain string).
 * @param {string | object} tokenOrObj - user_tokens value
 * @returns {string | null}
 */
function getFcmToken(tokenOrObj) {
  if (!tokenOrObj) return null;
  if (typeof tokenOrObj === "string" && tokenOrObj.trim()) return tokenOrObj.trim();
  if (typeof tokenOrObj === "object" && tokenOrObj.token) return tokenOrObj.token;
  return null;
}

/**
 * Detect platform from token storage for notification payload (iOS needs apns/aps).
 * @param {object} tokenData - user_tokens/{societyId}/{userId} value
 * @returns {'ios' | 'android'}
 */
function getPlatformFromTokenData(tokenData) {
  if (!tokenData || typeof tokenData !== "object") return "android";
  const p = (tokenData.platform || "").toString().toLowerCase();
  return p === "ios" ? "ios" : "android";
}

module.exports = {
  getFcmToken,
  getPlatformFromTokenData,
};
