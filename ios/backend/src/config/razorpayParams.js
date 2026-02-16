"use strict";

/**
 * Razorpay config via Firebase 2nd gen params (defineSecret).
 * Required for payment callables when functions.config() is not available (2nd gen).
 * Set secrets: firebase functions:secrets:set RAZORPAY_KEY_ID
 *              firebase functions:secrets:set RAZORPAY_KEY_SECRET
 * @module config/razorpayParams
 */

const { defineSecret } = require("firebase-functions/params");

const razorpayKeyId = defineSecret("RAZORPAY_KEY_ID");
const razorpayKeySecret = defineSecret("RAZORPAY_KEY_SECRET");

/** Secrets array to pass to onCall({ secrets: razorpayParamSecrets }) */
const razorpayParamSecrets = [razorpayKeyId, razorpayKeySecret];

/**
 * Call from inside a callable that has secrets: razorpayParamSecrets.
 * @returns {{ keyId: string, keySecret: string }}
 */
function getRazorpayConfigFromParams() {
  return {
    keyId: razorpayKeyId.value(),
    keySecret: razorpayKeySecret.value(),
  };
}

module.exports = {
  razorpayKeyId,
  razorpayKeySecret,
  razorpayParamSecrets,
  getRazorpayConfigFromParams,
};
