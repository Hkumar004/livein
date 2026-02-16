"use strict";

/**
 * Notification route exports. Database triggers and scheduled jobs.
 * @module routes/notificationRoutes
 */

const { onValueCreated } = require("firebase-functions/v2/database");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { processNotification } = require("../modules/notifications/processNotificationQueue");
const { processInstantNotification } = require("../modules/instantFood/processInstantNotification");
const { db } = require("../config/firebase");
const { DB_PATHS } = require("../config/constants");
const { logInfo } = require("../core/errorHandler");

// Same name and ref as Android: sendOrderNotificationsV2, "/notification_queue/{notificationId}"
exports.sendOrderNotificationsV2 = onValueCreated(
  { region: "us-central1", ref: `/${DB_PATHS.NOTIFICATION_QUEUE}/{notificationId}` },
  async (event) => {
    const snapshot = event.data;
    const notificationId = event.params.notificationId;
    await processNotification(snapshot, notificationId);
  }
);

exports.processInstantNotificationQueue = onValueCreated(
  { region: "us-central1", ref: `/${DB_PATHS.INSTANT_NOTIFICATION_QUEUE}/{notificationId}` },
  async (event) => {
    const snapshot = event.data;
    const notificationId = event.params.notificationId;
    await processInstantNotification(snapshot, notificationId);
  }
);

// Same name and schedule as Android: cleanupOldNotificationsV2, "every 24 hours"
exports.cleanupOldNotificationsV2 = onSchedule(
  { region: "us-central1", schedule: "every 24 hours" },
  async () => {
    logInfo("cleanupOldNotificationsV2", "scheduled run started");
    const queueRef = db.ref(DB_PATHS.NOTIFICATION_QUEUE);
    const sevenDaysAgo = Date.now() - 7 * 24 * 60 * 60 * 1000;
    const snapshot = await queueRef.orderByChild("timestamp").endAt(sevenDaysAgo).once("value");
    const updates = {};
    snapshot.forEach((child) => {
      const val = child.val();
      if (val && val.processed === true) updates[child.key] = null;
    });
    const count = Object.keys(updates).length;
    if (count) await queueRef.update(updates);
    logInfo("cleanupOldNotificationsV2", "scheduled run completed", { removed: count });
  }
);
