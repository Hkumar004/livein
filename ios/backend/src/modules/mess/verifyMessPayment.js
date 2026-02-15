"use strict";

/**
 * Verify Razorpay payment and write mess subscription to Realtime DB.
 * Logic extracted from Android backend; no behaviour change.
 * Path: mess_subscriptions/{societyId}/{userId}/{pushId}
 * Input: { razorpay_order_id, razorpay_payment_id, razorpay_signature, subscriptionData }
 * subscriptionData: { userId, societyId, childInfo, parentInfo, plan?, startDate?, endDate?, amount?, ... }
 * @module modules/mess/verifyMessPayment
 */

const admin = require("firebase-admin");
const { db } = require("../../config/firebase");
const { DB_PATHS } = require("../../config/constants");
const { getRazorpayConfig } = require("../../config/environment");
const { verifyRazorpaySignature, requireKeys } = require("../../utils/validationUtils");
const { assertUserMatch } = require("../../utils/societyUtils");
const { throwHttpsError, logError, logInfo } = require("../../core/errorHandler");

/**
 * Validate subscriptionData for mess: childInfo.name, parentInfo.phoneNumber required.
 * @param {object} subscriptionData
 */
function validateMessSubscriptionData(subscriptionData) {
  if (!subscriptionData || typeof subscriptionData !== "object") {
    throw new Error("subscriptionData is required");
  }
  const { userId, societyId, childInfo, parentInfo } = subscriptionData;
  if (!userId || !societyId) {
    throw new Error("userId and societyId required");
  }
  if (!childInfo || !childInfo.name) {
    throw new Error("Missing child or parent info");
  }
  if (!parentInfo || !parentInfo.phoneNumber) {
    throw new Error("Missing child or parent info");
  }
}

/**
 * Verify signature and write mess subscription.
 * @param {string} authUid - request.auth.uid
 * @param {object} data - Full callable data
 * @param {object} [razorpayConfigOverride] - From params in 2nd gen (keyId, keySecret).
 * @returns {Promise<{ success: true }>}
 */
async function verifyAndWriteMessSubscription(authUid, data, razorpayConfigOverride) {
  const {
    razorpay_order_id,
    razorpay_payment_id,
    razorpay_signature,
    subscriptionData,
  } = data || {};

  requireKeys(data || {}, ["razorpay_order_id", "razorpay_payment_id", "razorpay_signature", "subscriptionData"]);
  validateMessSubscriptionData(subscriptionData);

  const { userId, societyId } = subscriptionData;
  assertUserMatch(authUid, userId);

  const config = getRazorpayConfig(razorpayConfigOverride);
  if (!config.keySecret) {
    throw new Error("Razorpay is not configured");
  }

  const orderId = String(razorpay_order_id).trim();
  const paymentId = String(razorpay_payment_id).trim();
  const signature = String(razorpay_signature).trim();

  const ok = verifyRazorpaySignature(orderId, paymentId, signature, config.keySecret);
  if (!ok) {
    const err = new Error("Invalid signature");
    err.code = "data-loss";
    throw err;
  }

  const payload = {
    ...subscriptionData,
    razorpay_payment_id: paymentId,
    razorpay_order_id: orderId,
    status: "active",
    updatedAt: admin.database.ServerValue.TIMESTAMP,
  };

  const path = `${DB_PATHS.MESS_SUBSCRIPTIONS}/${societyId}/${userId}`;
  const ref = db.ref(path).push();
  await ref.set(payload);

  return { success: true };
}

/**
 * Callable entry: verify + write mess subscription.
 * @param {object} request - { auth, data }
 * @param {object} [razorpayConfig] - From params in 2nd gen (keyId, keySecret).
 */
async function handleVerifyMessPayment(request, razorpayConfig) {
  const uid = request?.auth?.uid;
  logInfo("verifyRazorpayPaymentV2", "invoked", { uid: uid || null });
  try {
    if (!uid) {
      throw new Error("User must be logged in");
    }
    const result = await verifyAndWriteMessSubscription(uid, request.data, razorpayConfig);
    logInfo("verifyRazorpayPaymentV2", "success", { uid });
    return result;
  } catch (err) {
    logError("verifyMessPayment", err, { uid: request?.auth?.uid });
    throwHttpsError(err);
  }
}

module.exports = {
  verifyAndWriteMessSubscription,
  handleVerifyMessPayment,
};
