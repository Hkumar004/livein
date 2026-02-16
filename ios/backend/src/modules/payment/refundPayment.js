"use strict";

/**
 * Refund payment (Razorpay). Placeholder for future commission/refund flow.
 * Input: { paymentId, amount?, reason? }
 * Output: { success, refundId? }
 * @module modules/payment/refundPayment
 */

const { getRazorpayConfig } = require("../../config/environment");
const { throwHttpsError, logError, logInfo } = require("../../core/errorHandler");

/**
 * Refund a Razorpay payment (full or partial).
 * @param {object} data - { paymentId, amount? (paise), reason? }
 * @param {object} [configOverride] - Razorpay config from params (2nd gen).
 * @returns {Promise<object>} Razorpay refund object
 */
async function refundPayment(data, configOverride) {
  const Razorpay = require("razorpay");
  const config = getRazorpayConfig(configOverride);
  if (!config.keyId || !config.keySecret) {
    throw new Error("Razorpay is not configured");
  }
  const razorpay = new Razorpay({
    key_id: config.keyId,
    key_secret: config.keySecret,
  });

  const paymentId = data?.paymentId ? String(data.paymentId).trim() : "";
  if (!paymentId) throw new Error("paymentId is required");

  const payload = {};
  if (data?.amount != null) payload.amount = Number(data.amount);
  if (data?.reason) payload.notes = { reason: String(data.reason).slice(0, 500) };

  const refund = await razorpay.payments.refund(paymentId, payload);
  return refund;
}

/**
 * Callable entry.
 * @param {object} request - { auth, data }
 * @param {object} [razorpayConfig] - From params in 2nd gen (keyId, keySecret).
 */
async function handleRefundPayment(request, razorpayConfig) {
  const uid = request?.auth?.uid;
  const paymentId = request?.data?.paymentId;
  logInfo("refundPayment", "invoked", { uid: uid || null, paymentId: paymentId || null });
  try {
    const { data } = request;
    const result = await refundPayment(data, razorpayConfig);
    logInfo("refundPayment", "success", { uid, refundId: result?.id });
    return { success: true, refundId: result?.id };
  } catch (err) {
    logError("refundPayment", err, { uid: request?.auth?.uid });
    throwHttpsError(err);
  }
}

module.exports = {
  refundPayment,
  handleRefundPayment,
};
