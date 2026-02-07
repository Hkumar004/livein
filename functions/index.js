/***********************
 * Imports (Gen-2)
 ***********************/
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onValueCreated } = require("firebase-functions/v2/database");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const admin = require("firebase-admin");

if (!admin.apps.length) {
  admin.initializeApp();
}

const RAZORPAY_KEY_ID = "rzp_live_rqQ9CJZRxykfqC";
const RAZORPAY_KEY_SECRET = "mjWAqAApFGju4cr9yaFPHoXp";

/***********************
 * Razorpay helper
 ***********************/
function getRazorpay() {
  const Razorpay = require("razorpay");
  return new Razorpay({
    key_id: RAZORPAY_KEY_ID,
    key_secret: RAZORPAY_KEY_SECRET,
  });
}

/***********************
 * createRazorpayOrder
 ***********************/
exports.createRazorpayOrderV2 = onCall(async (request) => {
  try {
    const { auth, data } = request;

    console.log("createRazorpayOrderV2 called");
    console.log("Auth UID:", auth?.uid);
    console.log("Incoming data:", data);

    if (!auth) {
      throw new HttpsError("unauthenticated", "User must be logged in");
    }

    const { amount, currency, receipt, notes } = data;

    if (!amount || !currency || !receipt) {
      throw new HttpsError("invalid-argument", "Missing required order details");
    }

    console.log("Using Razorpay keys:");
    console.log("Key ID:", RAZORPAY_KEY_ID);
    console.log("Key Secret present:", !!RAZORPAY_KEY_SECRET);

    const razorpay = getRazorpay();

    console.log("Creating Razorpay order...");

    const order = await razorpay.orders.create({
      amount,
      currency,
      receipt,
      notes: notes || {},
    });

    console.log("Razorpay order created:", order.id);

    return order;

  } catch (error) {
    console.error("createRazorpayOrderV2 FAILED");
    console.error("Error message:", error.message);
    console.error("Full error:", error);

    let msg = error.message || "Order creation failed";

    // Check for Razorpay specific error structure
    if (error.error && error.error.description) {
      msg = error.error.description;
    }

    throw new HttpsError("internal", msg, error);
  }
});


/***********************
 * verifyRazorpayPayment
 ***********************/
exports.verifyRazorpayPaymentV2 = onCall(async (request) => {
  const { auth, data } = request;

  if (!auth) {
    throw new HttpsError("unauthenticated", "User must be logged in");
  }

  const {
    razorpay_order_id,
    razorpay_payment_id,
    razorpay_signature,
    subscriptionData,
  } = data;

  const crypto = require("crypto");
  const hmac = crypto.createHmac(
    "sha256",
    RAZORPAY_KEY_SECRET
  );

  hmac.update(`${razorpay_order_id}|${razorpay_payment_id}`);

  if (hmac.digest("hex") !== razorpay_signature) {
    throw new HttpsError("data-loss", "Payment verification failed");
  }

  const { userId, societyId, childInfo, parentInfo } = subscriptionData;

  if (userId !== auth.uid) {
    throw new HttpsError("permission-denied", "User ID mismatch");
  }

  if (!childInfo || !childInfo.name || !parentInfo || !parentInfo.phoneNumber) {
    throw new HttpsError("invalid-argument", "Missing child or parent info");
  }

  await admin.database()
    .ref(`mess_subscriptions/${societyId}/${userId}`)
    .push()
    .set({
      ...subscriptionData,
      razorpay_payment_id,
      razorpay_order_id,
      status: "active",
      updatedAt: admin.database.ServerValue.TIMESTAMP,
    });

  return { success: true };
});

/***********************
 * sendOrderNotifications
 ***********************/
exports.sendOrderNotificationsV2 = onValueCreated(
  "/notification_queue/{notificationId}",
  async (event) => {
    const snapshot = event.data;
    const notificationId = event.params.notificationId;
    const notificationData = snapshot.val();

    if (!notificationData || notificationData.processed === true) {
      return;
    }

    const {
      recipientUserId,
      recipientSocietyId,
      title,
      body,
      data,
      fcmToken,
    } = notificationData;

    if (!recipientUserId || !title || !body) {
      await snapshot.ref.update({
        processed: true,
        error: "Missing required fields",
        processedAt: admin.database.ServerValue.TIMESTAMP,
      });
      return;
    }

    let token = null;

    if (recipientSocietyId && recipientUserId) {
      const tokenSnap = await admin.database()
        .ref(`user_tokens/${recipientSocietyId}/${recipientUserId}`)
        .once("value");
      token = tokenSnap.val();
    }

    if (!token && fcmToken) {
      token = fcmToken;
    }

    if (!token) {
      await snapshot.ref.update({
        processed: true,
        error: "No FCM token found",
        processedAt: admin.database.ServerValue.TIMESTAMP,
      });
      return;
    }

    const message = {
      token,
      notification: { title, body },
      data: {
        type: data?.type || "",
        screen: data?.screen || "",
        orderId: String(data?.orderId || ""),
        societyId: recipientSocietyId || "",
      },
      android: {
        priority: "high",
        notification: {
          channelId: "announcements_channel",
          sound: "default",
        },
      },
    };

    try {
      const response = await admin.messaging().send(message);
      await snapshot.ref.update({
        processed: true,
        messageId: response,
        processedAt: admin.database.ServerValue.TIMESTAMP,
      });
    } catch (error) {
      await snapshot.ref.update({
        processed: true,
        error: error.message,
        processedAt: admin.database.ServerValue.TIMESTAMP,
      });
    }
  }
);

/***********************
 * cleanupOldNotifications (daily)
 ***********************/
exports.cleanupOldNotificationsV2 = onSchedule(
  "every 24 hours",
  async () => {
    const db = admin.database();
    const queueRef = db.ref("notification_queue");

    const sevenDaysAgo = Date.now() - 7 * 24 * 60 * 60 * 1000;

    const snapshot = await queueRef
      .orderByChild("timestamp")
      .endAt(sevenDaysAgo)
      .once("value");

    const updates = {};

    snapshot.forEach((child) => {
      if (child.val().processed === true) {
        updates[child.key] = null;
      }
    });

    if (Object.keys(updates).length) {
      await queueRef.update(updates);
    }
  }
);

/**
 * HTTP function to manually trigger notification (for testing)
 * DISABLED: Requires Cloud Functions Admin permission
 * To enable: Ask project owner to grant "Cloud Functions Admin" role
 *
 * Usage: POST to https://YOUR_REGION-YOUR_PROJECT.cloudfunctions.net/sendTestNotification
 */
// exports.sendTestNotification = functions.https.onRequest(async (req, res) => {
//   // Only allow POST requests
//   if (req.method !== 'POST') {
//     res.status(405).send('Method Not Allowed');
//     return;
//   }
//
//   const { token, title, body, data } = req.body;
//
//   if (!token || !title || !body) {
//     res.status(400).json({
//       error: 'Missing required fields: token, title, body'
//     });
//     return;
//   }
//
//   try {
//     const message = {
//       token: token,
//       notification: {
//         title: title,
//         body: body,
//       },
//       data: data || {},
//       android: {
//         priority: 'high',
//         notification: {
//           channelId: 'announcements_channel',
//           sound: 'default',
//         },
//       },
//     };
//
//     const response = await admin.messaging().send(message);
//
//     res.status(200).json({
//       success: true,
//       messageId: response,
//       message: 'Test notification sent successfully'
//     });
//   } catch (error) {
//     console.error('Error sending test notification:', error);
//     res.status(500).json({
//       success: false,
//       error: error.message,
//       code: error.code
//     });
//   }
// });

