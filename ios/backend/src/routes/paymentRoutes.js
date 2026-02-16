"use strict";

/**
 * Payment route exports. Wire callables to payment module handlers.
 * Razorpay keys come from 2nd gen params (secrets) so payment works after deploy.
 * @module routes/paymentRoutes
 */

const { onCall } = require("firebase-functions/v2/https");
const { requireAuth } = require("../middleware/requireAuth");
const { handleCreateOrder } = require("../modules/payment/createOrder");
const { handleRefundPayment } = require("../modules/payment/refundPayment");
const { razorpayParamSecrets, getRazorpayConfigFromParams } = require("../config/razorpayParams");

const paymentOpts = { region: "us-central1", secrets: razorpayParamSecrets };

// Same name as Android (deployed) so behaviour is identical when redeployed
exports.createRazorpayOrderV2 = onCall(
  paymentOpts,
  requireAuth((request) => {
    const cfg = getRazorpayConfigFromParams();
    return handleCreateOrder(request, cfg);
  })
);

exports.refundPayment = onCall(
  paymentOpts,
  requireAuth((request) => {
    const cfg = getRazorpayConfigFromParams();
    return handleRefundPayment(request, cfg);
  })
);
