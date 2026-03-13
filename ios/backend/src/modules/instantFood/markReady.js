"use strict";

/**
 * Set order status to ready_for_delivery (homemaker). Triggers delivery assignment by CF or scheduler later.
 * @module modules/instantFood/markReady
 */

const admin = require("firebase-admin");
const { db } = require("../../config/firebase");
const { DB_PATHS, ORDER_STATUS } = require("../../config/constants");
const { throwHttpsError, logError, logInfo } = require("../../core/errorHandler");

async function markReady(orderId, homemakerUid) {
  const ref = db.ref(`${DB_PATHS.INSTANT_FOOD_ORDERS}/${orderId}`);
  const snap = await ref.once("value");
  const order = snap.val();
  if (!order) throw new Error("Order not found");
  if (order.acceptedBy !== homemakerUid) {
    const err = new Error("Only accepted homemaker can update");
    err.code = "permission-denied";
    throw err;
  }
  if (order.orderStatus !== ORDER_STATUS.COOKING) {
    const err = new Error("Invalid status for mark ready");
    err.code = "failed-precondition";
    throw err;
  }

  const now = Date.now();
  await ref.update({
    orderStatus: ORDER_STATUS.READY_FOR_DELIVERY,
    "timestamps/readyAt": now,
    updatedAt: admin.database.ServerValue.TIMESTAMP,
  });
  logInfo("markReady", "state_transition", {
    orderId,
    uid: homemakerUid,
    societyId: order.societyId,
    previousStatus: ORDER_STATUS.COOKING,
    newStatus: ORDER_STATUS.READY_FOR_DELIVERY,
  });
  return { success: true };
}

async function handleMarkReady(request) {
  const uid = request?.auth?.uid;
  const orderId = (request?.data?.orderId || "").toString().trim();
  logInfo("markReady", "invoked", { uid: uid || null, orderId });
  try {
    if (!uid) throw new Error("User must be logged in");
    if (!orderId) throw new Error("orderId is required");
    const result = await markReady(orderId, uid);
    return result;
  } catch (err) {
    logError("markReady", err, { uid: request?.auth?.uid, orderId });
    throwHttpsError(err);
  }
}

module.exports = {
  markReady,
  handleMarkReady,
};
