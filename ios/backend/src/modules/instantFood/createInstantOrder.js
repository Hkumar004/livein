"use strict";

/**
 * Create Instant Food order after payment verification.
 * CF writes: instant_food_orders, broadcast_queue, orders_by_user, orders_by_society.
 * Single source of truth: instant_food_orders/{orderId}. Schema validated; mandatory fields required.
 * @module modules/instantFood/createInstantOrder
 */

const admin = require("firebase-admin");
const { db } = require("../../config/firebase");
const { DB_PATHS, ORDER_STATUS, PAYMENT_STATUS } = require("../../config/constants");
const { logInfo } = require("../../core/errorHandler");

const MANDATORY_ORDER_FIELDS = ["societyId", "userId"];

/**
 * Validate payload; throw if mandatory fields missing.
 * @param {object} orderPayload
 */
function validateOrderPayload(orderPayload, paymentId) {
  if (!orderPayload || typeof orderPayload !== "object") {
    const err = new Error("Order payload is required");
    err.code = "invalid-argument";
    throw err;
  }
  for (const key of MANDATORY_ORDER_FIELDS) {
    const val = orderPayload[key];
    if (val == null || String(val).trim() === "") {
      const err = new Error(`Missing mandatory field: ${key}`);
      err.code = "invalid-argument";
      throw err;
    }
  }
  if (!paymentId || String(paymentId).trim() === "") {
    const err = new Error("Razorpay payment id is required");
    err.code = "invalid-argument";
    throw err;
  }
}

/**
 * Build full order document (forward-compatible schema).
 */
function buildOrderDocument(id, orderPayload, paymentId, now) {
  return {
    orderId: id,
    societyId: String(orderPayload.societyId).trim(),
    userId: String(orderPayload.userId).trim(),
    items: orderPayload.items && typeof orderPayload.items === "object" ? orderPayload.items : {},
    totalAmount: Number(orderPayload.totalAmount) >= 0 ? Number(orderPayload.totalAmount) : 0,
    deliveryTime: orderPayload.deliveryTime != null ? Number(orderPayload.deliveryTime) : now,
    paymentStatus: PAYMENT_STATUS.PAID,
    orderStatus: ORDER_STATUS.BROADCASTING,
    acceptedBy: null,
    deliveryPartnerId: null,
    cancellationReason: null,
    razorpay_payment_id: String(paymentId).trim(),
    razorpay_order_id: orderPayload.razorpay_order_id != null ? String(orderPayload.razorpay_order_id).trim() : null,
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
    updatedAt: admin.database.ServerValue.TIMESTAMP,
  };
}

/**
 * Write order and indexes atomically (multi-path update).
 * @param {object} orderPayload - { societyId, userId, items, totalAmount, deliveryTime, ... }
 * @param {string} paymentId - Razorpay payment id
 * @param {string} orderId - Pre-generated or from payment (e.g. Razorpay order id or new push key)
 * @returns {Promise<{ orderId: string }>}
 */
async function createInstantOrder(orderPayload, paymentId, orderId = null) {
  validateOrderPayload(orderPayload, paymentId);
  const id = orderId || db.ref(DB_PATHS.INSTANT_FOOD_ORDERS).push().key;
  const now = Date.now();

  logInfo("createInstantOrder", "creating", {
    orderId: id,
    societyId: orderPayload.societyId,
    userId: orderPayload.userId,
    itemCount: orderPayload.items ? Object.keys(orderPayload.items).length : 0,
  });

  const order = buildOrderDocument(id, orderPayload, paymentId, now);
  const societyId = order.societyId;
  const userId = order.userId;

  const userIndexEntry = {
    createdAt: now,
    totalAmount: order.totalAmount,
    orderStatus: ORDER_STATUS.BROADCASTING,
  };

  const updates = {};
  updates[`${DB_PATHS.INSTANT_FOOD_ORDERS}/${id}`] = order;
  updates[`${DB_PATHS.INSTANT_FOOD_BROADCAST_QUEUE}/${societyId}/${id}`] = true;
  updates[`${DB_PATHS.INSTANT_ORDERS_BY_USER}/${userId}/${id}`] = userIndexEntry;
  updates[`${DB_PATHS.INSTANT_ORDERS_BY_SOCIETY}/${societyId}/${id}`] = true;

  await db.ref().update(updates);
  logInfo("createInstantOrder", "order_written", {
    orderId: id,
    societyId,
    userId,
    previousStatus: null,
    newStatus: ORDER_STATUS.BROADCASTING,
  });
  return { orderId: id };
}

module.exports = {
  createInstantOrder,
};
