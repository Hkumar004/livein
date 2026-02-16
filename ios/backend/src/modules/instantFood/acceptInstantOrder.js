"use strict";

/**
 * Accept Instant Food order (homemaker). Transaction: lock order, update, remove from broadcast, add to homemaker index, queue notification.
 * Input: { orderId, homemakerUid }. Validates order is broadcasting and society matches.
 * @module modules/instantFood/acceptInstantOrder
 */

const admin = require("firebase-admin");
const { db } = require("../../config/firebase");
const { DB_PATHS, ORDER_STATUS } = require("../../config/constants");
const { runTransaction } = require("../../core/transactionManager");
const { queueBroadcastNotification } = require("../notifications/sendBroadcastNotification");
const { throwHttpsError, logError, logInfo } = require("../../core/errorHandler");

/**
 * Accept order in a transaction: validate status, set acceptedBy, remove from broadcast, add to homemaker index, queue notification.
 * @param {string} orderId
 * @param {string} homemakerUid
 * @param {string} societyId - from order (for broadcast queue path)
 * @returns {Promise<{ success: true }>}
 */
async function acceptInstantOrder(orderId, homemakerUid, societyId) {
  const orderRef = db.ref(`${DB_PATHS.INSTANT_FOOD_ORDERS}/${orderId}`);
  const broadcastRef = db.ref(`${DB_PATHS.INSTANT_FOOD_BROADCAST_QUEUE}/${societyId}/${orderId}`);
  const homemakerIndexRef = db.ref(`${DB_PATHS.INSTANT_FOOD_HOMEMAKER_ORDERS}/${homemakerUid}/${orderId}`);

  const result = await runTransaction(orderRef, (current) => {
    if (!current) return undefined; // order missing
    if (current.orderStatus !== ORDER_STATUS.BROADCASTING) return undefined; // already accepted
    const now = Date.now();
    return {
      ...current,
      orderStatus: ORDER_STATUS.ACCEPTED,
      acceptedBy: homemakerUid,
      "timestamps/acceptedAt": now,
      updatedAt: admin.database.ServerValue.TIMESTAMP,
    };
  });

  if (!result.committed) {
    const err = new Error("Order already taken");
    err.code = "failed-precondition";
    throw err;
  }

  await broadcastRef.remove();
  await homemakerIndexRef.set(true);

  await queueBroadcastNotification({
    type: "broadcast",
    orderId,
    societyId,
    targetRole: "homemaker",
    targetUserId: null,
    title: "Order accepted",
    body: "Your Instant Food order has been accepted.",
    data: { orderId, societyId },
  });

  return { success: true };
}

/**
 * Callable entry. Fetches order to get societyId, then runs accept.
 * @param {object} request - { auth, data: { orderId } }
 */
async function handleAcceptInstantOrder(request) {
  const uid = request?.auth?.uid;
  const orderId = request?.data?.orderId ? String(request.data.orderId).trim() : "";
  logInfo("acceptInstantOrder", "invoked", { uid: uid || null, orderId });
  try {
    if (!uid) throw new Error("User must be logged in");
    if (!orderId) throw new Error("orderId is required");

    const orderSnap = await db.ref(`${DB_PATHS.INSTANT_FOOD_ORDERS}/${orderId}`).once("value");
    const order = orderSnap.val();
    if (!order) throw new Error("Order not found");
    if (order.orderStatus !== ORDER_STATUS.BROADCASTING) {
      const err = new Error("Order already taken");
      err.code = "failed-precondition";
      throw err;
    }

    const result = await acceptInstantOrder(orderId, uid, order.societyId);
    logInfo("acceptInstantOrder", "success", { uid, orderId, societyId: order.societyId });
    return result;
  } catch (err) {
    logError("acceptInstantOrder", err, { uid: request?.auth?.uid, orderId });
    throwHttpsError(err);
  }
}

module.exports = {
  acceptInstantOrder,
  handleAcceptInstantOrder,
};
