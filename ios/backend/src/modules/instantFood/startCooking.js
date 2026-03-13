"use strict";

/**
 * Set order status to cooking (homemaker). Updates master order + cookingStartedAt.
 * Only accepted homemaker can update. Validation: order.acceptedBy === auth.uid.
 * @module modules/instantFood/startCooking
 */

const admin = require("firebase-admin");
const { db } = require("../../config/firebase");
const { DB_PATHS, ORDER_STATUS } = require("../../config/constants");
const { throwHttpsError, logError, logInfo } = require("../../core/errorHandler");

async function startCooking(orderId, homemakerUid) {
  const ref = db.ref(`${DB_PATHS.INSTANT_FOOD_ORDERS}/${orderId}`);
  const snap = await ref.once("value");
  const order = snap.val();
  if (!order) throw new Error("Order not found");
  if (order.acceptedBy !== homemakerUid) {
    const err = new Error("Only accepted homemaker can update");
    err.code = "permission-denied";
    throw err;
  }
  if (order.orderStatus !== ORDER_STATUS.ACCEPTED) {
    const err = new Error("Invalid status for start cooking");
    err.code = "failed-precondition";
    throw err;
  }

  const now = Date.now();
  await ref.update({
    orderStatus: ORDER_STATUS.COOKING,
    "timestamps/cookingStartedAt": now,
    updatedAt: admin.database.ServerValue.TIMESTAMP,
  });
  logInfo("startCooking", "state_transition", {
    orderId,
    uid: homemakerUid,
    societyId: order.societyId,
    previousStatus: ORDER_STATUS.ACCEPTED,
    newStatus: ORDER_STATUS.COOKING,
  });
  return { success: true };
}

async function handleStartCooking(request) {
  const uid = request?.auth?.uid;
  const orderId = (request?.data?.orderId || "").toString().trim();
  logInfo("startCooking", "invoked", { uid: uid || null, orderId });
  try {
    if (!uid) throw new Error("User must be logged in");
    if (!orderId) throw new Error("orderId is required");
    const result = await startCooking(orderId, uid);
    return result;
  } catch (err) {
    logError("startCooking", err, { uid: request?.auth?.uid, orderId });
    throwHttpsError(err);
  }
}

module.exports = {
  startCooking,
  handleStartCooking,
};
