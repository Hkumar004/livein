# FCM Token Storage Location & Login Flow

## 📍 Where FCM Token is Stored

### Firebase Database Path:
```
user_tokens/
  └── {societyId}/
      └── {userId}/
          └── "FCM_TOKEN_STRING_HERE"
```

**Example:**
```
user_tokens/
  └── "society_12345"/
      └── "user_abc123"/
          └── "dK8xYz9...long_token_string..."
```

## 🔍 How to Check Token in Firebase Console

1. **Go to Firebase Console**: https://console.firebase.google.com/project/live-in-project-dc7bd/database
2. **Navigate to**: Realtime Database
3. **Open**: `user_tokens` node
4. **Find your society ID** (e.g., `society_12345`)
5. **Find your user ID** (your Firebase Auth UID)
6. **The value** is your FCM token

## 🔄 Token Saving in Login Flow

### ✅ YES - Token IS saved in the login flow!

The token is saved in **TWO places**:

### 1. **HomeTabFragment** (After Login)
**File**: `home/src/main/java/com/livein/tenant/home/ui/fragments/HomeTabFragment.kt`

**Line 129**: 
```kotlin
registerForNotifications(societyId, userId)
```

**When it runs**:
- User logs in successfully
- Navigates to `HomeFragment`
- `HomeTabFragment` loads
- `onViewCreated()` is called
- `registerForNotifications()` is called automatically
- Token is fetched and saved to Firebase

**Code Flow**:
```kotlin
override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
    // ...
    if (societyId.isNotEmpty() && userId.isNotEmpty()) {
        // Register for notifications - THIS SAVES THE TOKEN
        registerForNotifications(societyId, userId)
    }
}

private fun registerForNotifications(societyId: String, userId: String) {
    // Get FCM token
    FirebaseMessaging.getInstance().token
        .addOnCompleteListener { task ->
            if (task.isSuccessful) {
                val token = task.result
                
                // Save token to Firebase
                val tokenRef = database.getReference("user_tokens")
                    .child(societyId)
                    .child(userId)
                
                tokenRef.setValue(token) // ✅ TOKEN SAVED HERE
            }
        }
}
```

### 2. **NotificationService** (When Token Changes)
**File**: `app/src/main/java/com/livein/tenant/NotificationService.kt`

**Line 17**: 
```kotlin
override fun onNewToken(token: String) {
    saveTokenToFirebase(token, societyId)
}
```

**When it runs**:
- App is installed/reinstalled
- App data is cleared
- Firebase automatically refreshes the token
- `onNewToken()` is called automatically
- Token is saved to Firebase

## 📋 Complete Login Flow

```
1. User enters email/password
   ↓
2. LoginFragment.loginUser()
   ↓
3. Firebase Authentication succeeds
   ↓
4. Navigate to HomeFragment
   ↓
5. HomeTabFragment.onViewCreated()
   ↓
6. registerForNotifications(societyId, userId) ✅ CALLED HERE
   ↓
7. FirebaseMessaging.getInstance().token
   ↓
8. Token saved to: user_tokens/{societyId}/{userId} ✅ SAVED HERE
```

## 🧪 How to Verify Token is Saved

### Method 1: Firebase Console
1. Login to app
2. Go to Firebase Console → Realtime Database
3. Check: `user_tokens/{your_societyId}/{your_userId}`
4. Should see a long token string

### Method 2: Check Logs
Look for these log messages in Logcat:
- `"Token saved successfully"` (from App.kt)
- `"Token saved successfully for society: {societyId}"` (from NotificationService.kt)

### Method 3: Test Notification
1. Place an order
2. Check Firebase Console → Functions → Logs
3. Should see: `"Fetched FCM token from user_tokens for user: {userId}"`

## ⚠️ Important Notes

1. **Token is saved automatically** - No manual action needed
2. **Token updates automatically** - When it changes, `onNewToken()` saves the new one
3. **Token is per device** - Each device has its own token
4. **Token is per user** - Each user's token is stored separately

## 🔧 Troubleshooting

### Token Not Saved?
1. Check if user is logged in
2. Check if `societyId` is not empty
3. Check Logcat for errors
4. Verify Firebase Database rules allow write access

### Token Missing in Firebase?
1. Reinstall app (forces new token generation)
2. Check Logcat: `"Failed to save token"`
3. Verify database rules in `database.rules.json`

