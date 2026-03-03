"use strict";

/**
 * Create Instant Food order after payment verification.
 * CF writes: instant_food_orders, broadcast_queue, orders_by_user, orders_by_society.
 * Called by verifyInstantFoodPayment (payment CF) or dedicated createInstantOrder callable.
 * Input: order payload + paymentIds. Output: { orderId }.
 * @module modules/instantFood/createInstantOrder
 */

const admin = require("firebase-admin");
const { db } = require("../../config/firebase");
const { DB_PATHS, ORDER_STATUS, PAYMENT_STATUS } = require("../../config/constants");
const { logInfo } = require("../../core/errorHandler");

/**
 * Write order and indexes atomically (multi-path update).
 * @param {object} orderPayload - { societyId, userId, items, totalAmount, deliveryTime, ... }
 * @param {string} paymentId - Razorpay payment id
 * @param {string} orderId - Pre-generated or from payment (e.g. Razorpay order id or new push key)
 * @returns {Promise<{ orderId: string }>}
 */
async function createInstantOrder(orderPayload, paymentId, orderId = null) {
  const id = orderId || db.ref(DB_PATHS.INSTANT_FOOD_ORDERS).push().key;
  logInfo("createInstantOrder", "creating order", {
    orderId: id,
    societyId: orderPayload?.societyId,
    userId: orderPayload?.userId,
    itemCount: orderPayload?.items ? Object.keys(orderPayload.items).length : 0,
  });
  const now = Date.now();

  const order = {
    orderId: id,
    societyId: orderPayload.societyId,
    userId: orderPayload.userId,
    items: orderPayload.items || {},
    totalAmount: orderPayload.totalAmount ?? 0,
    deliveryTime: orderPayload.deliveryTime ?? now,
    paymentStatus: PAYMENT_STATUS.PAID,
    orderStatus: ORDER_STATUS.BROADCASTING,
    acceptedBy: null,
    deliveryPartnerId: null,
    cancellationReason: null,
    timestamps: {
      createdAt: now,
      acceptedAt: null,
      cookingStartedAt: null,
      readyAt: null,
      assignedAt: null,
      pickedUpAt: null,
      deliveredAt: null,
      cancelledAt: null,
    },
    razorpay_payment_id: paymentId,
    razorpay_order_id: orderPayload.razorpay_order_id || null,
    updatedAt: admin.database.ServerValue.TIMESTAMP,
  };

  // Enriched index entry so the client history screen can display without fetching master records.
  const userIndexEntry = {
    createdAt: now,
    totalAmount: orderPayload.totalAmount ?? 0,
    orderStatus: ORDER_STATUS.BROADCASTING,
  };

  const updates = {};
  updates[`${DB_PATHS.INSTANT_FOOD_ORDERS}/${id}`] = order;
  updates[`${DB_PATHS.INSTANT_FOOD_BROADCAST_QUEUE}/${orderPayload.societyId}/${id}`] = true;
  updates[`${DB_PATHS.INSTANT_ORDERS_BY_USER}/${orderPayload.userId}/${id}`] = userIndexEntry;
  updates[`${DB_PATHS.INSTANT_ORDERS_BY_SOCIETY}/${orderPayload.societyId}/${id}`] = true;

  await db.ref().update(updates);
  logInfo("createInstantOrder", "order written", { orderId: id });
  return { orderId: id };
}

module.exports = {
  createInstantOrder,
};
