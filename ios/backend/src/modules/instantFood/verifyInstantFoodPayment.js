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

async function verifyAndCreateOrder(authUid, data) {
  const { razorpay_order_id, razorpay_payment_id, razorpay_signature, orderPayload } = data || {};

  requireKeys(data || {}, ["razorpay_order_id", "razorpay_payment_id", "razorpay_signature", "orderPayload"]);
  const payload = orderPayload;
  if (!payload?.societyId || !payload?.userId) {
    throw new Error("orderPayload.societyId and orderPayload.userId required");
  }
  assertUserMatch(authUid, payload.userId);

  const config = getRazorpayConfig(razorpayConfigOverride);
  if (!config.keySecret) throw new Error("Razorpay is not configured");

  const orderId = String(razorpay_order_id).trim();
  const paymentId = String(razorpay_payment_id).trim();
  const signature = String(razorpay_signature).trim();

  const ok = verifyRazorpaySignature(orderId, paymentId, signature, config.keySecret);
  if (!ok) {
    const err = new Error("Invalid signature");
    err.code = "data-loss";
    throw err;
  }

  const result = await createInstantOrder(payload, paymentId, orderId);
  return { success: true, orderId: result.orderId };
}

async function handleVerifyInstantFoodPayment(request, razorpayConfig) {
  const uid = request?.auth?.uid;
  logInfo("verifyInstantFoodPayment", "invoked", { uid: uid || null });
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
