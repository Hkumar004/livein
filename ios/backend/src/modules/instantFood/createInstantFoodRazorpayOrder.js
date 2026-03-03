"use strict";

/**
 * Create Razorpay order specifically for Instant Food.
 * Does not depend on generic createRazorpayOrderV2 helper.
 * Input: { amount, currency, receipt }
 * Output: { id, amount, currency, ... }
 * @module modules/instantFood/createInstantFoodRazorpayOrder
 */

const Razorpay = require("razorpay");
const { getRazorpayConfig } = require("../../config/environment");
const { requireKeys, requireNonEmptyString } = require("../../utils/validationUtils");
const { throwHttpsError, logError, logInfo } = require("../../core/errorHandler");

/**
 * Core creator – pure function used by callable handler.
 * @param {object} data - { amount, currency, receipt }
 * @param {object} [configOverride] - { keyId, keySecret } from params/env.
 * @returns {Promise<object>} Razorpay order.
 */
async function createInstantFoodRazorpayOrder(data, configOverride) {
  const { amount, currency, receipt } = data || {};
  requireKeys(data || {}, ["amount", "currency", "receipt"]);

  const config = getRazorpayConfig(configOverride);
  logInfo("createInstantFoodRazorpayOrder", "config_loaded", {
    hasKeyId: !!config.keyId,
    hasKeySecret: !!config.keySecret,
  });

  if (!config.keyId || !config.keySecret) {
    const err = new Error("Razorpay config missing");
    err.code = "internal";
    throw err;
  }

  const amountPaise = Number(amount);
  if (!Number.isFinite(amountPaise) || amountPaise <= 0) {
    const err = new Error("Invalid amount for Razorpay order");
    err.code = "invalid-argument";
    throw err;
  }

  const safeCurrency = String(currency || "INR").trim() || "INR";
  const safeReceipt = requireNonEmptyString(receipt, "receipt");

  const razorpay = new Razorpay({
    key_id: config.keyId,
    key_secret: config.keySecret,
  });

  try {
    const order = await razorpay.orders.create({
      amount: amountPaise,
      currency: safeCurrency,
      receipt: safeReceipt,
      notes: {
        type: "instant_food",
      },
    });
    return order;
  } catch (err) {
    // Extra context for debugging Razorpay failures
    logError("createInstantFoodRazorpayOrder_razorpay_error", err, {
      amount: amountPaise,
      currency: safeCurrency,
    });
    throw err;
  }
}

/**
 * Callable entry for Instant Food: validate auth, create order, handle Razorpay errors.
 * @param {object} request - { auth, data }
 * @param {object} [razorpayConfig] - From params via razorpayParams.
 */
async function handleCreateInstantFoodRazorpayOrder(request, razorpayConfig) {
  const uid = request?.auth?.uid;
  const amount = request?.data?.amount;
  logInfo("createInstantFoodRazorpayOrder", "invoked", {
    uid: uid || null,
    amount,
  });
  try {
    if (!uid) {
      const err = new Error("User must be logged in");
      err.code = "unauthenticated";
      throw err;
    }
    const result = await createInstantFoodRazorpayOrder(request.data, razorpayConfig);
    logInfo("createInstantFoodRazorpayOrder", "success", { uid, orderId: result?.id });
    return {
      id: result.id,
      amount: result.amount,
      currency: result.currency,
    };
  } catch (err) {
    logError("createInstantFoodRazorpayOrder", err, { uid: request?.auth?.uid });
    const msg = err?.error?.description || err?.message || "Order creation failed";
    throwHttpsError(err, { code: err.code || "internal", message: msg });
  }
}

module.exports = {
  createInstantFoodRazorpayOrder,
  handleCreateInstantFoodRazorpayOrder,
};

