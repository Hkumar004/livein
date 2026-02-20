"use strict";

/**
 * Environment and runtime config.
 * In 2nd gen, functions.config() is not available; use params (see razorpayParams.js) or
 * CLOUD_RUNTIME_CONFIG / env vars.
 * @module config/environment
 */

/**
 * Get Razorpay key_id and key_secret.
 * @param {object} [override] - If provided with keyId and keySecret, use these (from params in 2nd gen).
 * @returns {{ keyId: string, keySecret: string }}
 */
function getRazorpayConfig(override) {
  if (override && typeof override.keySecret === "string" && override.keySecret.length > 0) {
    return {
      keyId: (override.keyId && String(override.keyId)) || "",
      keySecret: override.keySecret,
    };
  }

  // 2nd gen: prefer env vars (secret_environment_variables are injected as RAZORPAY_KEY_ID, RAZORPAY_KEY_SECRET).
  if (process.env.K_CONFIGURATION) {
    const fromEnv = {
      keyId: process.env.RAZORPAY_KEY_ID || "",
      keySecret: process.env.RAZORPAY_KEY_SECRET || "",
    };
    if (fromEnv.keySecret) return fromEnv;
    try {
      const parsed = process.env.CLOUD_RUNTIME_CONFIG && JSON.parse(process.env.CLOUD_RUNTIME_CONFIG);
      const r = parsed?.razorpay || {};
      if (r.key_secret) {
        return {
          keyId: (r.key_id && String(r.key_id)) || "",
          keySecret: String(r.key_secret),
        };
      }
    } catch {
      // ignore
    }
    return fromEnv;
  }

  try {
    const config = require("firebase-functions").config();
    const razorpay = config.razorpay || {};
    return {
      keyId: razorpay.key_id || process.env.RAZORPAY_KEY_ID || "",
      keySecret: razorpay.key_secret || process.env.RAZORPAY_KEY_SECRET || "",
    };
  } catch {
    return {
      keyId: process.env.RAZORPAY_KEY_ID || "",
      keySecret: process.env.RAZORPAY_KEY_SECRET || "",
    };
  }
}

module.exports = {
  getRazorpayConfig,
};
