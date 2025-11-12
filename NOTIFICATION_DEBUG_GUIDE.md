# Notification System Debug Guide

## 🔍 Complete Notification Flow

### 1. **FCM Token Registration** (When User Logs In/Registers)

**Locations where tokens are registered:**
- ✅ `MainActivity.verifyUserStatusAndNavigate()` - When user logs in via MainActivity
- ✅ `LoginFragment` - When user logs in via LoginFragment
- ✅ `AccountSetupFragment` - When new user registers
- ✅ `AccountApprovalFragment` - When user gets approved

**Token Storage:**
- Path: `user_tokens/{societyId}/{userId}`
- Value: FCM token string

**How to Verify:**
1. Login/Register to app
2. Check Firebase Console → Realtime Database → `user_tokens/{societyId}/{userId}`
3. Should see a long token string

**Log Messages to Look For:**
```
✅ FCM token registered successfully for user: {userId}
```

---

### 2. **Order Placement** (Shop Owner Notification)

**Flow:**
1. Customer places order
2. `ShopRepositoryImpl.placeOrderFromCart()` is called
3. `OrderNotificationHelper.notifyShopOwnerNewOrder()` is called
4. Notification is queued to `notification_queue/`
5. Cloud Functions processes the queue
6. FCM message sent to shop owner

**Notification Data:**
- Type: `new_order`
- Recipient: Shop owner's userId
- Title: "New Order Received! 🛒"
- Body: "You have a new order from {customerName} for ₹{totalPrice}"

**How to Verify:**
1. Place an order as a customer
2. Check Firebase Console → Realtime Database → `notification_queue/`
3. Should see a new entry with:
   - `type: "new_order"`
   - `recipientUserId: {shopOwnerId}`
   - `processed: false` (initially)
4. Wait a few seconds, check again - should be `processed: true`

**Log Messages to Look For:**
```
✅ Notification queued successfully for shop owner: {shopOwnerId}
   Notification ID: {notificationId}
   Order ID: {orderId}, Shop ID: {shopId}
   Token available: true/false
```

---

### 3. **Order Status Update** (Customer Notification)

**Flow:**
1. Shop owner updates order status to "Completed" or "Cancelled"
2. `ShopRepositoryImpl.updateOrderStatus()` is called
3. `OrderNotificationHelper.notifyCustomerOrderCompleted()` or `notifyCustomerOrderCancelled()` is called
4. Notification is queued to `notification_queue/`
5. Cloud Functions processes the queue
6. FCM message sent to customer

**Notification Types:**
- `order_completed` - When order is marked as completed
- `order_cancelled` - When order is cancelled

**How to Verify:**
1. As shop owner, mark an order as "Completed" or "Cancelled"
2. Check Firebase Console → Realtime Database → `notification_queue/`
3. Should see a new entry with the appropriate type
4. Wait a few seconds, check again - should be `processed: true`

**Log Messages to Look For:**
```
✅ Notification queued successfully for customer: {customerId}
   Notification ID: {notificationId}
   Order ID: {orderId}, Status: {orderStatus}
   Token available: true/false
```

---

### 4. **Cloud Functions Processing**

**Function:** `sendOrderNotifications` (us-central1)

**What it does:**
1. Listens to `notification_queue/{notificationId}` onCreate
2. Fetches latest FCM token from `user_tokens/{societyId}/{userId}`
3. Sends FCM message to the user
4. Marks notification as `processed: true`

**How to Verify:**
1. Go to Firebase Console → Functions → Logs
2. Look for logs like:
   ```
   Processing notification: {notificationId}
   ✅ Fetched latest FCM token from user_tokens for user: {userId}
   ✅ Successfully sent FCM message: {messageId}
   ```

**Common Errors:**
- `No FCM token found` - Token not registered (user needs to login again)
- `Invalid or unregistered FCM token` - Token expired (user needs to login again)
- `Missing required fields` - Notification data incomplete

---

## 🐛 Troubleshooting

### Issue: No notifications received

**Check 1: FCM Token Registration**
- ✅ Verify token exists in `user_tokens/{societyId}/{userId}`
- ✅ Check Logcat for "✅ FCM token registered successfully"
- ✅ If missing, user needs to login again

**Check 2: Notification Queue**
- ✅ Verify notification is queued in `notification_queue/`
- ✅ Check Logcat for "✅ Notification queued successfully"
- ✅ If missing, check if `OrderNotificationHelper` is being called

**Check 3: Cloud Functions**
- ✅ Check Firebase Console → Functions → Logs
- ✅ Look for errors or processing messages
- ✅ Verify function is deployed: `firebase deploy --only functions`

**Check 4: Notification Permissions**
- ✅ Android 13+: Settings → Apps → Your App → Notifications (should be enabled)
- ✅ Check Logcat for "✅ Notification permission already granted"

**Check 5: Notification Channel**
- ✅ Check Logcat for "✅ Notification channel created: announcements_channel"
- ✅ Android 8.0+: Channel must be created before sending notifications

---

### Issue: Notifications queued but not sent

**Possible Causes:**
1. **Invalid FCM Token**
   - Token expired or invalid
   - Solution: User needs to login again to refresh token

2. **Cloud Functions Not Deployed**
   - Functions not running
   - Solution: Deploy functions: `firebase deploy --only functions`

3. **Missing Required Fields**
   - Notification data incomplete
   - Solution: Check Cloud Functions logs for errors

4. **Network Issues**
   - FCM service unavailable
   - Solution: Check internet connection

---

## 📋 Testing Checklist

### Test 1: Existing User Login
- [ ] Login with existing account
- [ ] Check `user_tokens/{societyId}/{userId}` - token should exist
- [ ] Place an order
- [ ] Check `notification_queue/` - notification should be queued
- [ ] Check Cloud Functions logs - should see processing
- [ ] Shop owner should receive notification

### Test 2: New User Registration
- [ ] Register new account
- [ ] Complete account setup
- [ ] Wait for approval (or auto-approve if tenant)
- [ ] Check `user_tokens/{societyId}/{userId}` - token should exist
- [ ] Place an order
- [ ] Check `notification_queue/` - notification should be queued
- [ ] Shop owner should receive notification

### Test 3: Order Status Update
- [ ] As shop owner, mark order as "Completed"
- [ ] Check `notification_queue/` - notification should be queued
- [ ] Check Cloud Functions logs - should see processing
- [ ] Customer should receive notification

### Test 4: Order Cancellation
- [ ] As shop owner, cancel an order
- [ ] Check `notification_queue/` - notification should be queued
- [ ] Check Cloud Functions logs - should see processing
- [ ] Customer should receive notification

---

## 🔧 Manual Testing Commands

### Check FCM Token in Firebase Console
```
Path: user_tokens/{societyId}/{userId}
Expected: Long token string (starts with letters/numbers)
```

### Check Notification Queue
```
Path: notification_queue/{notificationId}
Expected Fields:
- type: "new_order" | "order_completed" | "order_cancelled"
- recipientUserId: {userId}
- recipientSocietyId: {societyId}
- title: {notification title}
- body: {notification body}
- processed: true/false
- timestamp: {timestamp}
```

### Check Cloud Functions Logs
```
Firebase Console → Functions → Logs
Look for:
- "Processing notification: {id}"
- "✅ Fetched latest FCM token"
- "✅ Successfully sent FCM message"
- "❌ Error" (if any errors)
```

---

## 📝 Key Files

1. **FCM Token Management:**
   - `firebase/src/main/java/com/livein/tenant/firebase/messaging/FCMTokenManager.kt`

2. **Notification Helper:**
   - `shops/src/main/java/com/livein/tenant/shops/utils/OrderNotificationHelper.kt`

3. **Order Placement:**
   - `shops/src/main/java/com/livein/tenant/shops/data/repository/impl/ShopRepositoryImpl.kt`

4. **Cloud Functions:**
   - `functions/index.js`

5. **Login/Registration:**
   - `onboarding/src/main/java/com/livein/tenant/onboarding/ui/fragments/LoginFragment.kt`
   - `account/src/main/java/com/livein/tenant/account/ui/fragments/AccountSetupFragment.kt`
   - `account/src/main/java/com/livein/tenant/account/ui/fragments/AccountApprovalFragment.kt`
   - `app/src/main/java/com/livein/tenant/MainActivity.kt`

---

## ✅ Summary

The notification system should work for:
- ✅ **Existing users** - Tokens registered on login
- ✅ **New users** - Tokens registered during account setup
- ✅ **Shop owners** - Receive notifications when orders are placed
- ✅ **Customers** - Receive notifications when orders are completed/cancelled

If notifications are not working, follow the troubleshooting steps above and check the logs at each stage of the flow.

