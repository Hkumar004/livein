"use strict";

/**
 * Send delivery-specific notification (e.g. to delivery partner when assigned).
 * Reuses queue or direct FCM; structure for future use.
 * @module modules/notifications/sendDeliveryNotification
 */

const { queueBroadcastNotification } = require("./sendBroadcastNotification");

/**
 * Queue a notification targeting a delivery partner.
 * @param {string} orderId
 * @param {string} societyId
 * @param {string} targetUserId - delivery partner uid
 * @param {string} title
 * @param {string} body
 * @param {object} data - optional extra payload
 */
async function sendDeliveryNotification(orderId, societyId, targetUserId, title, body, data = {}) {
  return queueBroadcastNotification({
    type: "delivery_assign",
    orderId,
    societyId,
    targetRole: "delivery_partner",
    targetUserId,
    title,
    body,
    data: { orderId, societyId, ...data },
  });
}

module.exports = {
  sendDeliveryNotification,
};
