"use strict";

/**
 * Realtime DB trigger: when instant_food_orders/{orderId} is updated and orderStatus
 * becomes ready_for_delivery, auto-assign an available delivery partner for that society.
 * @module modules/instantFood/onOrderReadyForDelivery
 */

const { onValueUpdated } = require("firebase-functions/v2/database");
const { db } = require("../../config/firebase");
const { ORDER_STATUS } = require("../../config/constants");
const { assignDelivery } = require("./assignDelivery");
const { queueBroadcastNotification } = require("../notifications/sendBroadcastNotification");
const { logInfo } = require("../../core/errorHandler");

const INSTANT_FOOD_DELIVERY_STATUS = "instant_food_delivery_status";

/**
 * Pick one online delivery partner UID for the given societyId.
 * Reads instant_food_delivery_status and returns first uid where societyId matches and isOnline === true.
 * @param {string} societyId
 * @returns {Promise<string|null>}
 */
async function pickDeliveryPartnerForSociety(societyId) {
  const statusRef = db.ref(INSTANT_FOOD_DELIVERY_STATUS);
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
 * If new orderStatus is ready_for_delivery and not yet assigned, assign a delivery partner.
 */
async function handleOrderUpdated(event) {
  const change = event.data;
  if (!change) return;
  const after = change.after;
  if (!after || !after.exists()) return;
  const orderId = event.params.orderId;
  const newOrder = after.val();

  if (newOrder.orderStatus !== ORDER_STATUS.READY_FOR_DELIVERY) return;
  if (newOrder.deliveryPartnerId) return; // already assigned
  const societyId = newOrder.societyId;
  if (!societyId) return;

  logInfo("onOrderReadyForDelivery", "triggered", { orderId, societyId });
  const deliveryUid = await pickDeliveryPartnerForSociety(societyId);
  if (!deliveryUid) {
    logInfo("onOrderReadyForDelivery", "no delivery partner online", { orderId, societyId });
    return;
  }

  await assignDelivery(orderId, deliveryUid);
  logInfo("onOrderReadyForDelivery", "notification queued", { orderId, deliveryUid });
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
  { region: "us-central1", ref: "instant_food_orders/{orderId}" },
  handleOrderUpdated
);

module.exports = {
  onOrderReadyForDelivery,
  pickDeliveryPartnerForSociety,
};
