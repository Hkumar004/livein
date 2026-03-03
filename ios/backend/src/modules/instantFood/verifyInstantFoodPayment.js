"use strict";

/**
 * Verify Razorpay payment for Instant Food and create order (CF writes all paths).
 * Input: { razorpay_order_id, razorpay_payment_id, razorpay_signature, orderPayload }
 * orderPayload: { societyId, userId, items, totalAmount, deliveryTime }
 * Output: { success: true, orderId }
 * @module modules/instantFood/verifyInstantFoodPayment
 */

const { getRazorpayConfig } = require("../../config/environment");
const { verifyRazorpaySignature, requireKeys } = require("../../utils/validationUtils");
const { assertUserMatch } = require("../../utils/societyUtils");
const { createInstantOrder } = require("./createInstantOrder");
const { throwHttpsError, logError, logInfo } = require("../../core/errorHandler");
const { db } = require("../../config/firebase");
const { DB_PATHS } = require("../../config/constants");

/**
 * Idempotency check: if an order already exists for this payment id, return its orderId.
 * @param {string} paymentId
 * @returns {Promise<string|null>}
 */
async function findExistingOrderIdByPaymentId(paymentId) {
  if (!paymentId) return null;
  const snap = await db
    .ref(DB_PATHS.INSTANT_FOOD_ORDERS)
    .orderByChild("razorpay_payment_id")
    .equalTo(paymentId)
    .limitToFirst(1)
    .once("value");
  if (!snap.exists()) return null;
  const val = snap.val();
  const keys = Object.keys(val || {});
  if (!keys.length) return null;
  return keys[0];
}

async function verifyAndCreateOrder(authUid, data, razorpayConfigOverride) {
  const { razorpay_order_id, razorpay_payment_id, razorpay_signature, orderPayload } = data || {};

  requireKeys(data || {}, ["razorpay_order_id", "razorpay_payment_id", "razorpay_signature", "orderPayload"]);
  const payload = orderPayload;
  if (!payload?.societyId || !payload?.userId) {
    throw new Error("orderPayload.societyId and orderPayload.userId required");
  }
  assertUserMatch(authUid, payload.userId);

  const config = getRazorpayConfig(razorpayConfigOverride);
  logInfo("verifyInstantFoodPayment", "config_loaded", {
    uid: authUid || null,
    hasKeyId: !!config.keyId,
    hasKeySecret: !!config.keySecret,
  });
  if (!config.keySecret) {
    const err = new Error("Razorpay config missing");
    err.code = "internal";
    throw err;
  }

  const orderIdFromRazorpay = String(razorpay_order_id).trim();
  const paymentId = String(razorpay_payment_id).trim();
  const signature = String(razorpay_signature).trim();

  const ok = verifyRazorpaySignature(orderIdFromRazorpay, paymentId, signature, config.keySecret);
  if (!ok) {
    const err = new Error("Invalid signature");
    err.code = "data-loss";
    throw err;
  }

  // Idempotency: if an order already exists for this payment id, just return it.
  const existingOrderId = await findExistingOrderIdByPaymentId(paymentId);
  if (existingOrderId) {
    logInfo("verifyInstantFoodPayment", "idempotent_hit", {
      uid: authUid || null,
      existingOrderId,
      razorpay_payment_id,
    });
    return { success: true, orderId: existingOrderId };
  }

  // Pass razorpay_order_id into the order so the client can display it as "Razorpay order"
  const enrichedPayload = { ...payload, razorpay_order_id: orderIdFromRazorpay };
  const result = await createInstantOrder(enrichedPayload, paymentId, orderIdFromRazorpay);
  logInfo("verifyInstantFoodPayment", "order_created", {
    uid: authUid || null,
    orderId: result.orderId,
  });
  return { success: true, orderId: result.orderId };
}

async function handleVerifyInstantFoodPayment(request, razorpayConfig) {
  const uid = request?.auth?.uid;
  logInfo("verifyInstantFoodPayment", "started", { uid: uid || null });
  try {
    if (!uid) throw new Error("User must be logged in");
    const result = await verifyAndCreateOrder(uid, request.data, razorpayConfig);
    logInfo("verifyInstantFoodPayment", "success", { uid, orderId: result?.orderId });
    return result;
  } catch (err) {
    logError("verifyInstantFoodPayment", err, { uid: request?.auth?.uid });
    throwHttpsError(err);
  }
}

module.exports = {
  verifyAndCreateOrder,
  handleVerifyInstantFoodPayment,
};

