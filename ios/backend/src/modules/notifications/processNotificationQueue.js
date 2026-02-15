"use strict";

/**
 * Process notification_queue (legacy): on create, send FCM and mark processed.
 * Supports iOS (apns/aps) and Android payloads. Token from user_tokens/{societyId}/{userId}.
 * @module modules/notifications/processNotificationQueue
 */

const { admin, db, messaging } = require("../../config/firebase");
const { DB_PATHS } = require("../../config/constants");
const { getFcmToken, getPlatformFromTokenData } = require("../../utils/orderUtils");
const { logInfo } = require("../../core/errorHandler");

const SERVER_TIMESTAMP = admin.database.ServerValue.TIMESTAMP;

/**
 * Build FCM message for iOS (aps) or Android.
 * @param {string} token - FCM token
 * @param {string} title
 * @param {string} body
 * @param {object} data - key-value (strings)
 * @param {'ios'|'android'} platform
 * @returns {object} FCM message
 */
function buildMessage(token, title, body, data, platform) {
  const dataStr = Object.fromEntries(
    Object.entries(data || {}).map(([k, v]) => [k, String(v)])
  );

  if (platform === "ios") {
    return {
      token,
      apns: {
        payload: {
          aps: {
            alert: { title, body },
            sound: "default",
            badge: 1,
            "content-available": 1,
          },
        },
        headers: { "apns-priority": "10", "apns-push-type": "alert" },
      },
      data: { type: String(data?.type || ""), ...dataStr },
    };
  }

  return {
    token,
    notification: { title, body },
    data: { type: String(data?.type || ""), ...dataStr },
    android: {
      priority: "high",
      notification: { channelId: "announcements_channel", sound: "default", priority: "high" },
    },
  };
}

/**
 * Process one notification_queue entry: resolve token, send FCM, update/remove entry.
 * @param {object} snapshot - notification_queue/{notificationId} snapshot
 * @param {string} notificationId
 */
async function processNotification(snapshot, notificationId) {
  const notificationData = snapshot.val();
  if (!notificationData || notificationData.processed === true) {
    return;
  }

  logInfo("sendOrderNotificationsV2", "processing", {
    notificationId,
    recipientUserId: notificationData?.recipientUserId,
    title: notificationData?.title ? "(set)" : "(missing)",
  });
  const {
    recipientUserId,
    recipientSocietyId,
    title,
    body,
    data,
    fcmToken: inlineToken,
  } = notificationData;

  if (!recipientUserId || !title || !body) {
    await snapshot.ref.update({
      processed: true,
      error: "Missing required fields",
      processedAt: SERVER_TIMESTAMP,
    });
    return;
  }

  let token = null;
  let platform = "android";

  if (recipientSocietyId && recipientUserId) {
    const tokenSnap = await db
      .ref(`${DB_PATHS.USER_TOKENS}/${recipientSocietyId}/${recipientUserId}`)
      .once("value");
    const tokenData = tokenSnap.val();
    token = getFcmToken(tokenData);
    platform = getPlatformFromTokenData(tokenData || {});
  }
  if (!token && inlineToken) {
    token = getFcmToken(inlineToken);
  }

  if (!token) {
    await snapshot.ref.update({
      processed: true,
      error: "No FCM token found",
      processedAt: SERVER_TIMESTAMP,
    });
    return;
  }

  // Match original payload: type, screen, orderId, societyId (all strings)
  const dataPayload = {
    type: (data && data.type) || "",
    screen: (data && data.screen) || "",
    orderId: String((data && data.orderId) || ""),
    societyId: recipientSocietyId || "",
  };
  const message = buildMessage(token, title, body, dataPayload, platform);

  try {
    const messageId = await messaging.send(message);
    await snapshot.ref.update({
      processed: true,
      messageId,
      processedAt: SERVER_TIMESTAMP,
    });
    logInfo("sendOrderNotificationsV2", "FCM sent", { notificationId, messageId });
  } catch (err) {
    await snapshot.ref.update({
      processed: true,
      error: err?.message || "Send failed",
      processedAt: SERVER_TIMESTAMP,
    });
    logInfo("sendOrderNotificationsV2", "FCM failed", { notificationId, error: err?.message });
  }
}

module.exports = {
  processNotification,
  buildMessage,
};
