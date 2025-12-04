/**
 * Firebase Cloud Functions for Live-In App
 * Handles FCM push notifications for order events
 */

const functions = require('firebase-functions');
const admin = require('firebase-admin');

// Initialize Firebase Admin SDK
admin.initializeApp();

/**
 * Cloud Function: sendOrderNotifications
 * 
 * Listens to notification_queue in Firebase Realtime Database
 * When a new notification is added, it sends an FCM push notification
 * 
 * Trigger: onCreate on /notification_queue/{notificationId}
 */
exports.sendOrderNotifications = functions.database
  .ref('/notification_queue/{notificationId}')
  .onCreate(async (snapshot, context) => {
    const notificationId = context.params.notificationId;
    const notificationData = snapshot.val();
    
    console.log(`Processing notification: ${notificationId}`, notificationData);
    
    // Skip if already processed
    if (notificationData.processed === true) {
      console.log(`Notification ${notificationId} already processed, skipping`);
      return null;
    }
    
    const {
      type,
      recipientUserId,
      recipientSocietyId,
      title,
      body,
      data,
      fcmToken,
      timestamp
    } = notificationData;
    
    // Validate required fields
    if (!recipientUserId || !title || !body) {
      console.error(`Missing required fields for notification ${notificationId}`);
      await snapshot.ref.update({
        processed: true,
        error: 'Missing required fields',
        processedAt: admin.database.ServerValue.TIMESTAMP
      });
      return null;
    }
    
    // Always fetch the latest FCM token from user_tokens (don't rely on cached token in notification)
    // This ensures we always use the most recent valid token
    let token = null;
    
    if (recipientSocietyId && recipientUserId) {
      try {
        const tokenSnapshot = await admin.database()
          .ref(`user_tokens/${recipientSocietyId}/${recipientUserId}`)
          .once('value');
        
        token = tokenSnapshot.val();
        
        if (token) {
          console.log(`✅ Fetched latest FCM token from user_tokens for user: ${recipientUserId}`);
        } else {
          console.warn(`⚠️ No FCM token found in user_tokens for user: ${recipientUserId}, society: ${recipientSocietyId}`);
        }
      } catch (error) {
        console.error(`❌ Error fetching FCM token: ${error.message}`);
      }
    }
    
    // Fallback to token from notification data if not found in user_tokens
    if (!token && fcmToken) {
      token = fcmToken;
      console.log(`⚠️ Using token from notification data (may be outdated): ${token.substring(0, 20)}...`);
    }
    
    // If still no token, mark as processed with error
    if (!token) {
      console.warn(`No FCM token found for user: ${recipientUserId}, society: ${recipientSocietyId}`);
      await snapshot.ref.update({
        processed: true,
        error: 'No FCM token found',
        processedAt: admin.database.ServerValue.TIMESTAMP
      });
      return null;
    }
    
    // Prepare FCM message payload
    const message = {
      token: token,
      notification: {
        title: title,
        body: body,
      },
      data: {
        // Convert all data fields to strings (FCM data must be strings)
        type: type || '',
        screen: (data && data.screen) ? data.screen : '',
        orderId: (data && data.orderId) ? String(data.orderId) : '',
        shopId: (data && data.shopId) ? String(data.shopId) : '',
        shopName: (data && data.shopName) ? String(data.shopName) : '',
        customerName: (data && data.customerName) ? String(data.customerName) : '',
        totalPrice: (data && data.totalPrice) ? String(data.totalPrice) : '',
        orderStatus: (data && data.orderStatus) ? String(data.orderStatus) : '',
        timestamp: (data && data.timestamp) ? String(data.timestamp) : '',
        societyId: recipientSocietyId || '',
        // Chef request specific fields
        requestId: (data && data.requestId) ? String(data.requestId) : '',
        tenantName: (data && data.tenantName) ? String(data.tenantName) : '',
        foodDescription: (data && data.foodDescription) ? String(data.foodDescription) : '',
        chefName: (data && data.chefName) ? String(data.chefName) : '',
        chefPhone: (data && data.chefPhone) ? String(data.chefPhone) : '',
      },
      android: {
        priority: 'high',
        notification: {
          channelId: 'announcements_channel',
          sound: 'default',
          clickAction: 'FLUTTER_NOTIFICATION_CLICK', // For Android deep linking
        },
      },
      apns: {
        payload: {
          aps: {
            sound: 'default',
            badge: 1,
          },
        },
      },
      // Web push configuration (if needed)
      webpush: {
        notification: {
          title: title,
          body: body,
          icon: '/assets/logo.png',
        },
      },
    };
    
    try {
      // Send FCM message
      console.log(`Sending FCM message to token: ${token.substring(0, 20)}...`);
      const response = await admin.messaging().send(message);
      
      console.log(`✅ Successfully sent FCM message: ${response} for notification ${notificationId}`);
      
      // Mark notification as processed
      await snapshot.ref.update({
        processed: true,
        sentAt: admin.database.ServerValue.TIMESTAMP,
        messageId: response,
        processedAt: admin.database.ServerValue.TIMESTAMP
      });
      
      return null;
    } catch (error) {
      console.error(`❌ Error sending FCM message for notification ${notificationId}:`, error);
      
      // Handle specific FCM errors
      let errorMessage = error.message;
      let shouldRetry = false;
      
      if (error.code === 'messaging/invalid-registration-token' ||
          error.code === 'messaging/registration-token-not-registered') {
        // Token is invalid or unregistered - this means the token in database is stale
        errorMessage = 'Invalid or unregistered FCM token - user needs to refresh token by logging in again';
        console.error(`❌ Token is invalid for user ${recipientUserId}. User should re-login to refresh token.`);
        console.error(`   Current token: ${token.substring(0, 30)}...`);
        
        // Optionally: Delete the invalid token from database to force refresh
        // But we'll leave it so the user can see what happened
      } else {
        // Other errors - might be retryable
        shouldRetry = true;
      }
      
      // Mark notification with error
      await snapshot.ref.update({
        processed: true,
        error: errorMessage,
        errorCode: error.code || 'unknown',
        processedAt: admin.database.ServerValue.TIMESTAMP,
        retryable: shouldRetry
      });
      
      return null;
    }
  });

/**
 * Cleanup function to remove old processed notifications
 * Runs daily to keep the notification_queue clean
 */
exports.cleanupOldNotifications = functions.pubsub
  .schedule('every 24 hours')
  .onRun(async (context) => {
    console.log('Starting cleanup of old notifications...');
    
    const db = admin.database();
    const queueRef = db.ref('notification_queue');
    
    // Get notifications older than 7 days
    const sevenDaysAgo = Date.now() - (7 * 24 * 60 * 60 * 1000);
    
    try {
      const snapshot = await queueRef
        .orderByChild('timestamp')
        .endAt(sevenDaysAgo)
        .once('value');
      
      const updates = {};
      let deletedCount = 0;
      
      snapshot.forEach((child) => {
        const notification = child.val();
        // Only delete processed notifications
        if (notification.processed === true) {
          updates[child.key] = null;
          deletedCount++;
        }
      });
      
      if (Object.keys(updates).length > 0) {
        await queueRef.update(updates);
        console.log(`✅ Cleaned up ${deletedCount} old processed notifications`);
      } else {
        console.log('No old notifications to clean up');
      }
      
      return null;
    } catch (error) {
      console.error('Error during cleanup:', error);
      return null;
    }
  });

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

