"use strict";

/**
 * Set order status to picked_up (delivery partner). Only assigned delivery can update.
 * @module modules/instantFood/markPickedUp
 */

const admin = require("firebase-admin");
const { db } = require("../../config/firebase");
const { DB_PATHS, ORDER_STATUS } = require("../../config/constants");
const { throwHttpsError, logError, logInfo } = require("../../core/errorHandler");

async function markPickedUp(orderId, deliveryUid) {
  const ref = db.ref(`${DB_PATHS.INSTANT_FOOD_ORDERS}/${orderId}`);
  const snap = await ref.once("value");
  const order = snap.val();
  if (!order) throw new Error("Order not found");
  if (order.deliveryPartnerId !== deliveryUid) {
    const err = new Error("Only assigned delivery partner can update");
    err.code = "permission-denied";
    throw err;
  }
  if (order.orderStatus !== ORDER_STATUS.ASSIGNED_TO_DELIVERY) {
    const err = new Error("Invalid status for mark picked up");
    err.code = "failed-precondition";
    throw err;
  }

  const now = Date.now();
  await ref.update({
    orderStatus: ORDER_STATUS.PICKED_UP,
    "timestamps/pickedUpAt": now,
    updatedAt: admin.database.ServerValue.TIMESTAMP,
  });
  logInfo("markPickedUp", "state_transition", {
    orderId,
    uid: deliveryUid,
    societyId: order.societyId,
    previousStatus: ORDER_STATUS.ASSIGNED_TO_DELIVERY,
    newStatus: ORDER_STATUS.PICKED_UP,
  });
  return { success: true };
}

async function handleMarkPickedUp(request) {
  const uid = request?.auth?.uid;
  const orderId = (request?.data?.orderId || "").toString().trim();
  logInfo("markPickedUp", "invoked", { uid: uid || null, orderId });
  try {
    if (!uid) throw new Error("User must be logged in");
    if (!orderId) throw new Error("orderId is required");
    const result = await markPickedUp(orderId, uid);
    return result;
  } catch (err) {
    logError("markPickedUp", err, { uid: request?.auth?.uid, orderId });
    throwHttpsError(err);
  }
}

module.exports = {
  markPickedUp,
  handleMarkPickedUp,
};
