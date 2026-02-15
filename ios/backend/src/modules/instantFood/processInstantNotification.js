"use strict";

/**
 * Process instant_notification_queue: on create, send FCM to target user/role, mark processed.
 * Separate from notification_queue (legacy). Uses user_tokens for FCM token.
 * @module modules/instantFood/processInstantNotification
 */

const { db, messaging } = require("../../config/firebase");
const { DB_PATHS } = require("../../config/constants");
const { getFcmToken, getPlatformFromTokenData } = require("../../utils/orderUtils");
const { logInfo } = require("../../core/errorHandler");

async function processInstantNotification(snapshot, notificationId) {
  const data = snapshot.val();
  if (!data || data.processed === true) return;

  logInfo("processInstantNotification", "processing", {
    notificationId,
    type: data?.type,
    orderId: data?.orderId,
    targetUserId: data?.targetUserId,
  });
  const queueRef = db.ref(DB_PATHS.INSTANT_NOTIFICATION_QUEUE).child(notificationId);

  const { type, orderId, societyId, targetRole, targetUserId, title, body } = data;
  if (!orderId || !societyId) {
    await queueRef.update({ processed: true, error: "Missing orderId or societyId", processedAt: Date.now() });
    return;
  }

  let token = null;
  let platform = "android";

  if (targetUserId) {
    const tokenSnap = await db.ref(`${DB_PATHS.USER_TOKENS}/${societyId}/${targetUserId}`).once("value");
    const tokenData = tokenSnap.val();
    token = getFcmToken(tokenData);
    platform = getPlatformFromTokenData(tokenData || {});
  }

  if (!token) {
    await queueRef.update({ processed: true, error: "No FCM token found", processedAt: Date.now() });
    return;
  }

  const messagePayload = {
    type: String(type || ""),
    orderId: String(orderId),
    societyId: String(societyId),
  };

  const dataStr = Object.fromEntries(Object.entries(messagePayload).map(([k, v]) => [k, String(v)]));

  let message;
  if (platform === "ios") {
    message = {
      token,
      apns: {
        payload: {
          aps: {
            alert: { title: title || "Instant Food", body: body || "Update" },
            sound: "default",
            badge: 1,
          },
        },
        headers: { "apns-priority": "10", "apns-push-type": "alert" },
      },
      data: dataStr,
    };
  } else {
    message = {
      token,
      notification: { title: title || "Instant Food", body: body || "Update" },
      data: dataStr,
      android: {
        priority: "high",
        notification: { channelId: "default", sound: "default", priority: "high" },
      },
    };
  }

  try {
    const messageId = await messaging.send(message);
    await queueRef.update({ processed: true, messageId, processedAt: Date.now() });
    logInfo("processInstantNotification", "FCM sent", { notificationId, messageId });
  } catch (err) {
    await queueRef.update({ processed: true, error: err?.message || "Send failed", processedAt: Date.now() });
    logInfo("processInstantNotification", "FCM failed", { notificationId, error: err?.message });
  }
}

module.exports = {
  processInstantNotification,
};
