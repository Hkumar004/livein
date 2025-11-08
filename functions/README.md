# Firebase Cloud Functions - Order Notifications

This directory contains Firebase Cloud Functions that send FCM (Firebase Cloud Messaging) push notifications for order events in the Live-In app.

## Quick Start

### 1. Install Dependencies

```bash
cd functions
npm install
```

### 2. Deploy Functions

```bash
firebase deploy --only functions
```

That's it! The functions are now live and will automatically send FCM push notifications.

## Functions

### `sendOrderNotifications`

**Trigger**: Database write to `/notification_queue/{notificationId}`

**What it does**:
- Listens for new notifications in the queue
- Fetches FCM token from `user_tokens/{societyId}/{userId}`
- Sends FCM push notification to the recipient
- Marks notification as processed

**Notification Types**:
- `new_order` - Sent to shop owner when order is placed
- `order_completed` - Sent to customer when order is completed
- `order_cancelled` - Sent to customer when order is cancelled

### `cleanupOldNotifications`

**Trigger**: Scheduled (runs every 24 hours)

**What it does**:
- Removes processed notifications older than 7 days
- Keeps the `notification_queue` clean

### `sendTestNotification`

**Trigger**: HTTP POST request

**What it does**:
- Manual testing endpoint
- Send test FCM notifications

**Usage**:
```bash
curl -X POST https://YOUR_REGION-YOUR_PROJECT.cloudfunctions.net/sendTestNotification \
  -H "Content-Type: application/json" \
  -d '{
    "token": "FCM_TOKEN_HERE",
    "title": "Test",
    "body": "This is a test notification"
  }'
```

## How It Works

1. **Android app** places/updates an order
2. **OrderNotificationHelper** writes notification to `notification_queue/`
3. **Cloud Function** (`sendOrderNotifications`) triggers automatically
4. **Function** fetches FCM token and sends push notification
5. **Android app** receives notification and navigates to correct screen

## Testing

### Test Locally

```bash
firebase emulators:start --only functions,database
```

Then add a notification to `notification_queue/` in Firebase Console.

### Test in Production

1. Place an order from the Android app
2. Check Firebase Console → Functions → Logs
3. Verify notification was sent
4. Check device for push notification

## Monitoring

- **Logs**: `firebase functions:log`
- **Console**: Firebase Console → Functions → Logs
- **Metrics**: Firebase Console → Functions → Usage

## Troubleshooting

See [DEPLOYMENT_GUIDE.md](./DEPLOYMENT_GUIDE.md) for detailed troubleshooting.

## Files

- `index.js` - Main Cloud Functions code
- `package.json` - Node.js dependencies
- `DEPLOYMENT_GUIDE.md` - Detailed deployment instructions
- `.gitignore` - Git ignore rules
- `.eslintrc.js` - ESLint configuration

