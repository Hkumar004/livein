# Deploy Cloud Functions via Firebase Console (Alternative Method)

Since Firebase CLI login is not working, you can deploy the functions directly via Firebase Console.

## Step 1: Access Firebase Console

1. Go to: https://console.firebase.google.com/
2. Sign in with your Google account
3. Select project: **live-in-project-dc7bd**

## Step 2: Initialize Functions (if not already done)

1. In Firebase Console, go to: **Functions** (left sidebar)
2. If you see "Get started", click it
3. If functions are already initialized, skip to Step 3

## Step 3: Deploy via Console

### Option A: Use Inline Editor

1. Go to: **Functions** → **Create function**
2. Choose: **1st gen** or **2nd gen** (either works)
3. Function name: `sendOrderNotifications`
4. Region: `us-central1` (or your preferred region)
5. Trigger: **Realtime Database**
6. Event type: **Create**
7. Path: `/notification_queue/{notificationId}`
8. Copy the code from `functions/index.js` into the editor
9. Click **Deploy**

### Option B: Use Firebase CLI with Manual Token

1. Get an access token from Firebase Console:
   - Go to: https://console.firebase.google.com/project/live-in-project-dc7bd/settings/serviceaccounts/adminsdk
   - Click "Generate new private key"
   - Save the JSON file

2. Use the service account:
   ```bash
   export GOOGLE_APPLICATION_CREDENTIALS="/path/to/service-account-key.json"
   firebase deploy --only functions --project live-in-project-dc7bd
   ```

## Step 4: Verify Deployment

1. Go to: **Functions** → You should see `sendOrderNotifications`
2. Check **Logs** to see if it's working
3. Test by placing an order from the Android app

## Quick Copy-Paste: Function Code

The main function code is in: `functions/index.js`

You can copy the entire file content and paste it into the Firebase Console inline editor.

