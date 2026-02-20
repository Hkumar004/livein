"use strict";

/**
 * Razorpay config via Firebase 2nd gen params (defineSecret).
 * Required for payment callables when functions.config() is not available (2nd gen).
 * Set secrets: firebase functions:secrets:set RAZORPAY_KEY_ID
 *              firebase functions:secrets:set RAZORPAY_KEY_SECRET
 * @module config/razorpayParams
 */

const { defineSecret } = require("firebase-functions/params");
const { getRazorpayConfig } = require("./environment");

const razorpayKeyId = defineSecret("RAZORPAY_KEY_ID");
const razorpayKeySecret = defineSecret("RAZORPAY_KEY_SECRET");

/** Secrets array to pass to onCall({ secrets: razorpayParamSecrets }) */
const razorpayParamSecrets = [razorpayKeyId, razorpayKeySecret];

/**
 * Get Razorpay config from params (secrets) or fallback to env (secret_environment_variables).
 * Call from inside a callable that has secrets: razorpayParamSecrets.
 * @returns {{ keyId: string, keySecret: string }}
 */
function getRazorpayConfigFromParams() {
  try {
    const fromParams = {
      keyId: razorpayKeyId.value(),
      keySecret: razorpayKeySecret.value(),
    };
    if (fromParams.keySecret && fromParams.keySecret.length > 0) {
      return fromParams;
    }
  } catch {
    // params .value() may not be set when secrets are injected as env vars
  }
  return getRazorpayConfig();
}

module.exports = {
  razorpayKeyId,
  razorpayKeySecret,
  razorpayParamSecrets,
  getRazorpayConfigFromParams,
};
