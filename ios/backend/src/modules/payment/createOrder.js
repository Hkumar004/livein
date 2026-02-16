"use strict";

/**
 * Create Razorpay order. Used by Mess and (future) Instant Food.
 * Input: { amount, currency, receipt, notes? }
 * Output: Razorpay order object (id, amount, currency, etc.)
 * @module modules/payment/createOrder
 */

const Razorpay = require("razorpay");
const { getRazorpayConfig } = require("../../config/environment");
const { requireNonEmptyString, requireKeys } = require("../../utils/validationUtils");
const { throwHttpsError, logError, logInfo } = require("../../core/errorHandler");

/**
 * Create a Razorpay order.
 * @param {object} data - { amount, currency, receipt, notes? }
 * @param {object} [configOverride] - Razorpay config from params (2nd gen); if not set, uses getRazorpayConfig().
 * @returns {Promise<object>} Razorpay order (id, amount, currency, ...)
 */
async function createOrder(data, configOverride) {
  const { amount, currency, receipt, notes } = data || {};
  requireKeys(data || {}, ["amount", "currency", "receipt"]);
  const config = getRazorpayConfig(configOverride);
  if (!config.keyId || !config.keySecret) {
    throw new Error("Razorpay is not configured");
  }

  const razorpay = new Razorpay({
    key_id: config.keyId,
    key_secret: config.keySecret,
  });

  const order = await razorpay.orders.create({
    amount: Number(amount),
    currency: String(currency).trim(),
    receipt: requireNonEmptyString(receipt, "receipt"),
    notes: notes && typeof notes === "object" ? notes : {},
  });

  return order;
}

/**
 * Callable entry: create Razorpay order (auth required).
 * @param {object} request - { auth, data }
 * @param {object} [razorpayConfig] - From params in 2nd gen (keyId, keySecret).
 * @returns {Promise<object>} order
 */
async function handleCreateOrder(request, razorpayConfig) {
  const uid = request?.auth?.uid;
  const amount = request?.data?.amount;
  logInfo("createRazorpayOrderV2", "invoked", { uid: uid || null, amount });
  try {
    const { data } = request;
    const result = await createOrder(data, razorpayConfig);
    logInfo("createRazorpayOrderV2", "success", { uid, orderId: result?.id });
    return result;
  } catch (err) {
    logError("createOrder", err, { uid: request?.auth?.uid });
    const msg = err?.error?.description || err?.message || "Order creation failed";
    throwHttpsError(err, { code: "internal", message: msg });
  }
}

module.exports = {
  createOrder,
  handleCreateOrder,
};
