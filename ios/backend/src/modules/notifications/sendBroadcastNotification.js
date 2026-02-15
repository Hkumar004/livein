"use strict";

/**
 * Send broadcast notification to a role/society (e.g. instant_food new order).
 * Writes to instant_notification_queue or sends directly; structure for future use.
 * @module modules/notifications/sendBroadcastNotification
 */

const { db } = require("../../config/firebase");
const { DB_PATHS } = require("../../config/constants");

/**
 * Queue a notification for processing (e.g. instant_notification_queue processor will send FCM).
 * @param {object} payload - { type, orderId, societyId, targetRole, targetUserId?, title?, body?, data? }
 */
async function queueBroadcastNotification(payload) {
  const ref = db.ref(DB_PATHS.INSTANT_NOTIFICATION_QUEUE).push();
  await ref.set({
    ...payload,
    createdAt: Date.now(),
    processed: false,
  });
  return ref.key;
}

module.exports = {
  queueBroadcastNotification,
};
