# Firebase Cloud Functions Deployment Guide

## Prerequisites

1. **Node.js 18+** installed on your machine
2. **Firebase CLI** installed globally:
   ```bash
   npm install -g firebase-tools
   ```
3. **Firebase project** set up (you already have this)
4. **Firebase Admin SDK** service account key (for local testing)

## Initial Setup

### 1. Login to Firebase

```bash
firebase login
```

### 2. Initialize Functions (if not already done)

```bash
cd functions
npm install
```

### 3. Set Firebase Project

```bash
firebase use --add
# Select your project: live-in-project-dc7bd
```

Or if you already have a `.firebaserc` file, make sure it points to the correct project.

## Deployment

### Deploy All Functions

```bash
firebase deploy --only functions
```

### Deploy Specific Function

```bash
firebase deploy --only functions:sendOrderNotifications
```

### Deploy with Environment Variables

If you need to set environment variables:

```bash
firebase functions:config:set some.key="value"
firebase deploy --only functions
```

## Testing Locally

### 1. Start Firebase Emulators

```bash
firebase emulators:start --only functions,database
```

### 2. Test the Function

You can test by:
- Adding a notification to `notification_queue/` in Firebase Console
- Or using the HTTP test endpoint (if emulator supports it)

### 3. View Logs

```bash
firebase functions:log
```

Or view in Firebase Console: Functions → Logs

## Function Details

### `sendOrderNotifications`

- **Trigger**: Database write to `/notification_queue/{notificationId}`
- **Purpose**: Sends FCM push notifications when orders are placed/updated
- **Region**: Default (us-central1)

### `cleanupOldNotifications`

- **Trigger**: Scheduled (runs every 24 hours)
- **Purpose**: Removes old processed notifications (older than 7 days)
- **Region**: Default (us-central1)

### `sendTestNotification`

- **Trigger**: HTTP request
- **Purpose**: Manual testing endpoint
- **URL**: `https://YOUR_REGION-YOUR_PROJECT.cloudfunctions.net/sendTestNotification`
- **Method**: POST
- **Body**:
  ```json
  {
    "token": "FCM_TOKEN_HERE",
    "title": "Test Notification",
    "body": "This is a test",
    "data": {
      "type": "test",
      "screen": "customer_orders"
    }
  }
  ```

## Monitoring

### View Function Logs

1. **Firebase Console**: Functions → Logs
2. **CLI**: `firebase functions:log`
3. **Real-time**: `firebase functions:log --only sendOrderNotifications`

### Check Function Status

Firebase Console → Functions → Dashboard

### Monitor Performance

Firebase Console → Functions → Usage

## Troubleshooting

### Function Not Triggering

1. Check Firebase Console → Realtime Database → `notification_queue/`
2. Verify notification has required fields: `type`, `recipientUserId`, `title`, `body`
3. Check function logs for errors

### FCM Token Issues

1. Verify token exists in `user_tokens/{societyId}/{userId}`
2. Check if token is valid (not expired)
3. Look for error codes in logs:
   - `messaging/invalid-registration-token`: Token is invalid
   - `messaging/registration-token-not-registered`: Token not registered

### Function Timeout

- Default timeout is 60 seconds
- Increase if needed in `index.js`:
  ```javascript
  exports.sendOrderNotifications = functions
    .runWith({ timeoutSeconds: 120 })
    .database.ref('/notification_queue/{notificationId}')
    .onCreate(async (snapshot, context) => {
      // ...
    });
  ```

## Cost Considerations

- **Free Tier**: 2 million invocations/month
- **Pricing**: $0.40 per million invocations after free tier
- **Database Reads**: Each notification fetch reads from `user_tokens/`
- **FCM**: Free for unlimited messages

## Security

### Database Rules

Make sure your `database.rules.json` allows:
- Writing to `notification_queue/` (authenticated users)
- Reading from `user_tokens/` (for fetching FCM tokens)

### Function Permissions

Cloud Functions run with admin privileges by default. No additional setup needed.

## Updating Functions

1. Make changes to `functions/index.js`
2. Test locally (optional)
3. Deploy: `firebase deploy --only functions`
4. Monitor logs for any issues

## Rollback

If you need to rollback:

```bash
firebase functions:delete sendOrderNotifications
firebase deploy --only functions:sendOrderNotifications@PREVIOUS_VERSION
```

Or redeploy previous version from Firebase Console.

