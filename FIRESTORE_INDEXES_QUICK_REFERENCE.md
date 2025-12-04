# Firestore Indexes - Quick Reference

## Required Indexes for Chef Feature

You need to create **3 composite indexes** in Firestore. Here's the quickest way:

### Option 1: Automatic (Easiest) ⭐

1. Run your app
2. Navigate to Chef Dashboard or Request Food screen
3. Firestore will show an error with a **blue link**
4. Click the link → Firebase Console opens
5. Click "Create Index" → Wait 2-5 minutes
6. Repeat for all 3 indexes

### Option 2: Manual Creation

Go to: **Firebase Console → Firestore → Indexes → Create Index**

---

## Index 1: Tenant Active Request

**Collection**: `ChefRequests`

**Fields** (in order):
1. `tenantId` → Ascending
2. `status` → Ascending  
3. `createdAt` → Descending

**Query**: Get active requests for a tenant

---

## Index 2: Pending Requests for Society

**Collection**: `ChefRequests`

**Fields** (in order):
1. `societyId` → Ascending
2. `status` → Ascending
3. `createdAt` → Ascending

**Query**: Get all pending requests for chefs in a society

---

## Index 3: Active Orders for Chef

**Collection**: `ChefRequests`

**Fields** (in order):
1. `acceptedByChefId` → Ascending
2. `status` → Ascending
3. `createdAt` → Ascending

**Query**: Get all accepted requests by a specific chef

---

## Direct Links (After creating indexes)

Once indexes are created, you can view them at:
- Firebase Console → Firestore → Indexes tab

---

## Status Check

Indexes will show:
- **Building** → Wait 2-5 minutes
- **Enabled** → Ready to use ✅
- **Error** → Check field names and try again

---

## Troubleshooting

**Error**: "The query requires an index"
- **Solution**: Click the error link to create index automatically

**Error**: "Index already exists"
- **Solution**: Index is already created, wait for it to finish building

**Error**: "Index building failed"
- **Solution**: Check field names match exactly (case-sensitive)

