# Cloud Functions Deployment Instructions

## Issue: Project Not Visible in Firebase CLI

The project `live-in-project-dc7bd` is not showing up in your Firebase CLI projects list. This means you need proper access permissions.

## Solution: Get Access to the Project

### Option 1: Ask Project Owner to Add You

1. **Contact the project owner/admin** of `live-in-project-dc7bd`
2. **Ask them to add you** with **Editor** or **Owner** role:
   - Go to Firebase Console: https://console.firebase.google.com/
   - Select project: `live-in-project-dc7bd`
   - Go to: Project Settings → Users and permissions
   - Click "Add member"
   - Enter your email: `nextservesolutions@gmail.com`
   - Select role: **Editor** (minimum required to deploy functions)
   - Click "Add"

3. **After being added**, refresh your Firebase CLI:
   ```bash
   firebase logout
   firebase login
   firebase projects:list
   ```

4. **Then deploy**:
   ```bash
   firebase use live-in-project-dc7bd
   firebase deploy --only functions
   ```

### Option 2: Use Service Account (Advanced)

If you have a service account key file:

1. **Set the service account**:
   ```bash
   export GOOGLE_APPLICATION_CREDENTIALS="/path/to/service-account-key.json"
   ```

2. **Deploy**:
   ```bash
   firebase deploy --only functions --project live-in-project-dc7bd
   ```

### Option 3: Deploy via Firebase Console

1. **Go to Firebase Console**: https://console.firebase.google.com/
2. **Select project**: `live-in-project-dc7bd`
3. **Go to**: Functions → Get Started
4. **Follow the setup wizard** to initialize functions
5. **Upload the code** from `functions/index.js`

## Current Status

✅ **Cloud Functions code is ready** in `functions/index.js`
✅ **Dependencies installed** in `functions/node_modules`
✅ **Firebase config files created** (`.firebaserc`, `firebase.json`)
❌ **Waiting for project access** to deploy

## Once You Have Access

Run these commands:

```bash
cd "/Users/chaitanyskakde/AndroidStudioProjects/Slotin Solutions/Live  in/Livein_User"
firebase use live-in-project-dc7bd
firebase deploy --only functions
```

## Verify Deployment

After deployment, check:
- Firebase Console → Functions → Should see `sendOrderNotifications`
- Firebase Console → Functions → Logs → Should see function activity
- Test by placing an order from the Android app

## Need Help?

If you're already a member but still can't see it:
1. Make sure you're logged in with the correct Google account
2. Check Firebase Console to confirm you have access
3. Try `firebase logout` and `firebase login` again

