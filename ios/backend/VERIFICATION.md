# iOS Backend — Verification vs Original (Android) Functions

This document confirms that all **already working** Cloud Functions from `Live  in/Livein_User/functions/index.js` have been copied and rewritten correctly and will give the **same behavior** after deploying this backend.

**Names and content are kept the same** so that when you redeploy from this new folder, the deployed function names and behaviour match the Android project exactly: `createRazorpayOrderV2`, `verifyRazorpayPaymentV2`, `sendOrderNotificationsV2`, `cleanupOldNotificationsV2`.

---

## 1. createRazorpayOrderV2

| Aspect | Original | iOS backend | Parity |
|--------|----------|-------------|--------|
| Trigger | onCall (auth required) | onCall + requireAuth | Yes |
| Input | amount, currency, receipt, notes? | Same (requireKeys) | Yes |
| Validation | !amount \|\| !currency \|\| !receipt → invalid-argument | requireKeys + requireNonEmptyString(receipt) | Yes |
| Razorpay | getRazorpay() with hardcoded keys | getRazorpayConfig() from config/env | Yes* |
| Return | Full Razorpay order object | Same (order from razorpay.orders.create) | Yes |
| Error | HttpsError internal, msg from error.error.description or message | throwHttpsError, same msg handling | Yes |

*Razorpay: Original used hardcoded keys in code. This backend uses `firebase functions:config:set razorpay.key_id` and `razorpay.key_secret` (or env). **You must set config before deploy** or createOrder/verifyMessPayment will throw "Razorpay is not configured".

---

## 2. verifyRazorpayPaymentV2

| Aspect | Original | iOS backend | Parity |
|--------|----------|-------------|--------|
| Trigger | onCall (auth required) | onCall + requireAuth | Yes |
| Input | razorpay_order_id, razorpay_payment_id, razorpay_signature, subscriptionData | Same | Yes |
| subscriptionData | userId, societyId, childInfo.name, parentInfo.phoneNumber required | validateMessSubscriptionData() same checks | Yes |
| Signature | HMAC SHA256 orderId\|paymentId | verifyRazorpaySignature() same | Yes |
| userId match | userId === auth.uid else permission-denied | assertUserMatch() | Yes |
| DB write | mess_subscriptions/{societyId}/{userId}.push(payload) | Same path, ref.push(), payload with ...subscriptionData, razorpay_*, status, updatedAt | Yes |
| Return | { success: true } | Same | Yes |

---

## 3. sendOrderNotificationsV2 (notification_queue trigger)

| Aspect | Original | iOS backend | Parity |
|--------|----------|-------------|--------|
| Trigger | onValueCreated("/notification_queue/{notificationId}") | onValueCreated ref: "/notification_queue/{notificationId}" | Yes |
| Early exit | !notificationData \|\| processed === true → return | Same | Yes |
| Required | recipientUserId, title, body | Same; update processed + error if missing | Yes |
| Token | user_tokens/{recipientSocietyId}/{recipientUserId} else fcmToken | Same; getFcmToken() handles string or { token } object | Yes |
| No token | update processed, error "No FCM token found" | Same | Yes |
| Message (Android) | token, notification, data (type, screen, orderId, societyId), android | Same; dataPayload built with type, screen, orderId, societyId | Yes |
| Message (iOS) | Original had no apns | We add apns/aps when platform is ios (improvement) | Better |
| processedAt | ServerValue.TIMESTAMP | ServerValue.TIMESTAMP | Yes |
| On send success/error | update processed, messageId or error | Same | Yes |

Export: We export **sendOrderNotificationsV2** only (same name as Android). No alternate export name, so the deployed list matches the original.

---

## 4. cleanupOldNotificationsV2

| Aspect | Original | iOS backend | Parity |
|--------|----------|-------------|--------|
| Schedule | every 24 hours | Same | Yes |
| Query | notification_queue orderByChild("timestamp").endAt(7 days ago) | Same | Yes |
| Delete | For each child where processed === true, set updates[key] = null | Same; guard val && val.processed | Yes |
| update | queueRef.update(updates) if any | Same | Yes |

---

## 5. Summary of fixes applied

1. **sendOrderNotificationsV2** — Exported so the trigger has the same name as the original.
2. **processedAt** — Uses `admin.database.ServerValue.TIMESTAMP` instead of `Date.now()` to match original.
3. **Notification ref** — Uses `"/notification_queue/{notificationId}"` (leading slash) to match original.
4. **FCM data** — Built with exact keys: type, screen, orderId, societyId (all strings).
5. **cleanup** — Null guard on child.val() before reading .processed.

---

## 6. Before you deploy

1. Set Razorpay config:  
   `firebase functions:config:set razorpay.key_id="YOUR_KEY" razorpay.key_secret="YOUR_SECRET"`

2. Point Firebase to this backend (e.g. in firebase.json):  
   `"functions": { "source": "ios/backend" }`

3. Deploy:  
   `firebase deploy --only functions`

After deploy, **createRazorpayOrderV2**, **verifyRazorpayPaymentV2**, **sendOrderNotificationsV2**, and **cleanupOldNotificationsV2** will behave the same as the original. Instant Food exports are additional and do not replace any existing behavior.
