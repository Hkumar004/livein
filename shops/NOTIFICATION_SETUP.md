# Order Notification System Setup Guide

## Overview

This notification system sends Firebase Cloud Messaging (FCM) push notifications for order events:
- **Shop Owners**: Receive notification when a new order is placed
- **Customers**: Receive notification when their order is completed or cancelled

## Architecture

The notification system uses a **queue-based approach**:
1. Android app writes notification requests to Firebase Realtime Database (`notification_queue/`)
2. Cloud Functions (or backend service) processes the queue and sends FCM messages
3. Android app receives notifications and navigates to the appropriate screen

## Firebase Database Structure

```
notification_queue/
  {notificationId}/
    type: "new_order" | "order_completed" | "order_cancelled"
    recipientUserId: "user_id"
    recipientSocietyId: "society_id"
    title: "Notification Title"
    body: "Notification Body"
    data: {
      orderId: "order_id"
      shopId: "shop_id"
      shopName: "Shop Name"
      customerName: "Customer Name"
      totalPrice: 150.00
      orderStatus: "placed"
      timestamp: 1234567890
      screen: "shop_orders" | "customer_orders"
    }
    fcmToken: "fcm_token_string"
    timestamp: 1234567890
```

## Cloud Functions Setup

### Option 1: Firebase Cloud Functions (Recommended)

Create a Cloud Function that listens to `notification_queue` and sends FCM messages:

```javascript
const functions = require('firebase-functions');
const admin = require('firebase-admin');
admin.initializeApp();

exports.sendOrderNotifications = functions.database
  .ref('/notification_queue/{notificationId}')
  .onCreate(async (snapshot, context) => {
    const notificationData = snapshot.val();
    
    // Skip if already processed
    if (notificationData.processed) {
      return null;
    }
    
    const { fcmToken, title, body, data, recipientUserId, recipientSocietyId } = notificationData;
    
    // If no token, try to fetch from user_tokens
    let token = fcmToken;
    if (!token && recipientSocietyId && recipientUserId) {
      const tokenSnapshot = await admin.database()
        .ref(`user_tokens/${recipientSocietyId}/${recipientUserId}`)
        .once('value');
      token = tokenSnapshot.val();
    }
    
    if (!token) {
      console.log(`No FCM token found for user: ${recipientUserId}`);
      // Mark as processed to avoid retrying
      await snapshot.ref.update({ processed: true, error: 'No FCM token' });
      return null;
    }
    
    // Prepare FCM message
    const message = {
      token: token,
      notification: {
        title: title,
        body: body,
      },
      data: {
        type: notificationData.type,
        screen: data.screen || '',
        orderId: data.orderId || '',
        shopId: data.shopId || '',
        societyId: recipientSocietyId || '',
        ...data
      },
      android: {
        priority: 'high',
        notification: {
          channelId: 'announcements_channel',
          sound: 'default',
        },
      },
      apns: {
        payload: {
          aps: {
            sound: 'default',
          },
        },
      },
    };
    
    try {
      // Send FCM message
      const response = await admin.messaging().send(message);
      console.log('Successfully sent message:', response);
      
      // Mark as processed
      await snapshot.ref.update({ 
        processed: true, 
        sentAt: admin.database.ServerValue.TIMESTAMP,
        messageId: response 
      });
      
      // Clean up old notifications (optional)
      await cleanupOldNotifications();
      
      return null;
    } catch (error) {
      console.error('Error sending message:', error);
      
      // Mark with error but don't delete (for debugging)
      await snapshot.ref.update({ 
        processed: true, 
        error: error.message 
      });
      
      return null;
    }
  });

// Cleanup function to remove old processed notifications
async function cleanupOldNotifications() {
  const oneDayAgo = Date.now() - (24 * 60 * 60 * 1000);
  const queueRef = admin.database().ref('notification_queue');
  const snapshot = await queueRef
    .orderByChild('timestamp')
    .endAt(oneDayAgo)
    .once('value');
  
  const updates = {};
  snapshot.forEach((child) => {
    if (child.val().processed) {
      updates[child.key] = null;
    }
  });
  
  if (Object.keys(updates).length > 0) {
    await queueRef.update(updates);
  }
}
```

### Option 2: Backend Service (Alternative)

If you prefer a separate backend service, you can:

1. **Set up a Node.js/Express server** that:
   - Listens to Firebase Realtime Database changes
   - Sends FCM messages using `firebase-admin` SDK
   - Handles token refresh and retries

2. **Use Firebase Admin SDK** in your backend:
```javascript
const admin = require('firebase-admin');
admin.initializeApp({
  credential: admin.credential.cert(serviceAccount),
  databaseURL: 'https://your-project.firebaseio.com'
});

// Listen to notification_queue
const db = admin.database();
const queueRef = db.ref('notification_queue');

queueRef.on('child_added', async (snapshot) => {
  const notification = snapshot.val();
  if (!notification.processed) {
    // Send FCM message
    // Mark as processed
  }
});
```

## Firebase Security Rules

Add these rules to `database.rules.json`:

```json
{
  "rules": {
    "notification_queue": {
      ".read": "auth != null",
      ".write": "auth != null",
      "$notificationId": {
        ".validate": "newData.hasChildren(['type', 'recipientUserId', 'title', 'body'])"
      }
    },
    "user_tokens": {
      "$societyId": {
        "$userId": {
          ".read": "auth != null && (auth.uid == $userId || root.child('users').child(auth.uid).child('role').val() == 'admin')",
          ".write": "auth != null && auth.uid == $userId"
        }
      }
    }
  }
}
```

## Testing

### Test Notification Flow:

1. **Place an order** from the Android app
2. **Check Firebase Console** → Realtime Database → `notification_queue/`
3. **Verify** that a notification request was created
4. **Check Cloud Functions logs** to see if the function processed it
5. **Verify** that the shop owner received the notification

### Manual Testing:

You can manually create a notification in Firebase Console:

```json
{
  "type": "new_order",
  "recipientUserId": "shop_owner_user_id",
  "recipientSocietyId": "society_id",
  "title": "Test Notification",
  "body": "This is a test notification",
  "data": {
    "orderId": "test_order_123",
    "shopId": "shop_id",
    "screen": "shop_orders"
  },
  "fcmToken": "fcm_token_here",
  "timestamp": 1234567890
}
```

## Troubleshooting

### Notifications not being sent:

1. **Check FCM token**: Verify that `user_tokens/{societyId}/{userId}` contains a valid token
2. **Check Cloud Functions logs**: Look for errors in Firebase Console → Functions → Logs
3. **Verify notification queue**: Check if notifications are being created in `notification_queue/`
4. **Check notification permissions**: Ensure the app has notification permissions on the device

### Token refresh:

FCM tokens can change. The app automatically updates tokens in `user_tokens/` when:
- App is reinstalled
- App data is cleared
- Token is refreshed by Firebase

The notification system will automatically fetch the latest token when sending notifications.

## Notification Types

### 1. New Order (Shop Owner)
- **Type**: `new_order`
- **Recipient**: Shop owner (`shop.ownerUserId`)
- **Screen**: `shop_orders`
- **Trigger**: When `placeOrder()` or `placeOrderFromCart()` is called

### 2. Order Completed (Customer)
- **Type**: `order_completed`
- **Recipient**: Customer (`order.customerUserId`)
- **Screen**: `customer_orders`
- **Trigger**: When `updateOrderStatus()` is called with status `"completed"`

### 3. Order Cancelled (Customer)
- **Type**: `order_cancelled`
- **Recipient**: Customer (`order.customerUserId`)
- **Screen**: `customer_orders`
- **Trigger**: When `updateOrderStatus()` is called with status `"cancelled"`

## Future Enhancements

- Add notification preferences (users can opt-out)
- Add notification history
- Support for batch notifications
- Rich notifications with images
- Notification actions (e.g., "Mark as Read", "View Order")

