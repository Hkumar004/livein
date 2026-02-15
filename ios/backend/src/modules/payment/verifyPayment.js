"use strict";

/**
 * Verify Razorpay payment signature. Does not write to DB.
 * Used by mess and (future) Instant Food verify flows.
 * Input: { razorpay_order_id, razorpay_payment_id, razorpay_signature }
 * Output: { verified: true } or throws.
 * @module modules/payment/verifyPayment
 */

const { getRazorpayConfig } = require("../../config/environment");
const { verifyRazorpaySignature, requireKeys } = require("../../utils/validationUtils");
const { throwHttpsError, logError } = require("../../core/errorHandler");

/**
 * Verify signature only. Does not fetch order from Razorpay.
 * @param {object} data - { razorpay_order_id, razorpay_payment_id, razorpay_signature }
 * @returns {Promise<{ verified: true }>}
 */
async function verifySignature(data) {
  requireKeys(data || {}, ["razorpay_order_id", "razorpay_payment_id", "razorpay_signature"]);
  const config = getRazorpayConfig();
  if (!config.keySecret) {
    throw new Error("Razorpay is not configured");
  }

  const orderId = String(data.razorpay_order_id).trim();
  const paymentId = String(data.razorpay_payment_id).trim();
  const signature = String(data.razorpay_signature).trim();

  const ok = verifyRazorpaySignature(orderId, paymentId, signature, config.keySecret);
  if (!ok) {
    const err = new Error("Invalid signature");
    err.code = "data-loss";
    throw err;
  }
  return { verified: true };
}

/**
 * Callable entry: verify signature only (no DB). Use in verifyMessPayment / verifyInstantFoodPayment.
 * @param {object} request - { auth, data }
 */
async function handleVerifyPayment(request) {
  try {
    const { data } = request;
    return await verifySignature(data);
  } catch (err) {
    logError("verifyPayment", err, { uid: request?.auth?.uid });
    throwHttpsError(err);
  }
}

module.exports = {
  verifySignature,
  handleVerifyPayment,
  getRazorpayConfig,
};
