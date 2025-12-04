# 🚀 Chef Feature - Firebase Deployment Summary

## Quick Start

### 1. Deploy Cloud Functions (5 minutes)

**Option A: Using the script (Recommended)**
```bash
cd "/Users/chaitanyskakde/AndroidStudioProjects/Slotin Solutions/Live  in/Livein_User/functions"
./DEPLOY_CHEF_FEATURE.sh
```

**Option B: Manual deployment**
```bash
cd "/Users/chaitanyskakde/AndroidStudioProjects/Slotin Solutions/Live  in/Livein_User/functions"
npm install
firebase deploy --only functions
```

### 2. Create Firestore Indexes (5 minutes)

**Easiest Method**: 
1. Run your app
2. Navigate to Chef Dashboard
3. Click the blue error link when Firestore shows index error
4. Click "Create Index" in Firebase Console
5. Wait 2-5 minutes for index to build
6. Repeat for all 3 indexes

**Manual Method**: See `FIRESTORE_INDEXES_QUICK_REFERENCE.md`

---

## What Was Updated

### ✅ Cloud Functions (`functions/index.js`)
- **Updated**: Added support for chef notification data fields
- **New fields**: `requestId`, `tenantName`, `foodDescription`, `chefName`, `chefPhone`
- **Compatible**: Works with existing shop order notifications

### ✅ No Breaking Changes
- Existing shop order notifications continue to work
- Chef notifications use the same `notification_queue` pattern
- Same Cloud Function handles both types

---

## What You Need to Create in Firebase

### 1. Firestore Indexes (3 required)

| Index | Collection | Fields |
|-------|-----------|--------|
| **Index 1** | `ChefRequests` | `tenantId` (ASC) + `status` (ASC) + `createdAt` (DESC) |
| **Index 2** | `ChefRequests` | `societyId` (ASC) + `status` (ASC) + `createdAt` (ASC) |
| **Index 3** | `ChefRequests` | `acceptedByChefId` (ASC) + `status` (ASC) + `createdAt` (ASC) |

**How to Create**: 
- Automatic: Run app → Click error link → Create index
- Manual: Firebase Console → Firestore → Indexes → Create Index

### 2. Cloud Functions (Already deployed)

✅ `sendOrderNotifications` - Handles all notifications
✅ `cleanupOldNotifications` - Cleans up old notifications (runs daily)

**Status**: Functions are ready, just need to deploy

---

## Step-by-Step Deployment

### Step 1: Prerequisites Check

```bash
# Check Node.js version (need 20+)
node --version

# Check Firebase CLI
firebase --version

# If not installed:
npm install -g firebase-tools
firebase login
```

### Step 2: Deploy Functions

```bash
cd "/Users/chaitanyskakde/AndroidStudioProjects/Slotin Solutions/Live  in/Livein_User/functions"
npm install
firebase deploy --only functions
```

**Expected Output**:
```
✔  functions[sendOrderNotifications(us-central1)] Successful create operation.
✔  functions[cleanupOldNotifications(us-central1)] Successful create operation.
```

### Step 3: Create Firestore Indexes

**Method 1: Automatic (Easiest)**
1. Open your app
2. Navigate to Chef Dashboard or Request Food
3. Firestore will show error: "The query requires an index"
4. Click the **blue link** in the error
5. Firebase Console opens → Click "Create Index"
6. Wait 2-5 minutes for index to build
7. Repeat for all 3 indexes

**Method 2: Manual**
1. Go to: https://console.firebase.google.com
2. Select project: `live-in-project-dc7bd`
3. Firestore Database → Indexes tab
4. Create Index → Fill in fields (see `FIRESTORE_INDEXES_QUICK_REFERENCE.md`)
5. Click Create → Wait for "Enabled" status

### Step 4: Verify

```bash
# Check function logs
firebase functions:log

# Check specific function
firebase functions:log --only sendOrderNotifications
```

---

## Testing Checklist

- [ ] Cloud Functions deployed successfully
- [ ] All 3 Firestore indexes created and "Enabled"
- [ ] Test: Create chef request → Check notification_queue
- [ ] Test: Chef accepts request → Tenant receives notification
- [ ] Test: Chef completes request → Tenant receives notification
- [ ] Check Functions logs show successful executions

---

## Files Created/Updated

### Created:
- ✅ `FIREBASE_SETUP_GUIDE.md` - Complete setup guide
- ✅ `FIRESTORE_INDEXES_QUICK_REFERENCE.md` - Quick index reference
- ✅ `DEPLOY_CHEF_FEATURE.sh` - Deployment script
- ✅ `DEPLOYMENT_SUMMARY.md` - This file

### Updated:
- ✅ `functions/index.js` - Added chef notification data fields

---

## Troubleshooting

### Functions Not Deploying?
```bash
# Check login
firebase login

# Check project
firebase use --add

# Check permissions
firebase projects:list
```

### Indexes Not Building?
- Wait 2-5 minutes
- Check field names match exactly (case-sensitive)
- Verify collection name is `ChefRequests` (capital C, capital R)

### Notifications Not Sending?
1. Check Functions logs: `firebase functions:log`
2. Check Realtime Database → `notification_queue` for errors
3. Verify FCM token exists: `user_tokens/{societyId}/{userId}`
4. Check device has internet and notification permissions

---

## Support

For detailed information, see:
- **Complete Guide**: `FIREBASE_SETUP_GUIDE.md`
- **Index Reference**: `FIRESTORE_INDEXES_QUICK_REFERENCE.md`
- **Functions Code**: `functions/index.js`

---

## Quick Commands Reference

```bash
# Deploy functions
cd functions && npm install && firebase deploy --only functions

# View logs
firebase functions:log

# Check project
firebase projects:list

# Switch project
firebase use <project-id>
```

---

**Ready to deploy?** Run the deployment script or follow Step 2 above! 🚀

