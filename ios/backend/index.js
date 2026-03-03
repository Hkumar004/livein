"use strict";

/**
 * Firebase Cloud Functions — iOS backend entry point.
 * Exports only; no business logic. All logic lives in src/modules and src/routes.
 *
 * COPIED FROM ANDROID (same names + same behaviour when redeployed from this folder):
 *   createRazorpayOrderV2, verifyRazorpayPaymentV2, sendOrderNotificationsV2, cleanupOldNotificationsV2
 */

const paymentRoutes = require("./src/routes/paymentRoutes");
const messRoutes = require("./src/routes/messRoutes");
const instantFoodRoutes = require("./src/routes/instantFoodRoutes");
const notificationRoutes = require("./src/routes/notificationRoutes");
const instantFoodTriggers = require("./src/modules/instantFood/onOrderReadyForDelivery");

// ---- Same names as Android project (keep behaviour identical when redeployed) ----
exports.createRazorpayOrderV2 = paymentRoutes.createRazorpayOrderV2;
exports.verifyRazorpayPaymentV2 = messRoutes.verifyRazorpayPaymentV2;
exports.sendOrderNotificationsV2 = notificationRoutes.sendOrderNotificationsV2;
exports.cleanupOldNotificationsV2 = notificationRoutes.cleanupOldNotificationsV2;

// ---- Additional (Instant Food + instant notification queue) ----
exports.refundPayment = paymentRoutes.refundPayment;
exports.createInstantFoodRazorpayOrder = instantFoodRoutes.createInstantFoodRazorpayOrder;
exports.verifyInstantFoodPayment = instantFoodRoutes.verifyInstantFoodPayment;
exports.acceptInstantOrder = instantFoodRoutes.acceptInstantOrder;
exports.startCooking = instantFoodRoutes.startCooking;
exports.markReady = instantFoodRoutes.markReady;
exports.markPickedUp = instantFoodRoutes.markPickedUp;
exports.markDelivered = instantFoodRoutes.markDelivered;
exports.cancelInstantOrder = instantFoodRoutes.cancelInstantOrder;
exports.processInstantNotificationQueue = notificationRoutes.processInstantNotificationQueue;
exports.onOrderReadyForDelivery = instantFoodTriggers.onOrderReadyForDelivery;
