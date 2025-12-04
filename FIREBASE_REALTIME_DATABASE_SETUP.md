# Firebase Realtime Database Setup for Chef Feature

## ✅ What's Different from Firestore

This app uses **Firebase Realtime Database**, not Firestore. No indexes needed! Realtime Database uses different query patterns.

---

## 📋 Setup Steps

### 1. Update Database Rules

The `database.rules.json` file has been updated with ChefRequests rules. Deploy it:

```bash
cd "/Users/chaitanyskakde/AndroidStudioProjects/Slotin Solutions/Live  in/Livein_User"
firebase deploy --only database
```

### 2. Deploy Cloud Functions

Cloud Functions remain the same (they use Realtime Database already):

```bash
cd "/Users/chaitanyskakde/AndroidStudioProjects/Slotin Solutions/Live  in/Livein_User/functions"
npm install
firebase deploy --only functions
```

---

## 🗄️ Database Structure

### ChefRequests Collection

```
ChefRequests/
  {requestId}/
    requestId: "abc123"
    tenantId: "user_id"
    tenantName: "John Doe"
    tenantPhone: "1234567890"
    societyId: "society_id"
    foodDescription: "Biryani for 2"
    quantity: 2
    status: "PENDING" | "ACCEPTED" | "COMPLETED"
    acceptedByChefId: "chef_id" (nullable)
    acceptedByChefName: "Chef Name" (nullable)
    acceptedByChefPhone: "9876543210" (nullable)
    createdAt: 1234567890
    societyId_status: "society_id_PENDING" (composite key)
    acceptedByChefId_status: "chef_id_ACCEPTED" (composite key)
```

### Composite Keys Explained

Realtime Database doesn't support multi-field queries like Firestore. Instead, we use **composite keys**:

- `societyId_status`: Format `"societyId_PENDING"` - Used to query pending requests for a society
- `acceptedByChefId_status`: Format `"chefId_ACCEPTED"` - Used to query accepted requests by a chef

These are automatically maintained by the `ChefRequest.updateCompositeKeys()` method.

---

## 🔍 Query Patterns

### 1. Get Tenant's Active Request
```kotlin
ChefRequests/
  .orderByChild("tenantId")
  .equalTo(tenantId)
  .limitToLast(1)
```
Then filter in code for status = "PENDING" or "ACCEPTED"

### 2. Get Pending Requests for Society
```kotlin
ChefRequests/
  .orderByChild("societyId_status")
  .equalTo("${societyId}_PENDING")
```

### 3. Get Active Orders for Chef
```kotlin
ChefRequests/
  .orderByChild("acceptedByChefId_status")
  .equalTo("${chefId}_ACCEPTED")
```

---

## 🔒 Security Rules

The database rules allow:
- **Read**: Any authenticated user can read ChefRequests
- **Write (Create)**: Only tenants can create requests (must be the tenantId)
- **Write (Update)**: 
  - Tenant can update their own request
  - Chef who accepted can mark as COMPLETED
  - Accepting is handled via transactions (app logic)

---

## ⚙️ Database Indexes

Realtime Database uses `.indexOn` in rules (not separate indexes like Firestore):

```json
"ChefRequests": {
  ".indexOn": ["tenantId", "societyId_status", "acceptedByChefId_status", "createdAt"]
}
```

These are already added to `database.rules.json`.

---

## 🚀 Deployment Checklist

- [ ] Deploy database rules: `firebase deploy --only database`
- [ ] Deploy Cloud Functions: `firebase deploy --only functions`
- [ ] Verify rules in Firebase Console → Realtime Database → Rules
- [ ] Test creating a chef request
- [ ] Test accepting a request
- [ ] Test completing a request

---

## 📝 Key Differences from Firestore

| Feature | Firestore | Realtime Database |
|---------|-----------|-------------------|
| **Indexes** | Separate composite indexes needed | `.indexOn` in rules |
| **Queries** | Multi-field queries | Single-field + composite keys |
| **Transactions** | `runTransaction()` | `runTransaction()` (different API) |
| **Listeners** | `addSnapshotListener()` | `addValueEventListener()` |
| **Data Model** | Immutable data classes | Mutable data classes (for transactions) |

---

## ✅ What's Already Done

1. ✅ `ChefRequestRepository` converted to Realtime Database
2. ✅ `RequestFoodFragment` updated to use ValueEventListener
3. ✅ `ChefDashboardActivity` updated to use ValueEventListener
4. ✅ `ChefRequest` data class made mutable with composite keys
5. ✅ Database rules updated with ChefRequests rules
6. ✅ Transaction logic updated for Realtime Database
7. ✅ Notifications still use `notification_queue` (already Realtime Database)

---

## 🧪 Testing

1. **Create Request**: Tenant creates a food request → Check `ChefRequests` in Firebase Console
2. **Accept Request**: Chef accepts → Check status changes to "ACCEPTED" and composite keys update
3. **Complete Request**: Chef marks complete → Check status changes to "COMPLETED"
4. **Real-time Updates**: Open app on multiple devices → Changes should sync in real-time

---

## 📞 Support

If queries don't work:
1. Check database rules are deployed
2. Verify `.indexOn` fields match query fields
3. Check composite keys are being set correctly
4. Verify user is authenticated

---

**Last Updated**: December 2024
**Version**: 2.0 (Realtime Database)

