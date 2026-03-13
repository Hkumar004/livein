"use strict";

/**
 * Assign delivery partner to order (when status is ready_for_delivery).
 * Updates order: deliveryPartnerId, orderStatus = assigned_to_delivery, assignedAt.
 * Adds to instant_food_delivery_orders/{deliveryUid}/{orderId}.
 * Called by CF/scheduler when selecting available delivery partner in same society.
 * @module modules/instantFood/assignDelivery
 */

const admin = require("firebase-admin");
const { db } = require("../../config/firebase");
const { DB_PATHS, ORDER_STATUS } = require("../../config/constants");
const { logInfo } = require("../../core/errorHandler");

/**
 * Assign a delivery partner to the order. Call from backend/scheduler.
 * @param {string} orderId
 * @param {string} deliveryPartnerUid
 * @returns {Promise<{ success: true }>}
 */
async function assignDelivery(orderId, deliveryPartnerUid) {
  logInfo("assignDelivery", "invoked", { orderId, deliveryPartnerUid });
  const orderRef = db.ref(`${DB_PATHS.INSTANT_FOOD_ORDERS}/${orderId}`);
  const snap = await orderRef.once("value");
  const order = snap.val();
  if (!order) throw new Error("Order not found");
  if (order.orderStatus !== ORDER_STATUS.READY_FOR_DELIVERY) {
    throw new Error("Order is not ready for delivery assignment");
  }

  const now = Date.now();
  const updates = {};
  updates[`${DB_PATHS.INSTANT_FOOD_ORDERS}/${orderId}/deliveryPartnerId`] = deliveryPartnerUid;
  updates[`${DB_PATHS.INSTANT_FOOD_ORDERS}/${orderId}/orderStatus`] = ORDER_STATUS.ASSIGNED_TO_DELIVERY;
  updates[`${DB_PATHS.INSTANT_FOOD_ORDERS}/${orderId}/timestamps/assignedAt`] = now;
  updates[`${DB_PATHS.INSTANT_FOOD_ORDERS}/${orderId}/updatedAt`] = admin.database.ServerValue.TIMESTAMP;
  updates[`${DB_PATHS.INSTANT_FOOD_DELIVERY_ORDERS}/${deliveryPartnerUid}/${orderId}`] = true;

  await db.ref().update(updates);
  logInfo("assignDelivery", "state_transition", {
    orderId,
    uid: deliveryPartnerUid,
    societyId: order.societyId,
    previousStatus: ORDER_STATUS.READY_FOR_DELIVERY,
    newStatus: ORDER_STATUS.ASSIGNED_TO_DELIVERY,
  });
  return { success: true };
}

module.exports = {
  assignDelivery,
};
