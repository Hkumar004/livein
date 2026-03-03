"use strict";

/**
 * Instant Food route exports. Callables only; no business logic.
 * Razorpay keys from 2nd gen params for verifyInstantFoodPayment.
 * @module routes/instantFoodRoutes
 */

const { onCall } = require("firebase-functions/v2/https");
const { requireAuth } = require("../middleware/requireAuth");
const { requireRole } = require("../middleware/requireRole");
const { handleVerifyInstantFoodPayment } = require("../modules/instantFood/verifyInstantFoodPayment");
const { handleCreateInstantFoodRazorpayOrder } = require("../modules/instantFood/createInstantFoodRazorpayOrder");
const { handleAcceptInstantOrder } = require("../modules/instantFood/acceptInstantOrder");
const { handleStartCooking } = require("../modules/instantFood/startCooking");
const { handleMarkReady } = require("../modules/instantFood/markReady");
const { handleMarkPickedUp } = require("../modules/instantFood/markPickedUp");
const { handleMarkDelivered } = require("../modules/instantFood/markDelivered");
const { handleCancelOrder } = require("../modules/instantFood/cancelOrder");
const { razorpayParamSecrets, getRazorpayConfigFromParams } = require("../config/razorpayParams");

const opts = { region: "us-central1" };
const paymentOpts = { region: "us-central1", secrets: razorpayParamSecrets };

// ----- Payment: Instant Food specific Razorpay order creator -----

exports.createInstantFoodRazorpayOrder = onCall(
  paymentOpts,
  requireAuth((request) => {
    const cfg = getRazorpayConfigFromParams();
    return handleCreateInstantFoodRazorpayOrder(request, cfg);
  })
);

// ----- Payment verification + order creation -----

exports.verifyInstantFoodPayment = onCall(
  paymentOpts,
  requireAuth((request) => {
    const cfg = getRazorpayConfigFromParams();
    return handleVerifyInstantFoodPayment(request, cfg);
  })
);
exports.acceptInstantOrder = onCall(opts, requireRole(requireAuth(handleAcceptInstantOrder), ["homemaker"]));

exports.startCooking = onCall(opts, requireRole(requireAuth(handleStartCooking), ["homemaker"]));
exports.markReady = onCall(opts, requireRole(requireAuth(handleMarkReady), ["homemaker"]));

exports.markPickedUp = onCall(opts, requireRole(requireAuth(handleMarkPickedUp), ["delivery_partner"]));
exports.markDelivered = onCall(opts, requireRole(requireAuth(handleMarkDelivered), ["delivery_partner"]));

exports.cancelInstantOrder = onCall(opts, requireAuth(handleCancelOrder));
