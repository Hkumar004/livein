"use strict";

/**
 * Set order status to delivered (delivery partner).
 * @module modules/instantFood/markDelivered
 */

const admin = require("firebase-admin");
const { db } = require("../../config/firebase");
const { DB_PATHS, ORDER_STATUS } = require("../../config/constants");
const { throwHttpsError, logError, logInfo } = require("../../core/errorHandler");

async function markDelivered(orderId, deliveryUid) {
  const ref = db.ref(`${DB_PATHS.INSTANT_FOOD_ORDERS}/${orderId}`);
  const snap = await ref.once("value");
  const order = snap.val();
  if (!order) throw new Error("Order not found");
  if (order.deliveryPartnerId !== deliveryUid) {
    const err = new Error("Only assigned delivery partner can update");
    err.code = "permission-denied";
    throw err;
  }
  if (order.orderStatus !== ORDER_STATUS.PICKED_UP) {
    const err = new Error("Invalid status for mark delivered");
    err.code = "failed-precondition";
    throw err;
  }

  const now = Date.now();
  await ref.update({
    orderStatus: ORDER_STATUS.DELIVERED,
    "timestamps/deliveredAt": now,
    updatedAt: admin.database.ServerValue.TIMESTAMP,
  });
  logInfo("markDelivered", "state_transition", {
    orderId,
    uid: deliveryUid,
    societyId: order.societyId,
    previousStatus: ORDER_STATUS.PICKED_UP,
    newStatus: ORDER_STATUS.DELIVERED,
  });
  return { success: true };
}

async function handleMarkDelivered(request) {
  const uid = request?.auth?.uid;
  const orderId = (request?.data?.orderId || "").toString().trim();
  logInfo("markDelivered", "invoked", { uid: uid || null, orderId });
  try {
    if (!uid) throw new Error("User must be logged in");
    if (!orderId) throw new Error("orderId is required");
    const result = await markDelivered(orderId, uid);
    return result;
  } catch (err) {
    logError("markDelivered", err, { uid: request?.auth?.uid, orderId });
    throwHttpsError(err);
  }
}

module.exports = {
  markDelivered,
  handleMarkDelivered,
};
