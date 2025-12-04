# Firebase Setup Guide for Chef Feature

This guide covers all Firebase setup required for the Chef feature to work properly.

## 📋 Table of Contents
1. [Firestore Indexes](#1-firestore-indexes)
2. [Cloud Functions Deployment](#2-cloud-functions-deployment)
3. [Firebase Console Setup](#3-firebase-console-setup)
4. [Testing](#4-testing)

---

## 1. Firestore Indexes

The Chef feature requires **3 composite indexes** for Firestore queries to work.

### Index 1: Tenant Active Request Query
**Collection**: `ChefRequests`
**Fields**:
- `tenantId` (Ascending)
- `status` (Ascending)
- `createdAt` (Descending)

**Query Used**: Get active (PENDING or ACCEPTED) requests for a tenant

### Index 2: Pending Requests for Society
**Collection**: `ChefRequests`
**Fields**:
- `societyId` (Ascending)
- `status` (Ascending)
- `createdAt` (Ascending)

**Query Used**: Get all PENDING requests for chefs in a society

### Index 3: Active Orders for Chef
**Collection**: `ChefRequests`
**Fields**:
- `acceptedByChefId` (Ascending)
- `status` (Ascending)
- `createdAt` (Ascending)

**Query Used**: Get all ACCEPTED requests by a specific chef

---

## 2. Cloud Functions Deployment

### Prerequisites
1. **Node.js 20** installed on your machine
2. **Firebase CLI** installed globally:
   ```bash
   npm install -g firebase-tools
   ```
3. **Firebase project** initialized
4. **Logged in** to Firebase:
   ```bash
   firebase login
   ```

### Step-by-Step Deployment

#### Step 1: Navigate to Functions Directory
```bash
cd "/Users/chaitanyskakde/AndroidStudioProjects/Slotin Solutions/Live  in/Livein_User/functions"
```

#### Step 2: Install Dependencies
```bash
npm install
```

This will install:
- `firebase-admin` (v12.0.0)
- `firebase-functions` (v4.5.0)

#### Step 3: Deploy Functions
```bash
firebase deploy --only functions
```

Or deploy from project root:
```bash
cd "/Users/chaitanyskakde/AndroidStudioProjects/Slotin Solutions/Live  in/Livein_User"
firebase deploy --only functions
```

#### Step 4: Verify Deployment
After deployment, you should see:
```
✔  functions[sendOrderNotifications(us-central1)] Successful create operation.
✔  functions[cleanupOldNotifications(us-central1)] Successful create operation.
```

### Functions Deployed

1. **`sendOrderNotifications`**
   - **Trigger**: Realtime Database write to `/notification_queue/{notificationId}`
   - **Purpose**: Sends FCM push notifications for:
     - Shop orders (new_order, order_completed, order_cancelled)
     - Chef requests (chef_request_new, chef_request_accepted, chef_request_completed)
   - **Location**: `functions/index.js`

2. **`cleanupOldNotifications`**
   - **Trigger**: Scheduled (runs every 24 hours)
   - **Purpose**: Removes processed notifications older than 7 days
   - **Location**: `functions/index.js`

---

## 3. Firebase Console Setup

### 3.1 Create Firestore Indexes

#### Method 1: Automatic (Recommended)
1. Run the app and trigger a chef request query
2. Firestore will show an error with a link to create the index
3. Click the link and Firebase will auto-generate the index
4. Wait 2-5 minutes for index to build

#### Method 2: Manual Creation

1. **Go to Firebase Console**: https://console.firebase.google.com
2. **Select your project**: `live-in-project-dc7bd` (or your project name)
3. **Navigate to Firestore**: Click "Firestore Database" in left sidebar
4. **Go to Indexes tab**: Click "Indexes" tab at the top
5. **Create Index 1**:
   - Click "Create Index"
   - Collection ID: `ChefRequests`
   - Add fields:
     - Field: `tenantId`, Order: `Ascending`
     - Field: `status`, Order: `Ascending`
     - Field: `createdAt`, Order: `Descending`
   - Click "Create"

6. **Create Index 2**:
   - Click "Create Index"
   - Collection ID: `ChefRequests`
   - Add fields:
     - Field: `societyId`, Order: `Ascending`
     - Field: `status`, Order: `Ascending`
     - Field: `createdAt`, Order: `Ascending`
   - Click "Create"

7. **Create Index 3**:
   - Click "Create Index"
   - Collection ID: `ChefRequests`
   - Add fields:
     - Field: `acceptedByChefId`, Order: `Ascending`
     - Field: `status`, Order: `Ascending`
     - Field: `createdAt`, Order: `Ascending`
   - Click "Create"

8. **Wait for Indexes to Build**: Status will show "Building" → "Enabled" (2-5 minutes)

### 3.2 Verify Cloud Functions

1. **Go to Firebase Console**
2. **Navigate to Functions**: Click "Functions" in left sidebar
3. **Verify Functions**:
   - `sendOrderNotifications` should be listed
   - `cleanupOldNotifications` should be listed
4. **Check Logs**: Click on a function → "Logs" tab to see execution logs

### 3.3 Verify Realtime Database Structure

The notification system uses this structure:
```
notification_queue/
  {notificationId}/
    type: "chef_request_new" | "chef_request_accepted" | "chef_request_completed"
    recipientUserId: "user_id"
    recipientSocietyId: "society_id"
    title: "Notification Title"
    body: "Notification Body"
    data: {
      screen: "chef_dashboard" | "request_food"
      societyId: "society_id"
      tenantName: "Tenant Name"
      foodDescription: "Food description"
      chefName: "Chef Name"
      chefPhone: "Chef Phone"
    }
    timestamp: 1234567890
    processed: false
```

---

## 4. Testing

### 4.1 Test Firestore Indexes

1. **Create a test chef request** from tenant app
2. **Check Firestore Console** → `ChefRequests` collection
3. **Verify query works** in Chef Dashboard

### 4.2 Test Cloud Functions

1. **Create a chef request** from tenant app
2. **Check Functions Logs**:
   ```bash
   firebase functions:log
   ```
3. **Verify notification sent**:
   - Check Realtime Database → `notification_queue`
   - Look for entry with `processed: true`
   - Check device receives notification

### 4.3 Test Notification Flow

#### Test 1: New Request Notification
1. Tenant creates a food request
2. Check `notification_queue` in Realtime Database
3. Verify notification sent to all chefs in society
4. Check Functions logs for success

#### Test 2: Request Accepted Notification
1. Chef accepts a request
2. Check `notification_queue` for new entry
3. Verify notification sent to tenant
4. Check tenant device receives notification

#### Test 3: Request Completed Notification
1. Chef marks request as completed
2. Check `notification_queue` for new entry
3. Verify notification sent to tenant
4. Check tenant device receives notification

---

## 5. Troubleshooting

### Issue: Firestore Query Fails
**Error**: `The query requires an index`
**Solution**: 
1. Click the error link in logs to create index automatically
2. Or manually create index as described in Section 3.1

### Issue: Cloud Functions Not Deploying
**Error**: `Permission denied` or `Not authorized`
**Solution**:
1. Check you're logged in: `firebase login`
2. Verify project: `firebase use --add`
3. Check Firebase project permissions

### Issue: Notifications Not Sending
**Error**: No notifications received
**Solution**:
1. Check Functions logs: `firebase functions:log`
2. Verify FCM token exists in `user_tokens/{societyId}/{userId}`
3. Check `notification_queue` entries have `processed: false`
4. Verify device has internet connection

### Issue: Invalid Token Error
**Error**: `messaging/invalid-registration-token`
**Solution**:
1. User needs to re-login to refresh FCM token
2. Token will be automatically updated in `user_tokens`

---

## 6. Quick Reference Commands

```bash
# Navigate to functions directory
cd functions

# Install dependencies
npm install

# Deploy all functions
firebase deploy --only functions

# Deploy specific function
firebase deploy --only functions:sendOrderNotifications

# View function logs
firebase functions:log

# View specific function logs
firebase functions:log --only sendOrderNotifications

# Test functions locally (requires emulator)
firebase emulators:start --only functions

# Check Firebase project
firebase projects:list

# Switch Firebase project
firebase use <project-id>
```

---

## 7. Notification Types Supported

The Cloud Function handles these notification types:

### Shop Order Notifications:
- `new_order` - Shop owner receives when order placed
- `order_completed` - Customer receives when order completed
- `order_cancelled` - Customer receives when order cancelled

### Chef Request Notifications:
- `chef_request_new` - Chefs receive when new request created
- `chef_request_accepted` - Tenant receives when request accepted
- `chef_request_completed` - Tenant receives when request completed

---

## 8. Cost Considerations

### Firestore:
- **Reads**: ~$0.06 per 100,000 reads
- **Writes**: ~$0.18 per 100,000 writes
- **Indexes**: Free (included in reads/writes)

### Cloud Functions:
- **Invocations**: First 2 million free/month
- **Compute Time**: First 400,000 GB-seconds free/month
- **Network**: First 5 GB free/month

### FCM:
- **Free**: Unlimited notifications

**Estimated Monthly Cost** (for small-medium app):
- < $10/month for typical usage

---

## ✅ Setup Checklist

- [ ] Node.js 20 installed
- [ ] Firebase CLI installed and logged in
- [ ] Dependencies installed (`npm install` in functions folder)
- [ ] Cloud Functions deployed (`firebase deploy --only functions`)
- [ ] Firestore Index 1 created (tenantId + status + createdAt)
- [ ] Firestore Index 2 created (societyId + status + createdAt)
- [ ] Firestore Index 3 created (acceptedByChefId + status + createdAt)
- [ ] All indexes showing "Enabled" status
- [ ] Test notification sent successfully
- [ ] Functions logs showing successful executions

---

## 📞 Support

If you encounter issues:
1. Check Firebase Console → Functions → Logs
2. Check Realtime Database → `notification_queue` for errors
3. Verify FCM tokens in `user_tokens/{societyId}/{userId}`
4. Check device notification permissions

---

**Last Updated**: December 2024
**Version**: 1.0

