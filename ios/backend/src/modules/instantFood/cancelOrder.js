"use strict";

/**
 * Cancel Instant Food order. Only when status is broadcasting; only order creator (userId) can cancel.
 * Sets orderStatus = cancelled, cancelledAt, cancellationReason (optional).
 * Removes from broadcast queue.
 * @module modules/instantFood/cancelOrder
 */

const admin = require("firebase-admin");
const { db } = require("../../config/firebase");
const { DB_PATHS, ORDER_STATUS } = require("../../config/constants");
const { throwHttpsError, logError, logInfo } = require("../../core/errorHandler");

async function cancelOrder(orderId, userId, cancellationReason = null) {
  const orderRef = db.ref(`${DB_PATHS.INSTANT_FOOD_ORDERS}/${orderId}`);
  const snap = await orderRef.once("value");
  const order = snap.val();
  if (!order) throw new Error("Order not found");
  if (order.userId !== userId) {
    const err = new Error("Only order creator can cancel");
    err.code = "permission-denied";
    throw err;
  }
  if (order.orderStatus !== ORDER_STATUS.BROADCASTING) {
    const err = new Error("Order can only be cancelled while broadcasting");
    err.code = "failed-precondition";
    throw err;
  }

  const now = Date.now();
  const updates = {};
  updates[`${DB_PATHS.INSTANT_FOOD_ORDERS}/${orderId}/orderStatus`] = ORDER_STATUS.CANCELLED;
  updates[`${DB_PATHS.INSTANT_FOOD_ORDERS}/${orderId}/timestamps/cancelledAt`] = now;
  updates[`${DB_PATHS.INSTANT_FOOD_ORDERS}/${orderId}/updatedAt`] = admin.database.ServerValue.TIMESTAMP;
  if (cancellationReason != null) {
    updates[`${DB_PATHS.INSTANT_FOOD_ORDERS}/${orderId}/cancellationReason`] = String(cancellationReason).slice(0, 500);
  }
  updates[`${DB_PATHS.INSTANT_FOOD_BROADCAST_QUEUE}/${order.societyId}/${orderId}`] = null;

  await db.ref().update(updates);
  logInfo("cancelOrder", "state_transition", {
    orderId,
    uid: userId,
    societyId: order.societyId,
    previousStatus: ORDER_STATUS.BROADCASTING,
    newStatus: ORDER_STATUS.CANCELLED,
  });
  return { success: true };
}

async function handleCancelOrder(request) {
  const uid = request?.auth?.uid;
  const orderId = (request?.data?.orderId || "").toString().trim();
  logInfo("cancelOrder", "invoked", { uid: uid || null, orderId });
  try {
    if (!uid) throw new Error("User must be logged in");
    if (!orderId) throw new Error("orderId is required");
    const reason = request?.data?.cancellationReason;
    const result = await cancelOrder(orderId, uid, reason);
    logInfo("cancelOrder", "success", { uid, orderId });
    return result;
  } catch (err) {
    logError("cancelOrder", err, { uid: request?.auth?.uid, orderId });
    throwHttpsError(err);
  }
}

module.exports = {
  cancelOrder,
  handleCancelOrder,
};
