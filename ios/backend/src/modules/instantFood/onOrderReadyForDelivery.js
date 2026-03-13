"use strict";

/**
 * Realtime DB trigger: when instant_food_orders/{orderId} is updated and orderStatus
 * becomes ready_for_delivery, auto-assign an available delivery partner for that society.
 * @module modules/instantFood/onOrderReadyForDelivery
 */

const { onValueUpdated } = require("firebase-functions/v2/database");
const { db } = require("../../config/firebase");
const { DB_PATHS, ORDER_STATUS } = require("../../config/constants");
const { assignDelivery } = require("./assignDelivery");
const { queueBroadcastNotification } = require("../notifications/sendBroadcastNotification");
const { logInfo } = require("../../core/errorHandler");

/**
 * Pick one online delivery partner UID for the given societyId.
 * Reads instant_food_delivery_status and returns first uid where societyId matches and isOnline === true.
 * @param {string} societyId
 * @returns {Promise<string|null>}
 */
async function pickDeliveryPartnerForSociety(societyId) {
  const statusRef = db.ref(DB_PATHS.INSTANT_FOOD_DELIVERY_STATUS);
  const snapshot = await statusRef.once("value");
  if (!snapshot.exists()) return null;
  const val = snapshot.val();
  if (!val || typeof val !== "object") return null;
  for (const [uid, data] of Object.entries(val)) {
    if (data && data.societyId === societyId && data.isOnline === true) {
      return uid;
    }
  }
  return null;
}

/**
 * Trigger handler: on update of instant_food_orders/{orderId}.
 * Responsibilities:
 * 1) Keep instant_food_broadcast_queue in sync with orderStatus
 *    - Remove entries when order leaves `broadcasting`
 *    - Expire long-running broadcasts (> 3 minutes) by cancelling the order
 * 2) When orderStatus becomes ready_for_delivery and not yet assigned, assign a delivery partner.
 */
async function handleOrderUpdated(event) {
  const change = event.data;
  if (!change) return;
  const after = change.after;
  if (!after || !after.exists()) return;
  const orderId = event.params.orderId;
  const newOrder = after.val();
  const societyId = newOrder.societyId;

  // --- Broadcast queue cleanup + expiry ---
  if (societyId) {
    const broadcastPath = `${DB_PATHS.INSTANT_FOOD_BROADCAST_QUEUE}/${societyId}/${orderId}`;
    const queueRef = db.ref(broadcastPath);

    // If order is no longer broadcasting, ensure it is removed from the broadcast queue.
    if (newOrder.orderStatus !== ORDER_STATUS.BROADCASTING) {
      await queueRef.remove();
    } else {
      // Order is broadcasting — cancel it if it has been broadcasting for more than 3 minutes.
      const createdAt = newOrder.timestamps && newOrder.timestamps.createdAt;
      if (typeof createdAt === "number") {
        const ageMs = Date.now() - createdAt;
        const TTL_MS = 3 * 60 * 1000;
        if (ageMs > TTL_MS) {
          const now = Date.now();
          const updates = {};
          updates[`${DB_PATHS.INSTANT_FOOD_ORDERS}/${orderId}/orderStatus`] = ORDER_STATUS.CANCELLED;
          updates[`${DB_PATHS.INSTANT_FOOD_ORDERS}/${orderId}/timestamps/cancelledAt`] = now;
          updates[`${DB_PATHS.INSTANT_FOOD_ORDERS}/${orderId}/updatedAt`] = now;
          updates[broadcastPath] = null;
          await db.ref().update(updates);
          logInfo("onOrderReadyForDelivery", "state_transition", {
            orderId,
            societyId,
            previousStatus: ORDER_STATUS.BROADCASTING,
            newStatus: ORDER_STATUS.CANCELLED,
            reason: "broadcast_expired_ttl",
            createdAt,
            cancelledAt: now,
          });
          // After cancellation, no further processing (including delivery assignment) is needed.
          return;
        }
      }
    }
  }

  // --- Delivery assignment when ready_for_delivery ---
  if (newOrder.orderStatus !== ORDER_STATUS.READY_FOR_DELIVERY) return;
  if (newOrder.deliveryPartnerId) return; // already assigned
  if (!societyId) return;

  logInfo("onOrderReadyForDelivery", "triggered", { orderId, societyId });
  const deliveryUid = await pickDeliveryPartnerForSociety(societyId);
  if (!deliveryUid) {
    logInfo("onOrderReadyForDelivery", "no_delivery_partner_online", { orderId, societyId });
    return;
  }

  await assignDelivery(orderId, deliveryUid);
  logInfo("onOrderReadyForDelivery", "delivery_assigned", { orderId, deliveryUid, societyId });
  await queueBroadcastNotification({
    type: "instant_delivery_assigned",
    orderId,
    societyId,
    targetRole: "delivery_partner",
    targetUserId: deliveryUid,
    title: "New delivery",
    body: "An Instant Food order is ready for delivery.",
    data: { orderId, societyId },
  });
  logInfo("onOrderReadyForDelivery", "success", { orderId, deliveryUid });
}

const onOrderReadyForDelivery = onValueUpdated(
  { region: "us-central1", ref: `${DB_PATHS.INSTANT_FOOD_ORDERS}/{orderId}` },
  handleOrderUpdated
);

module.exports = {
  onOrderReadyForDelivery,
  pickDeliveryPartnerForSociety,
};
